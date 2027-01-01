package com.example.ui.components

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.model.ContactBubbleThread
import com.example.model.QuickReplyBubbleDefaults
import com.example.service.VeilNotificationListener
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.LocalWallpaperTint
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilGenieTransitionContainer
import com.example.ui.theme.VeilNotificationAmberGlow
import com.example.ui.theme.VeilNotificationAmberHighlight
import com.example.ui.theme.VeilNotificationOrangeCore
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.rememberAnimatedUnifiedAdaptiveContrast
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveVeilGlassSmokePalette
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilGlassItemPill
import com.example.ui.theme.veilGlassSmokeSurface
import com.example.ui.theme.veilSurface
import com.example.ui.theme.veilFocusGuard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

data class QuickReplySpeechInsertion(
    val threadId: String,
    val text: String,
    val token: Long,
)

@Composable
fun QuickReplyContactBubblesOverlay(
    bubbles: List<ContactBubbleThread>,
    expandedBubbleId: String?,
    attachmentsByThreadId: Map<String, Uri> = emptyMap(),
    anchorXFraction: Float?,
    anchorYFraction: Float?,
    onTapBubble: (ContactBubbleThread) -> Unit,
    onCollapseBubble: () -> Unit,
    onSwipeLeftBubble: (ContactBubbleThread) -> Unit,
    onSwipeRightBubble: (ContactBubbleThread) -> Unit,
    onPersistAnchorPosition: (Float, Float) -> Unit,
    onLaunchAttachmentPicker: (ContactBubbleThread) -> Unit = {},
    onClearAttachment: (String) -> Unit = {},
    onLaunchVoiceInput: (ContactBubbleThread) -> Unit,
    pendingSpeechInsertion: QuickReplySpeechInsertion? = null,
    onConsumeSpeechInsertion: (Long) -> Unit = {},
    onSendReply: (ContactBubbleThread, String) -> Unit,
    onOpenConversation: (ContactBubbleThread) -> Unit = {},
    onOverlayBoundsChanged: (List<Rect>) -> Unit,
    orbOriginInRootPx: androidx.compose.ui.geometry.Offset = androidx.compose.ui.geometry.Offset.Zero,
    onCardExited: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val draftStatesByThreadId = remember { mutableMapOf<String, TextFieldState>() }

    if (bubbles.isEmpty()) {
        LaunchedEffect(Unit) {
            onOverlayBoundsChanged(emptyList())
        }
        return
    }

    LaunchedEffect(pendingSpeechInsertion?.token) {
        val insertion = pendingSpeechInsertion ?: return@LaunchedEffect
        val stateForThread = draftStatesByThreadId.getOrPut(insertion.threadId) { TextFieldState() }
        stateForThread.insertSpokenText(insertion.text)
        onConsumeSpeechInsertion(insertion.token)
    }

    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val adaptive = LocalAdaptiveContrast.current
    val accentColor = LocalVeilAccent.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val statusTopPx = WindowInsets.statusBars.getTop(density)
    val navBottomPx = WindowInsets.navigationBars.getBottom(density)
    val imeBottomPx = WindowInsets.ime.getBottom(density)

    val bubbleSizeDp = 56.dp
    val bubbleSizePx = with(density) { bubbleSizeDp.toPx() }
    val stackGapPx = with(density) { 10.dp.toPx() }
    val edgeMarginPx = with(density) { 12.dp.toPx() }
    val dockClearancePx = with(density) { 104.dp.toPx() }
    val topMarginPx = statusTopPx + with(density) { 16.dp.toPx() }

    val savedXFraction = (anchorXFraction ?: QuickReplyBubbleDefaults.DEFAULT_ANCHOR_X_FRACTION)
        .coerceIn(0f, 1f)
    val savedYFraction = (anchorYFraction ?: QuickReplyBubbleDefaults.DEFAULT_ANCHOR_Y_FRACTION)
        .coerceIn(0f, 1f)

    var isRepositioning by remember { mutableStateOf(false) }
    var liveAnchorXFraction by remember(savedXFraction) { mutableFloatStateOf(savedXFraction) }
    var liveAnchorYFraction by remember(savedYFraction) { mutableFloatStateOf(savedYFraction) }

    val expandedBubble = remember(bubbles, expandedBubbleId) {
        expandedBubbleId?.let { id -> bubbles.firstOrNull { it.threadId == id } }
    }
    val visibleExpandedBubble = if (!isRepositioning) expandedBubble else null
    val showExpandedCard = visibleExpandedBubble != null
    var heldExpandedBubble by remember { mutableStateOf<ContactBubbleThread?>(null) }
    if (visibleExpandedBubble != null) {
        heldExpandedBubble = visibleExpandedBubble
    }

    val interactiveBoundsMap = remember { mutableStateMapOf<String, Rect>() }
    LaunchedEffect(bubbles, expandedBubbleId, heldExpandedBubble, isRepositioning, interactiveBoundsMap.toMap()) {
        val activeIds = bubbles.mapTo(mutableSetOf()) { it.threadId }
        val isAnyCardActive = expandedBubbleId != null || heldExpandedBubble != null
        interactiveBoundsMap.keys.toList().forEach { key ->
            val isCardKey = key.startsWith("card_")
            val cleanId = if (isCardKey) key.removePrefix("card_") else key
            val isHiddenBubble = !isCardKey && !isRepositioning && isAnyCardActive
            if (cleanId !in activeIds || (isCardKey && cleanId != expandedBubbleId) || isHiddenBubble) {
                interactiveBoundsMap.remove(key)
            }
        }
        onOverlayBoundsChanged(interactiveBoundsMap.values.filter { it != Rect.Zero })
    }

    val blockVerticalLauncherSwipeConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset = Offset(0f, available.y)

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity,
            ): Velocity = Velocity(0f, available.y)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .zIndex(if (showExpandedCard || heldExpandedBubble != null) 26f else 20f),
    ) {
        val containerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val containerHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        val minAnchorXPx = edgeMarginPx
        val maxAnchorXPx = (containerWidthPx - bubbleSizePx - edgeMarginPx).coerceAtLeast(minAnchorXPx)
        val travelXPx = (maxAnchorXPx - minAnchorXPx).coerceAtLeast(0f)

        val minAnchorYPx = topMarginPx
        val maxAnchorYPx = (containerHeightPx - navBottomPx - dockClearancePx - bubbleSizePx)
            .coerceAtLeast(minAnchorYPx)
        val travelYPx = (maxAnchorYPx - minAnchorYPx).coerceAtLeast(0f)

        val activeXFraction = if (isRepositioning) liveAnchorXFraction else savedXFraction
        val activeYFraction = if (isRepositioning) liveAnchorYFraction else savedYFraction

        val anchorXPx = minAnchorXPx + travelXPx * activeXFraction
        val anchorYPx = minAnchorYPx + travelYPx * activeYFraction
        val stackDownward = activeYFraction < 0.5f

        // Tap-outside scrim to collapse expanded quick-reply card without dismissing message
        if (showExpandedCard) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput("quick_reply_scrim_block_vertical") {
                        detectVerticalDragGestures(
                            onVerticalDrag = { change, _ -> change.consume() },
                        )
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            keyboardController?.hide()
                            onCollapseBubble()
                        },
                    )
                    .testTag("quick_reply_outside_scrim"),
            )
        }

        // Compute widened expanded card geometry reclaiming horizontal screen edge space
        val stepPx = bubbleSizePx + stackGapPx
        val cardHorizontalMarginDp = 8.dp
        val cardHorizontalMarginPx = with(density) { cardHorizontalMarginDp.toPx() }
        val cardWidthDp = (maxWidth - cardHorizontalMarginDp * 2).coerceIn(260.dp, 620.dp)
        val cardWidthPx = with(density) { cardWidthDp.toPx() }
        val cardXPx = ((containerWidthPx - cardWidthPx) / 2f).coerceAtLeast(cardHorizontalMarginPx)

        var cardSizePx by remember(expandedBubble?.threadId) { mutableStateOf(IntSize.Zero) }
        val estimatedCardWidthPx = if (cardSizePx.width > 0) cardSizePx.width.toFloat() else cardWidthPx
        val estimatedCardHeightPx = if (cardSizePx.height > 0) {
            cardSizePx.height.toFloat()
        } else {
            val fallbackHeightDp = if (expandedBubble?.messageText.isNullOrBlank()) 124.dp else 172.dp
            with(density) { fallbackHeightDp.toPx() }
        }
        val bottomSafePx = maxOf(navBottomPx, imeBottomPx) + with(density) { 14.dp.toPx() }

        val expandedCardYPx = if (visibleExpandedBubble != null) {
            val expandedIndex = bubbles.indexOfFirst { it.threadId == visibleExpandedBubble.threadId }.coerceAtLeast(0)
            val expandedBubbleYPx = (if (stackDownward) {
                anchorYPx + expandedIndex * stepPx
            } else {
                anchorYPx - expandedIndex * stepPx
            }).coerceIn(minAnchorYPx, maxAnchorYPx)
            val maxCardY = (containerHeightPx - bottomSafePx - estimatedCardHeightPx).coerceAtLeast(topMarginPx)
            (expandedBubbleYPx + bubbleSizePx / 2f - estimatedCardHeightPx * 0.42f)
                .coerceIn(topMarginPx, maxCardY)
        } else {
            0f
        }

        // Stacked Contact Bubbles (hidden whenever the Message box is open or animating closed)
        if (!showExpandedCard && heldExpandedBubble == null) {
            bubbles.forEachIndexed { index, bubble ->
                val bubbleYPx = (if (stackDownward) {
                    anchorYPx + index * stepPx
                } else {
                    anchorYPx - index * stepPx
                }).coerceIn(minAnchorYPx, maxAnchorYPx)

                FloatingContactBubbleItem(
                    bubble = bubble,
                    anchorXPx = anchorXPx,
                    bubbleYPx = bubbleYPx,
                    bubbleSizeDp = bubbleSizeDp,
                    isRepositioning = isRepositioning,
                    accentColor = accentColor,
                    onTap = { onTapBubble(bubble) },
                    onSwipeLeft = {
                        draftStatesByThreadId.remove(bubble.threadId)?.clearText()
                        onSwipeLeftBubble(bubble)
                    },
                    onSwipeRight = {
                        draftStatesByThreadId.remove(bubble.threadId)?.clearText()
                        onSwipeRightBubble(bubble)
                    },
                    onRepositionStart = {
                        if (expandedBubbleId != null) {
                            keyboardController?.hide()
                            onCollapseBubble()
                        }
                        isRepositioning = true
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onRepositionDelta = { dx, dy ->
                        if (travelXPx > 0f) {
                            liveAnchorXFraction = (liveAnchorXFraction + dx / travelXPx).coerceIn(0f, 1f)
                        }
                        if (travelYPx > 0f) {
                            liveAnchorYFraction = (liveAnchorYFraction + dy / travelYPx).coerceIn(0f, 1f)
                        }
                    },
                    onRepositionEnd = {
                        isRepositioning = false
                        onPersistAnchorPosition(liveAnchorXFraction, liveAnchorYFraction)
                    },
                    onBoundsChanged = { rect ->
                        interactiveBoundsMap[bubble.threadId] = rect
                    },
                )
            }
        }

        // Expanded Quick-Reply Glassy Mystic-Smoke Pop-Up Card (genie open/close transition)
        val veilTheme = LocalVeilTheme.current
        val wallpaperTint = LocalWallpaperTint.current

        val activeBubble = visibleExpandedBubble ?: heldExpandedBubble
        if (activeBubble != null) {
            val isActiveNotificationBubble = activeBubble.hasActiveNotification()
            val cardBoundsPx = Rect(
                left = cardXPx,
                top = expandedCardYPx,
                right = cardXPx + estimatedCardWidthPx,
                bottom = expandedCardYPx + estimatedCardHeightPx,
            )
            val genieOriginPx = if (orbOriginInRootPx != androidx.compose.ui.geometry.Offset.Zero) {
                orbOriginInRootPx
            } else {
                androidx.compose.ui.geometry.Offset(
                    x = anchorXPx + bubbleSizePx * 0.5f,
                    y = anchorYPx + bubbleSizePx * 0.5f,
                )
            }
            val textFieldState = draftStatesByThreadId.getOrPut(activeBubble.threadId) { TextFieldState() }
            val inputFocusRequester = remember(activeBubble.threadId) { FocusRequester() }
            LaunchedEffect(showExpandedCard, activeBubble.threadId) {
                if (showExpandedCard) {
                    delay(120)
                    inputFocusRequester.requestFocus()
                    keyboardController?.show()
                }
            }
            val selectedAttachmentUri = attachmentsByThreadId[activeBubble.threadId]
            val hasAttachment = selectedAttachmentUri != null
            val glassSmokePalette = remember(isActiveNotificationBubble, veilTheme, wallpaperTint, adaptive.isOverrideActive) {
                resolveVeilGlassSmokePalette(
                    isNotificationOrange = isActiveNotificationBubble,
                    theme = veilTheme,
                    wallpaperTint = wallpaperTint,
                    isAdaptiveNightActive = adaptive.isOverrideActive,
                )
            }
            val cardVisuals = remember(veilTheme, adaptive) {
                resolveVeilSurfaceVisuals(
                    theme = veilTheme,
                    tier = VeilSurfaceTier.OVERLAY,
                    componentKey = VeilComponentKeys.NOTIFICATIONS,
                    wallpaperLuminance = adaptive.wallpaperLuminance,
                    isAdaptiveNightActive = adaptive.isOverrideActive,
                )
            }
            val cardSurfaceLuma = remember(cardVisuals, adaptive) {
                val bgLuma = adaptive.wallpaperLuminance.coerceIn(0f, 1f)
                val baseLuma = bgLuma + (cardVisuals.baseColor.luminance() - bgLuma) * cardVisuals.baseColor.alpha
                if (cardVisuals.scrimColor.alpha > 0.001f) {
                    baseLuma + (cardVisuals.scrimColor.luminance() - baseLuma) * cardVisuals.scrimColor.alpha
                } else {
                    baseLuma
                }.coerceIn(0f, 1f)
            }
            val useDarkCard = isActiveNotificationBubble ||
                adaptive.isOverrideActive ||
                glassSmokePalette.effectiveContentColor.luminance() >= 0.45f
            val primaryInk = if (isActiveNotificationBubble) {
                Color(0xFFFFF8F0)
            } else if (useDarkCard) {
                Color(0xFFF3F6FA)
            } else {
                Color(0xFF171A1F)
            }
            val secondaryInk = if (isActiveNotificationBubble) {
                Color(0xFFFFDFC2).copy(alpha = 0.78f)
            } else if (useDarkCard) {
                Color(0xFFB5C0CD)
            } else {
                Color(0xFF5D646E)
            }
            val actionIconColor = resolveAdaptiveColor(
                baseColor = primaryInk,
                backgroundLuminance = cardSurfaceLuma,
                adaptive = adaptive,
                allowLightSurfaceDeepening = !useDarkCard,
                rescueDarkOnDarkSurface = useDarkCard,
            )
            val activeSendBlue = if (isActiveNotificationBubble) {
                VeilNotificationAmberHighlight
            } else if (useDarkCard) {
                accentColor
            } else {
                Color(0xFF1A73E8)
            }

            val cardScope = rememberCoroutineScope()
            val cardOffsetX = remember(activeBubble.threadId) { Animatable(0f) }
            var isCardDismissing by remember(activeBubble.threadId) { mutableStateOf(false) }
            val dismissThresholdPx = (estimatedCardWidthPx * 0.30f).coerceIn(
                with(density) { 84.dp.toPx() },
                with(density) { 100.dp.toPx() },
            )
            val halfThresholdPx = dismissThresholdPx * 0.5f
            val absCardOffset = abs(cardOffsetX.value)
            val cardDragAlpha = if (absCardOffset <= halfThresholdPx) {
                1f
            } else {
                val fadeProgress = ((absCardOffset - halfThresholdPx) / dismissThresholdPx.coerceAtLeast(1f))
                    .coerceIn(0f, 1f)
                1f - fadeProgress * 0.65f
            }

            val latestActiveBubble by rememberUpdatedState(activeBubble)
            val latestThresholdPx by rememberUpdatedState(dismissThresholdPx)
            val latestContainerWidthPx by rememberUpdatedState(containerWidthPx)
            val latestOnSwipeLeftBubble by rememberUpdatedState(onSwipeLeftBubble)
            val latestOnSwipeRightBubble by rememberUpdatedState(onSwipeRightBubble)
            val latestOnCollapseBubble by rememberUpdatedState(onCollapseBubble)
            val latestOnOpenConversation by rememberUpdatedState(onOpenConversation)

            val openConversationLabel = stringResource(R.string.cd_quick_reply_open_conversation)
            val outerCornerDp = veilTheme.shape.largeCornerDp.dp
            val outerHorizontalPaddingDp = 10.dp
            val outerTopPaddingDp = 12.dp
            val outerBottomPaddingDp = 10.dp
            val innerCornerDp = (outerCornerDp - outerHorizontalPaddingDp).coerceAtLeast(12.dp)
            val expandedCardShape = RoundedCornerShape(outerCornerDp)
            val innerContainerShape = RoundedCornerShape(innerCornerDp)

            VeilGenieTransitionContainer(
                visible = showExpandedCard,
                orbOriginPx = genieOriginPx,
                boxBoundsPx = cardBoundsPx,
                isNotificationOrange = isActiveNotificationBubble,
                onExited = {
                    if (!showExpandedCard) {
                        heldExpandedBubble = null
                        onCardExited()
                    }
                },
            ) { genieModifier ->
            Surface(
                shape = expandedCardShape,
                color = Color.Transparent,
                border = null,
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
                modifier = genieModifier
                    .offset {
                        IntOffset(
                            x = (cardXPx + cardOffsetX.value).roundToInt(),
                            y = expandedCardYPx.roundToInt(),
                        )
                    }
                    .graphicsLayer { alpha = cardDragAlpha }
                    .width(cardWidthDp)
                    .veilGlassSmokeSurface(
                        tier = VeilSurfaceTier.OVERLAY,
                        isNotificationOrange = isActiveNotificationBubble,
                        componentKey = VeilComponentKeys.NOTIFICATIONS,
                        shape = expandedCardShape,
                        wallpaperLuminance = adaptive.wallpaperLuminance,
                        isAdaptiveNightActive = adaptive.isOverrideActive,
                    )
                    .onSizeChanged { cardSizePx = it }
                    .onGloballyPositioned { coords ->
                        interactiveBoundsMap["card_${activeBubble.threadId}"] = coords.boundsInRoot()
                    }
                    .nestedScroll(blockVerticalLauncherSwipeConnection)
                    .pointerInput(activeBubble.threadId) {
                        val touchSlop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (isCardDismissing) return@awaitEachGesture
                            var totalDx = 0f
                            var totalDy = 0f
                            var lastPos = down.position
                            var axisLocked = 0 // 0 = undecided, 1 = horizontal, 2 = vertical
                            var finishedCleanly = false

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    finishedCleanly = true
                                    break
                                }
                                val delta = change.position - lastPos
                                lastPos = change.position
                                totalDx += delta.x
                                totalDy += delta.y

                                if (axisLocked == 0) {
                                    if (change.isConsumed) break
                                    if (hypot(totalDx, totalDy) <= touchSlop) continue
                                    axisLocked = if (abs(totalDx) > abs(totalDy) * 1.15f) 1 else 2
                                }

                                if (axisLocked == 1 && !isCardDismissing) {
                                    change.consume()
                                    cardScope.launch {
                                        cardOffsetX.snapTo(cardOffsetX.value + delta.x)
                                    }
                                } else if (axisLocked == 2) {
                                    change.consume()
                                }
                            }

                            if (axisLocked == 1 && !isCardDismissing) {
                                val currentOffset = cardOffsetX.value
                                val threshold = latestThresholdPx
                                when {
                                    finishedCleanly && currentOffset > threshold -> {
                                        isCardDismissing = true
                                        keyboardController?.hide()
                                        cardScope.launch {
                                            val offscreenRight = maxOf(latestContainerWidthPx, threshold * 3.5f)
                                            cardOffsetX.animateTo(
                                                targetValue = offscreenRight,
                                                animationSpec = tween(durationMillis = 160),
                                            )
                                            draftStatesByThreadId.remove(latestActiveBubble.threadId)?.clearText()
                                            latestOnSwipeRightBubble(latestActiveBubble)
                                            latestOnCollapseBubble()
                                        }
                                    }
                                    finishedCleanly && currentOffset < -threshold -> {
                                        isCardDismissing = true
                                        keyboardController?.hide()
                                        cardScope.launch {
                                            val offscreenLeft = -maxOf(latestContainerWidthPx, threshold * 3.5f)
                                            cardOffsetX.animateTo(
                                                targetValue = offscreenLeft,
                                                animationSpec = tween(durationMillis = 160),
                                            )
                                            draftStatesByThreadId.remove(latestActiveBubble.threadId)?.clearText()
                                            latestOnSwipeLeftBubble(latestActiveBubble)
                                            latestOnCollapseBubble()
                                        }
                                    }
                                    else -> {
                                        cardScope.launch {
                                            cardOffsetX.animateTo(
                                                targetValue = 0f,
                                                animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    .testTag("quick_reply_expanded_card_${activeBubble.threadId}"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = outerHorizontalPaddingDp,
                            end = outerHorizontalPaddingDp,
                            top = outerTopPaddingDp,
                            bottom = outerBottomPaddingDp,
                        ),
                ) {
                    // Header row: 36dp circular contact avatar (tap to collapse) + sender name · timestamp
                    val relativeTimeText = rememberRelativeTimestampLabel(activeBubble.timestampMs)
                    val collapseBubbleLabel = stringResource(
                        R.string.cd_quick_reply_collapse_bubble,
                        activeBubble.senderName,
                    )
                    val headerAvatarFallbackBg = remember(activeBubble.senderName, accentColor) {
                        if (accentColor.luminance() > 0.65f) {
                            Color(0xFF2B3442)
                        } else {
                            accentColor.copy(alpha = 0.88f)
                        }
                    }
                    val headerBadgeBgColor = if (useDarkCard) Color(0xFF1B2028) else Color(0xFF282C34)
                    val headerBadgeBorderColor = if (useDarkCard) {
                        Color.White.copy(alpha = 0.72f)
                    } else {
                        Color.White.copy(alpha = 0.90f)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = false, radius = 22.dp),
                                    onClickLabel = collapseBubbleLabel,
                                    onClick = {
                                        if (!isCardDismissing) {
                                            keyboardController?.hide()
                                            latestOnCollapseBubble()
                                        }
                                    },
                                )
                                .semantics { contentDescription = collapseBubbleLabel }
                                .testTag("quick_reply_header_avatar_${activeBubble.threadId}"),
                        ) {
                            ContactAvatarCircle(
                                name = activeBubble.senderName,
                                initials = activeBubble.initials,
                                photoBitmap = activeBubble.photoBitmap,
                                size = 36.dp,
                                ringColor = if (isActiveNotificationBubble) VeilNotificationAmberHighlight else accentColor,
                                fallbackContainerColor = headerAvatarFallbackBg,
                                fallbackTextColor = Color.White,
                            )
                            if (activeBubble.unreadCount > 0) {
                                val badgeLabel = if (activeBubble.unreadCount > 99) {
                                    "99+"
                                } else {
                                    activeBubble.unreadCount.toString()
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 3.dp, y = (-3).dp)
                                        .widthIn(min = 16.dp)
                                        .height(16.dp)
                                        .clip(CircleShape)
                                        .background(headerBadgeBgColor)
                                        .border(1.dp, headerBadgeBorderColor, CircleShape)
                                        .padding(horizontal = 4.dp)
                                        .testTag("quick_reply_header_badge_${activeBubble.threadId}"),
                                ) {
                                    Text(
                                        text = badgeLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                        ),
                                        color = Color.White,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClickLabel = openConversationLabel,
                                    onClick = {
                                        if (!isCardDismissing) {
                                            latestOnOpenConversation(latestActiveBubble)
                                        }
                                    },
                                )
                                .testTag("quick_reply_header_${activeBubble.threadId}"),
                        ) {
                            Text(
                                text = activeBubble.senderName,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                ),
                                color = primaryInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Text(
                                text = " · ",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 13.sp,
                                ),
                                color = secondaryInk,
                                maxLines = 1,
                            )
                            Text(
                                text = relativeTimeText,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 13.sp,
                                ),
                                color = secondaryInk,
                                maxLines = 1,
                            )
                        }

                        IconButton(
                            onClick = {
                                if (!isCardDismissing) {
                                    keyboardController?.hide()
                                    latestOnCollapseBubble()
                                }
                            },
                            modifier = Modifier.testTag("quick_reply_close_${activeBubble.threadId}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = collapseBubbleLabel,
                                tint = primaryInk.copy(alpha = 0.88f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    // Concentric rounded inner shaded container wrapping message preview and composer
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .veilGlassItemPill(
                                shape = innerContainerShape,
                                isNotificationOrange = isActiveNotificationBubble,
                            )
                            .padding(vertical = 10.dp)
                            .testTag("quick_reply_inner_container_${activeBubble.threadId}"),
                    ) {
                        // Incoming message preview area: ONLY rendered when an actual incoming message exists.
                        if (activeBubble.messageText.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClickLabel = openConversationLabel,
                                        onClick = {
                                            if (!isCardDismissing) {
                                                latestOnOpenConversation(latestActiveBubble)
                                            }
                                        },
                                    )
                                    .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                                    .testTag("quick_reply_preview_area_${activeBubble.threadId}"),
                            ) {
                                Text(
                                    text = activeBubble.messageText,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 14.5.sp,
                                        lineHeight = 20.sp,
                                    ),
                                    color = primaryInk.copy(alpha = 0.92f),
                                    maxLines = 5,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState()),
                                )
                            }
                        }

                        // Bottom attachment + input pill + Microphone + Send buttons.
                        // Strictly consume all unconsumed down/up pointer events across the entire
                        // input bar (even when the text field is empty or Send is disabled) so taps
                        // can never propagate to any parent or backdrop click handler.
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(activeBubble.threadId) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(
                                            requireUnconsumed = false,
                                            pass = PointerEventPass.Main,
                                        )
                                        if (!down.isConsumed) {
                                            down.consume()
                                        }
                                        while (true) {
                                            val event = awaitPointerEvent(PointerEventPass.Main)
                                            val anyPressed = event.changes.any { it.pressed }
                                            if (!anyPressed) {
                                                event.changes.forEach { change ->
                                                    if (!change.isConsumed) {
                                                        change.consume()
                                                    }
                                                }
                                                break
                                            }
                                        }
                                    }
                                }
                                .testTag("quick_reply_input_bar_${activeBubble.threadId}"),
                        ) {
                            val canSend = textFieldState.text.isNotBlank() || hasAttachment
                            val sendCurrentReply: () -> Unit = {
                                val messageToSend = textFieldState.text.toString()
                                if (messageToSend.isNotBlank() || hasAttachment) {
                                    textFieldState.clearText()
                                    onSendReply(activeBubble, messageToSend)
                                }
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                if (selectedAttachmentUri != null) {
                                    val attachmentLabel = remember(selectedAttachmentUri) {
                                        selectedAttachmentUri.lastPathSegment
                                            ?.substringAfterLast('/')
                                            ?.substringAfterLast(':')
                                            ?.takeIf { it.isNotBlank() }
                                    }
                                    val attachmentShape = RoundedCornerShape(14.dp)
                                    Surface(
                                        shape = attachmentShape,
                                        color = Color.Transparent,
                                        border = null,
                                        modifier = Modifier
                                            .padding(start = 12.dp, end = 12.dp, bottom = 6.dp)
                                            .veilGlassItemPill(
                                                shape = attachmentShape,
                                                isNotificationOrange = isActiveNotificationBubble,
                                                isHighlighted = true,
                                            )
                                            .testTag("quick_reply_attachment_chip_${activeBubble.threadId}"),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(start = 10.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.AttachFile,
                                                contentDescription = null,
                                                tint = activeSendBlue,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = attachmentLabel
                                                    ?: stringResource(R.string.quick_reply_attachment_selected),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = primaryInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            IconButton(
                                                onClick = { onClearAttachment(activeBubble.threadId) },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("quick_reply_clear_attachment_${activeBubble.threadId}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Close,
                                                    contentDescription = stringResource(R.string.cd_quick_reply_remove_attachment),
                                                    tint = secondaryInk,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp),
                                ) {
                                    // Compact attachment icon target (36dp x 42dp)
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(width = 36.dp, height = 42.dp)
                                            .clip(CircleShape)
                                            .clickable(
                                                onClickLabel = stringResource(R.string.cd_quick_reply_attach),
                                                onClick = { onLaunchAttachmentPicker(activeBubble) },
                                            )
                                            .testTag("quick_reply_attach_${activeBubble.threadId}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AttachFile,
                                            contentDescription = stringResource(R.string.cd_quick_reply_attach),
                                            tint = if (hasAttachment) {
                                                activeSendBlue
                                            } else {
                                                actionIconColor.copy(alpha = 0.88f)
                                            },
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(4.dp))

                                    val inputPillShape = RoundedCornerShape(50)
                                    Surface(
                                        shape = inputPillShape,
                                        color = Color.Transparent,
                                        border = null,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 42.dp)
                                            .veilGlassItemPill(
                                                shape = inputPillShape,
                                                isNotificationOrange = isActiveNotificationBubble,
                                                isHighlighted = hasAttachment,
                                            )
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = { inputFocusRequester.requestFocus() },
                                            )
                                            .testTag("quick_reply_input_container_${activeBubble.threadId}"),
                                    ) {
                                        val placeholderText = rememberQuickReplyComposerPlaceholder(activeBubble)
                                        BasicTextField(
                                            state = textFieldState,
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                color = primaryInk,
                                                fontSize = 14.sp,
                                            ),
                                            cursorBrush = SolidColor(activeSendBlue),
                                            keyboardOptions = KeyboardOptions(
                                                capitalization = KeyboardCapitalization.Sentences,
                                                imeAction = ImeAction.Send,
                                            ),
                                            onKeyboardAction = {
                                                sendCurrentReply()
                                            },
                                            lineLimits = TextFieldLineLimits.MultiLine(
                                                minHeightInLines = 1,
                                                maxHeightInLines = 3,
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(inputFocusRequester)
                                                .veilFocusGuard(scrollKey = textFieldState.text.length)
                                                .testTag("quick_reply_input_${activeBubble.threadId}"),
                                            decorator = { innerTextField ->
                                                Box(
                                                    contentAlignment = Alignment.CenterStart,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                                ) {
                                                    if (textFieldState.text.isEmpty()) {
                                                        Text(
                                                            text = placeholderText,
                                                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                                            color = secondaryInk.copy(alpha = 0.85f),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                    innerTextField()
                                                }
                                            },
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(4.dp))

                                    // Compact microphone icon target (36dp x 42dp)
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(width = 36.dp, height = 42.dp)
                                            .clip(CircleShape)
                                            .clickable(
                                                onClickLabel = stringResource(R.string.cd_quick_reply_mic),
                                                onClick = { onLaunchVoiceInput(activeBubble) },
                                            )
                                            .testTag("quick_reply_mic_${activeBubble.threadId}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Mic,
                                            contentDescription = stringResource(R.string.cd_quick_reply_mic),
                                            tint = actionIconColor.copy(alpha = 0.88f),
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(6.dp))

                                    // Send button container: strictly consumes pointer/tap events even when
                                    // the text field and attachment are empty so taps never fall through.
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .pointerInput(activeBubble.threadId, canSend) {
                                                awaitEachGesture {
                                                    val down = awaitFirstDown(
                                                        requireUnconsumed = false,
                                                        pass = PointerEventPass.Main,
                                                    )
                                                    if (!down.isConsumed) {
                                                        down.consume()
                                                    }
                                                    while (true) {
                                                        val event = awaitPointerEvent(PointerEventPass.Main)
                                                        val anyPressed = event.changes.any { it.pressed }
                                                        if (!anyPressed) {
                                                            event.changes.forEach { change ->
                                                                if (!change.isConsumed) {
                                                                    change.consume()
                                                                }
                                                            }
                                                            break
                                                        }
                                                    }
                                                }
                                            }
                                            .testTag("quick_reply_send_container_${activeBubble.threadId}"),
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(width = 36.dp, height = 42.dp)
                                                .clip(CircleShape)
                                                .clickable(
                                                    enabled = canSend,
                                                    onClickLabel = stringResource(R.string.cd_quick_reply_send),
                                                    onClick = {
                                                        if (canSend) {
                                                            sendCurrentReply()
                                                        }
                                                    },
                                                )
                                                .testTag("quick_reply_send_${activeBubble.threadId}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Outlined.Send,
                                                contentDescription = stringResource(R.string.cd_quick_reply_send),
                                                tint = if (canSend) {
                                                    activeSendBlue
                                                } else {
                                                    actionIconColor.copy(alpha = 0.45f)
                                                },
                                                modifier = Modifier.size(21.dp),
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

@Composable
private fun FloatingContactBubbleItem(
    bubble: ContactBubbleThread,
    anchorXPx: Float,
    bubbleYPx: Float,
    bubbleSizeDp: androidx.compose.ui.unit.Dp,
    isRepositioning: Boolean,
    accentColor: Color,
    onTap: () -> Unit,
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit,
    onRepositionStart: () -> Unit,
    onRepositionDelta: (Float, Float) -> Unit,
    onRepositionEnd: () -> Unit,
    onBoundsChanged: (Rect) -> Unit,
) {
    val veilTheme = LocalVeilTheme.current
    val density = LocalDensity.current
    val adaptive = LocalAdaptiveContrast.current
    val scope = rememberCoroutineScope()

    val swipeOffsetX = remember(bubble.threadId) { Animatable(0f) }
    val swipeTriggerPx = with(density) { 64.dp.toPx() }
    val dragScale by animateFloatAsState(
        targetValue = if (isRepositioning) 1.10f else 1.0f,
        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
        label = "bubble_drag_scale",
    )

    var bubbleBounds by remember { mutableStateOf(Rect.Zero) }
    val regionContrast = rememberAnimatedUnifiedAdaptiveContrast(bubbleBounds)
    val isLightRegion = regionContrast.isDarkForeground
    val regionLuminance = if (isLightRegion) 0.78f else 0.22f
    val isActiveNotification = bubble.hasActiveNotification()
    val adaptiveRingColor = when {
        isRepositioning -> accentColor
        isActiveNotification -> VeilNotificationAmberHighlight
        adaptive.isOverrideActive -> resolveAdaptiveColor(
            baseColor = accentColor.copy(alpha = 0.86f),
            backgroundLuminance = regionLuminance,
            adaptive = adaptive,
            rescueDarkOnDarkSurface = true,
        )
        isLightRegion -> Color.White.copy(alpha = 0.92f)
        else -> Color.White.copy(alpha = 0.48f)
    }

    val badgeContainerColor = if (adaptive.isOverrideActive) {
        Color(0xFF1B2028)
    } else {
        Color(0xFF282C34)
    }
    val badgeBorderColor = if (isLightRegion || adaptive.isOverrideActive) {
        Color.White.copy(alpha = 0.78f)
    } else {
        Color.White.copy(alpha = 0.35f)
    }

    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnSwipeLeft by rememberUpdatedState(onSwipeLeft)
    val latestOnSwipeRight by rememberUpdatedState(onSwipeRight)
    val latestOnRepositionStart by rememberUpdatedState(onRepositionStart)
    val latestOnRepositionDelta by rememberUpdatedState(onRepositionDelta)
    val latestOnRepositionEnd by rememberUpdatedState(onRepositionEnd)
    val latestSwipeTriggerPx by rememberUpdatedState(swipeTriggerPx)

    val cdLabel = stringResource(R.string.cd_quick_reply_bubble, bubble.senderName, bubble.unreadCount)
    val avatarFallbackBg = remember(bubble.senderName, accentColor) {
        if (accentColor.luminance() > 0.65f) {
            Color(0xFF2B3442)
        } else {
            accentColor.copy(alpha = 0.88f)
        }
    }

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    x = (anchorXPx + swipeOffsetX.value).roundToInt(),
                    y = bubbleYPx.roundToInt(),
                )
            }
            .size(bubbleSizeDp)
            .graphicsLayer {
                scaleX = dragScale
                scaleY = dragScale
            }
            .onGloballyPositioned { coords ->
                val rect = coords.boundsInRoot()
                bubbleBounds = rect
                onBoundsChanged(rect)
            }
            .semantics { contentDescription = cdLabel }
            .pointerInput(bubble.threadId) {
                val touchSlop = viewConfiguration.touchSlop
                val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    down.consume()

                    var lastPos = down.position
                    var totalDx = 0f
                    var totalDy = 0f
                    var draggingAnchor = false
                    var swiping = false
                    var pointerActive = true

                    val longPressJob = scope.launch {
                        delay(longPressTimeoutMs)
                        if (pointerActive && !swiping && hypot(totalDx, totalDy) <= touchSlop) {
                            draggingAnchor = true
                            latestOnRepositionStart()
                        }
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break

                            if (!change.pressed) {
                                pointerActive = false
                                longPressJob.cancel()
                                change.consume()
                                when {
                                    draggingAnchor -> {
                                        latestOnRepositionEnd()
                                    }
                                    swiping -> {
                                        val finalOffset = swipeOffsetX.value
                                        val elapsedMs = (change.uptimeMillis - down.uptimeMillis).coerceAtLeast(1L)
                                        val velocityX = (totalDx / elapsedMs) * 1000f
                                        val trigger = latestSwipeTriggerPx
                                        when {
                                            finalOffset > trigger || (totalDx > touchSlop * 2f && velocityX > 520f) -> {
                                                scope.launch {
                                                    swipeOffsetX.animateTo(
                                                        targetValue = trigger * 2.2f,
                                                        animationSpec = tween(130),
                                                    )
                                                    latestOnSwipeRight()
                                                }
                                            }
                                            finalOffset < -trigger || (totalDx < -touchSlop * 2f && velocityX < -520f) -> {
                                                scope.launch {
                                                    swipeOffsetX.animateTo(
                                                        targetValue = -trigger * 2.2f,
                                                        animationSpec = tween(130),
                                                    )
                                                    latestOnSwipeLeft()
                                                }
                                            }
                                            else -> {
                                                scope.launch {
                                                    swipeOffsetX.animateTo(
                                                        targetValue = 0f,
                                                        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    else -> {
                                        latestOnTap()
                                    }
                                }
                                break
                            }

                            val delta = change.position - lastPos
                            lastPos = change.position
                            totalDx += delta.x
                            totalDy += delta.y
                            change.consume()

                            if (draggingAnchor) {
                                latestOnRepositionDelta(delta.x, delta.y)
                            } else if (!swiping) {
                                if (hypot(totalDx, totalDy) > touchSlop) {
                                    longPressJob.cancel()
                                    swiping = true
                                    scope.launch {
                                        swipeOffsetX.snapTo(totalDx)
                                    }
                                }
                            } else {
                                scope.launch {
                                    swipeOffsetX.snapTo(totalDx)
                                }
                            }
                        }
                    } finally {
                        pointerActive = false
                        longPressJob.cancel()
                    }
                }
            }
            .testTag("quick_reply_bubble_${bubble.threadId}"),
    ) {
        // Subtle directional swipe action indicator behind/beside bubble when swiping
        val currentSwipe = swipeOffsetX.value
        val swipeProgress = (abs(currentSwipe) / swipeTriggerPx).coerceIn(0f, 1f)
        if (swipeProgress > 0.15f) {
            val isRight = currentSwipe > 0f
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(if (isRight) Alignment.CenterStart else Alignment.CenterEnd)
                    .offset {
                        IntOffset(
                            x = with(density) { (if (isRight) -34.dp else 34.dp).roundToPx() },
                            y = 0,
                        )
                    }
                    .size(28.dp)
                    .alpha(swipeProgress)
                    .clip(CircleShape)
                    .background(badgeContainerColor.copy(alpha = 0.88f))
                    .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape),
            ) {
                Icon(
                    imageVector = if (isRight) Icons.Outlined.DoneAll else Icons.Outlined.Close,
                    contentDescription = stringResource(
                        if (isRight) R.string.cd_quick_reply_mark_read else R.string.cd_quick_reply_dismiss,
                    ),
                    tint = if (isRight && swipeProgress >= 0.99f) accentColor else Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        // Glowing notification orange outer halo when bubble has an active notification
        if (isActiveNotification) {
            androidx.compose.foundation.Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { clip = false },
            ) {
                val radius = size.minDimension * 0.5f
                drawCircle(
                    brush = androidx.compose.ui.graphics.Brush.radialGradient(
                        colorStops = arrayOf(
                            0.62f to VeilNotificationOrangeCore.copy(alpha = 0.58f),
                            0.84f to VeilNotificationAmberGlow.copy(alpha = 0.34f),
                            1.00f to Color.Transparent,
                        ),
                        center = center,
                        radius = radius * 1.48f,
                    ),
                    radius = radius * 1.48f,
                    center = center,
                )
            }
        }

        // Main circular contact photo or monogram avatar
        ContactAvatarCircle(
            name = bubble.senderName,
            initials = bubble.initials,
            photoBitmap = bubble.photoBitmap,
            size = bubbleSizeDp,
            ringColor = adaptiveRingColor,
            fallbackContainerColor = avatarFallbackBg,
            fallbackTextColor = Color.White,
            modifier = Modifier
                .then(
                    if (isActiveNotification) {
                        Modifier.border(
                            width = 2.dp,
                            brush = androidx.compose.ui.graphics.Brush.linearGradient(
                                colors = listOf(
                                    VeilNotificationAmberGlow,
                                    VeilNotificationOrangeCore,
                                    VeilNotificationAmberHighlight,
                                ),
                            ),
                            shape = CircleShape,
                        )
                    } else {
                        Modifier
                    },
                )
                .shadow(
                    elevation = if (isRepositioning) 14.dp else 8.dp,
                    shape = CircleShape,
                    clip = false,
                ),
        )

        // Small circular unread count badge on top-right corner
        if (bubble.unreadCount > 0) {
            val badgeLabel = if (bubble.unreadCount > 99) "99+" else bubble.unreadCount.toString()
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-2).dp)
                    .widthIn(min = 20.dp)
                    .height(20.dp)
                    .clip(CircleShape)
                    .background(badgeContainerColor)
                    .border(1.dp, badgeBorderColor, CircleShape)
                    .padding(horizontal = 5.dp)
                    .testTag("quick_reply_badge_${bubble.threadId}"),
            ) {
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                    ),
                    color = Color.White,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun rememberRelativeTimestampLabel(timestampMs: Long): String {
    val nowLabel = stringResource(R.string.quick_reply_time_now)
    val isForegroundInteractive by com.example.ui.rememberIsForegroundInteractive()
    var nowMs by androidx.compose.runtime.remember(timestampMs) {
        androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis())
    }
    LaunchedEffect(timestampMs, isForegroundInteractive) {
        nowMs = System.currentTimeMillis()
        if (!isForegroundInteractive) return@LaunchedEffect
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val diffMs = (nowMs - timestampMs).coerceAtLeast(0L)
    val diffMinutes = diffMs / 60_000L
    val diffHours = diffMinutes / 60L
    val diffDays = diffHours / 24L
    return when {
        diffMinutes < 1L -> nowLabel
        diffMinutes < 60L -> "${diffMinutes}m"
        diffHours < 24L -> "${diffHours}h"
        else -> "${diffDays}d"
    }
}

@Composable
private fun rememberQuickReplyComposerPlaceholder(bubble: ContactBubbleThread): String {
    val context = LocalContext.current
    val resolvedChannel = remember(
        bubble.threadId,
        bubble.hasReplyAction,
        bubble.replyChannelName,
        bubble.packageName,
    ) {
        bubble.replyChannelName?.trim()?.takeIf { it.isNotEmpty() }
            ?: if (bubble.hasReplyAction) {
                VeilNotificationListener.resolveAppDisplayName(context, bubble.packageName)
            } else {
                VeilNotificationListener.resolveDefaultMessagingChannelName(context)
            }
    }
    return when {
        bubble.hasReplyAction && !resolvedChannel.isNullOrBlank() ->
            stringResource(R.string.quick_reply_placeholder_reply_via, resolvedChannel)
        bubble.hasReplyAction ->
            stringResource(R.string.quick_reply_placeholder_reply_fallback)
        !resolvedChannel.isNullOrBlank() ->
            stringResource(R.string.quick_reply_placeholder_send_via, resolvedChannel)
        else ->
            stringResource(R.string.quick_reply_placeholder_message_fallback)
    }
}

private fun TextFieldState.insertSpokenText(rawSpoken: String) {
    val clean = rawSpoken.trim()
    if (clean.isEmpty()) return
    edit {
        val currentText = asCharSequence()
        val selStart = selection.min.coerceIn(0, currentText.length)
        val selEnd = selection.max.coerceIn(selStart, currentText.length)
        val beforeChar = if (selStart > 0) currentText[selStart - 1] else null
        val afterChar = if (selEnd < currentText.length) currentText[selEnd] else null
        val prefix = if (beforeChar != null && !beforeChar.isWhitespace()) " " else ""
        val suffix = if (afterChar != null && !afterChar.isWhitespace()) " " else ""
        val insertion = "$prefix$clean$suffix"
        replace(selStart, selEnd, insertion)
        selection = TextRange(selStart + insertion.length)
    }
}
