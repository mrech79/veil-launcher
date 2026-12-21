package com.example.ui.components

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.model.ContactBubbleThread
import com.example.model.QuickReplyBubbleDefaults
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.rememberAnimatedUnifiedAdaptiveContrast
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun QuickReplyContactBubblesOverlay(
    bubbles: List<ContactBubbleThread>,
    expandedBubbleId: String?,
    draftsByThreadId: Map<String, String>,
    attachmentsByThreadId: Map<String, Uri> = emptyMap(),
    anchorXFraction: Float?,
    anchorYFraction: Float?,
    surfaceOpacity: Float,
    onTapBubble: (ContactBubbleThread) -> Unit,
    onCollapseBubble: () -> Unit,
    onSwipeLeftBubble: (ContactBubbleThread) -> Unit,
    onSwipeRightBubble: (ContactBubbleThread) -> Unit,
    onPersistAnchorPosition: (Float, Float) -> Unit,
    onDraftChange: (String, String) -> Unit,
    onLaunchAttachmentPicker: (ContactBubbleThread) -> Unit = {},
    onClearAttachment: (String) -> Unit = {},
    onLaunchVoiceInput: (ContactBubbleThread) -> Unit,
    onSendReply: (ContactBubbleThread, String) -> Unit,
    onOpenConversation: (ContactBubbleThread) -> Unit = {},
    onOverlayBoundsChanged: (List<Rect>) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (bubbles.isEmpty()) {
        LaunchedEffect(Unit) {
            onOverlayBoundsChanged(emptyList())
        }
        return
    }

    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val adaptive = LocalAdaptiveContrast.current
    val accentColor = LocalVeilAccent.current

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

    val interactiveBoundsMap = remember { mutableStateMapOf<String, Rect>() }
    LaunchedEffect(bubbles, expandedBubbleId, interactiveBoundsMap.toMap()) {
        val activeIds = bubbles.mapTo(mutableSetOf()) { it.threadId }
        interactiveBoundsMap.keys.toList().forEach { key ->
            val isCardKey = key.startsWith("card_")
            val cleanId = if (isCardKey) key.removePrefix("card_") else key
            if (cleanId !in activeIds || (isCardKey && cleanId != expandedBubbleId)) {
                interactiveBoundsMap.remove(key)
            }
        }
        onOverlayBoundsChanged(interactiveBoundsMap.values.filter { it != Rect.Zero })
    }

    val expandedBubble = remember(bubbles, expandedBubbleId) {
        expandedBubbleId?.let { id -> bubbles.firstOrNull { it.threadId == id } }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .zIndex(20f),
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
        if (expandedBubble != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onCollapseBubble,
                    )
                    .testTag("quick_reply_outside_scrim"),
            )
        }

        // Stacked Contact Bubbles
        val stepPx = bubbleSizePx + stackGapPx
        bubbles.forEachIndexed { index, bubble ->
            val rawY = if (stackDownward) {
                anchorYPx + index * stepPx
            } else {
                anchorYPx - index * stepPx
            }
            val bubbleYPx = rawY.coerceIn(minAnchorYPx, maxAnchorYPx)
            val isThisExpanded = bubble.threadId == expandedBubbleId

            FloatingContactBubbleItem(
                bubble = bubble,
                anchorXPx = anchorXPx,
                bubbleYPx = bubbleYPx,
                bubbleSizeDp = bubbleSizeDp,
                isExpanded = isThisExpanded,
                isRepositioning = isRepositioning,
                accentColor = accentColor,
                onTap = { onTapBubble(bubble) },
                onSwipeLeft = { onSwipeLeftBubble(bubble) },
                onSwipeRight = { onSwipeRightBubble(bubble) },
                onRepositionStart = {
                    if (expandedBubbleId != null) {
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

        // Expanded Quick-Reply Frosted-Glass Pop-Up Card
        val veilTheme = LocalVeilTheme.current
        AnimatedVisibility(
            visible = expandedBubble != null && !isRepositioning,
            enter = fadeIn(animationSpec = veilTheme.motion.snappy.toAnimationSpec()) + scaleIn(
                initialScale = 0.92f,
                transformOrigin = if (activeXFraction >= 0.5f) {
                    TransformOrigin(1f, 0.5f)
                } else {
                    TransformOrigin(0f, 0.5f)
                },
                animationSpec = veilTheme.motion.settle.toAnimationSpec(),
            ),
            exit = fadeOut(animationSpec = veilTheme.motion.snappy.toAnimationSpec()) + scaleOut(
                targetScale = 0.94f,
                animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
            ),
        ) {
            val activeBubble = expandedBubble ?: return@AnimatedVisibility
            val index = bubbles.indexOfFirst { it.threadId == activeBubble.threadId }.coerceAtLeast(0)
            val bubbleYPx = (if (stackDownward) anchorYPx + index * stepPx else anchorYPx - index * stepPx)
                .coerceIn(minAnchorYPx, maxAnchorYPx)

            val bubbleCenterX = anchorXPx + bubbleSizePx / 2f
            val opensToLeft = bubbleCenterX >= containerWidthPx / 2f

            var cardSizePx by remember(activeBubble.threadId) { mutableStateOf(IntSize.Zero) }
            val gapPx = with(density) { 10.dp.toPx() }
            val maxCardWidthDp = (maxWidth - bubbleSizeDp - 34.dp).coerceIn(296.dp, 336.dp)
            val defaultCardWidthPx = with(density) { maxCardWidthDp.toPx() }
            val estimatedWidthPx = if (cardSizePx.width > 0) cardSizePx.width.toFloat() else defaultCardWidthPx
            val estimatedHeightPx = if (cardSizePx.height > 0) {
                cardSizePx.height.toFloat()
            } else {
                with(density) { 156.dp.toPx() }
            }

            val rawCardX = if (opensToLeft) {
                anchorXPx - gapPx - estimatedWidthPx
            } else {
                anchorXPx + bubbleSizePx + gapPx
            }
            val maxCardX = (containerWidthPx - estimatedWidthPx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
            val clampedCardX = rawCardX.coerceIn(edgeMarginPx, maxCardX)

            val bottomSafePx = maxOf(navBottomPx, imeBottomPx) + with(density) { 14.dp.toPx() }
            val maxCardY = (containerHeightPx - bottomSafePx - estimatedHeightPx).coerceAtLeast(topMarginPx)
            val bubbleCenterY = bubbleYPx + bubbleSizePx / 2f
            val clampedCardY = (bubbleCenterY - estimatedHeightPx * 0.42f).coerceIn(topMarginPx, maxCardY)

            val draftText = draftsByThreadId[activeBubble.threadId].orEmpty()
            val selectedAttachmentUri = attachmentsByThreadId[activeBubble.threadId]
            val hasAttachment = selectedAttachmentUri != null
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
            val useDarkCard = adaptive.isOverrideActive ||
                cardVisuals.effectiveContentColor.luminance() >= 0.45f
            val primaryInk = if (useDarkCard) {
                Color(0xFFF3F6FA)
            } else {
                Color(0xFF171A1F)
            }
            val secondaryInk = if (useDarkCard) {
                Color(0xFFB5C0CD)
            } else {
                Color(0xFF5D646E)
            }
            val pillBgColor = if (useDarkCard) {
                Color.White.copy(alpha = 0.09f)
            } else {
                Color(0xFFE7EAEE).copy(alpha = 0.82f)
            }
            val pillBorderColor = if (useDarkCard) {
                Color.White.copy(alpha = 0.20f)
            } else {
                Color.Black.copy(alpha = 0.14f)
            }
            val actionIconColor = resolveAdaptiveColor(
                baseColor = primaryInk,
                backgroundLuminance = cardSurfaceLuma,
                adaptive = adaptive,
                allowLightSurfaceDeepening = !useDarkCard,
                rescueDarkOnDarkSurface = useDarkCard,
            )
            val activeSendBlue = if (useDarkCard) {
                Color(0xFF4C9BFF)
            } else {
                Color(0xFF1A73E8)
            }

            val cardScope = rememberCoroutineScope()
            val cardOffsetX = remember(activeBubble.threadId) { Animatable(0f) }
            var isCardDismissing by remember(activeBubble.threadId) { mutableStateOf(false) }
            val dismissThresholdPx = (estimatedWidthPx * 0.30f).coerceIn(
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
            val innerContainerBgColor = if (useDarkCard) {
                Color.White.copy(alpha = 0.08f)
            } else {
                Color.Black.copy(alpha = 0.055f)
            }
            val innerContainerBorderColor = if (useDarkCard) {
                Color.White.copy(alpha = 0.14f)
            } else {
                Color.Black.copy(alpha = 0.08f)
            }

            Surface(
                shape = expandedCardShape,
                color = Color.Transparent,
                border = null,
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (clampedCardX + cardOffsetX.value).roundToInt(),
                            y = clampedCardY.roundToInt(),
                        )
                    }
                    .graphicsLayer { alpha = cardDragAlpha }
                    .widthIn(min = 248.dp, max = maxCardWidthDp)
                    .veilSurface(
                        tier = VeilSurfaceTier.OVERLAY,
                        componentKey = VeilComponentKeys.NOTIFICATIONS,
                        shape = expandedCardShape,
                        wallpaperLuminance = adaptive.wallpaperLuminance,
                        isAdaptiveNightActive = adaptive.isOverrideActive,
                    )
                    .onSizeChanged { cardSizePx = it }
                    .onGloballyPositioned { coords ->
                        interactiveBoundsMap["card_${activeBubble.threadId}"] = coords.boundsInRoot()
                    }
                    .pointerInput(activeBubble.threadId) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { change, dragAmount ->
                                if (isCardDismissing) return@detectHorizontalDragGestures
                                change.consume()
                                cardScope.launch {
                                    cardOffsetX.snapTo(cardOffsetX.value + dragAmount)
                                }
                            },
                            onDragEnd = {
                                if (isCardDismissing) return@detectHorizontalDragGestures
                                val currentOffset = cardOffsetX.value
                                val threshold = latestThresholdPx
                                when {
                                    currentOffset > threshold -> {
                                        isCardDismissing = true
                                        cardScope.launch {
                                            val offscreenRight = maxOf(latestContainerWidthPx, threshold * 3.5f)
                                            cardOffsetX.animateTo(
                                                targetValue = offscreenRight,
                                                animationSpec = tween(durationMillis = 160),
                                            )
                                            latestOnSwipeRightBubble(latestActiveBubble)
                                            latestOnCollapseBubble()
                                        }
                                    }
                                    currentOffset < -threshold -> {
                                        isCardDismissing = true
                                        cardScope.launch {
                                            val offscreenLeft = -maxOf(latestContainerWidthPx, threshold * 3.5f)
                                            cardOffsetX.animateTo(
                                                targetValue = offscreenLeft,
                                                animationSpec = tween(durationMillis = 160),
                                            )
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
                            },
                            onDragCancel = {
                                if (isCardDismissing) return@detectHorizontalDragGestures
                                cardScope.launch {
                                    cardOffsetX.animateTo(
                                        targetValue = 0f,
                                        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                                    )
                                }
                            },
                        )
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
                    // Sender header row above the inner shaded container, aligned with its left edge
                    val relativeTimeText = rememberRelativeTimestampLabel(activeBubble.timestampMs)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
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
                            .padding(bottom = 8.dp)
                            .testTag("quick_reply_header_${activeBubble.threadId}"),
                    ) {
                        Text(
                            text = activeBubble.senderName,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                            ),
                            color = primaryInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = relativeTimeText,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = secondaryInk,
                            maxLines = 1,
                        )
                    }

                    // Concentric rounded inner shaded container wrapping message preview and composer
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(innerContainerShape)
                            .background(innerContainerBgColor, innerContainerShape)
                            .border(0.75.dp, innerContainerBorderColor, innerContainerShape)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("quick_reply_inner_container_${activeBubble.threadId}"),
                    ) {
                        // Incoming message preview area: ONLY header & this section open the messaging app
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
                                .padding(bottom = 8.dp)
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
                            val canSend = draftText.isNotBlank() || hasAttachment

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
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = pillBgColor,
                                        border = BorderStroke(1.dp, activeSendBlue.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .padding(bottom = 6.dp)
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
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    // Attachment icon button (48dp minimum touch target)
                                    IconButton(
                                        onClick = { onLaunchAttachmentPicker(activeBubble) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                            .size(48.dp)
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
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }

                                    val inputFocusRequester = remember(activeBubble.threadId) { FocusRequester() }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = pillBgColor,
                                        border = BorderStroke(1.dp, pillBorderColor),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 42.dp)
                                            .clip(RoundedCornerShape(50))
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = { inputFocusRequester.requestFocus() },
                                            )
                                            .testTag("quick_reply_input_container_${activeBubble.threadId}"),
                                    ) {
                                        BasicTextField(
                                            value = draftText,
                                            onValueChange = { value ->
                                                onDraftChange(activeBubble.threadId, value)
                                            },
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                color = primaryInk,
                                                fontSize = 14.sp,
                                            ),
                                            cursorBrush = SolidColor(activeSendBlue),
                                            keyboardOptions = KeyboardOptions(
                                                capitalization = KeyboardCapitalization.Sentences,
                                                imeAction = ImeAction.Send,
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onSend = {
                                                    if (canSend) {
                                                        onSendReply(activeBubble, draftText)
                                                    }
                                                },
                                            ),
                                            maxLines = 3,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(inputFocusRequester)
                                                .testTag("quick_reply_input_${activeBubble.threadId}"),
                                            decorationBox = { innerTextField ->
                                                Box(
                                                    contentAlignment = Alignment.CenterStart,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                                ) {
                                                    if (draftText.isEmpty()) {
                                                        Text(
                                                            text = stringResource(R.string.quick_reply_type_message),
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

                                    // Microphone icon button (48dp minimum touch target)
                                    IconButton(
                                        onClick = { onLaunchVoiceInput(activeBubble) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                            .size(48.dp)
                                            .testTag("quick_reply_mic_${activeBubble.threadId}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Mic,
                                            contentDescription = stringResource(R.string.cd_quick_reply_mic),
                                            tint = actionIconColor.copy(alpha = 0.88f),
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }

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
                                        IconButton(
                                            onClick = {
                                                if (canSend) {
                                                    onSendReply(activeBubble, draftText)
                                                }
                                            },
                                            enabled = canSend,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                                .size(48.dp)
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
                                                modifier = Modifier.size(22.dp),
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

@Composable
private fun FloatingContactBubbleItem(
    bubble: ContactBubbleThread,
    anchorXPx: Float,
    bubbleYPx: Float,
    bubbleSizeDp: androidx.compose.ui.unit.Dp,
    isExpanded: Boolean,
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
        targetValue = when {
            isRepositioning -> 1.10f
            isExpanded -> 1.04f
            else -> 1.0f
        },
        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
        label = "bubble_drag_scale",
    )

    var bubbleBounds by remember { mutableStateOf(Rect.Zero) }
    val regionContrast = rememberAnimatedUnifiedAdaptiveContrast(bubbleBounds)
    val isLightRegion = regionContrast.isDarkForeground
    val regionLuminance = if (isLightRegion) 0.78f else 0.22f
    val adaptiveRingColor = when {
        isRepositioning || isExpanded -> accentColor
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
                        fontWeight = FontWeight.Bold,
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
    var nowMs by androidx.compose.runtime.remember(timestampMs) {
        androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis())
    }
    LaunchedEffect(timestampMs) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(30_000L)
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
