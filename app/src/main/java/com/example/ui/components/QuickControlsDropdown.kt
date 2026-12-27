package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppItem
import com.example.model.FolderNotificationItem
import com.example.model.MusicPlaybackState
import com.example.model.NotificationPreviewPrivacy
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilMenuDismissController
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilDismissAllEffect
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.veilBottomHomeSwipeToDismiss
import com.example.ui.theme.veilSurface
import kotlin.math.abs
import kotlin.math.hypot

@Composable
fun QuickControlsDropdown(
    stage: Int,
    timeText: String,
    dateText: String,
    batteryPercent: Int,
    isCharging: Boolean = false,
    musicPlayback: MusicPlaybackState,
    musicApp: AppItem?,
    activeAlerts: List<FolderNotificationItem>,
    notificationPreviewPrivacy: String = NotificationPreviewPrivacy.FULL,
    hasNotificationListenerAccess: Boolean = true,
    onOpenNotificationAccessSettings: () -> Unit = {},
    onExtendSecondStage: () -> Unit,
    onCollapseStep: () -> Unit,
    onDismiss: () -> Unit,
    onOpenAlertApp: (AppItem) -> Unit,
    onDismissAlert: (String) -> Unit,
    onClearAllAlerts: () -> Unit,
    onOpenMusicApp: () -> Unit,
    onMediaRewind15: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaFastForward15: () -> Unit,
    onMediaSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = LocalVeilAccent.current
    val veilTheme = LocalVeilTheme.current
    val dismissController = LocalVeilMenuDismissController.current
    val isVisible = stage > 0
    val visibilityState = remember { MutableTransitionState(false) }
    visibilityState.targetState = isVisible
    var heldStage by remember { mutableIntStateOf(1) }
    if (stage > 0) {
        heldStage = stage
    }
    var isDismissing by remember { mutableStateOf(false) }
    LaunchedEffect(isVisible) {
        if (isVisible) {
            isDismissing = false
        }
    }
    LaunchedEffect(visibilityState.currentState, visibilityState.targetState, visibilityState.isIdle) {
        if (!visibilityState.currentState && !visibilityState.targetState && visibilityState.isIdle) {
            isDismissing = false
            heldStage = 1
        }
    }

    val requestDismiss: () -> Unit = {
        if (isVisible && !isDismissing) {
            isDismissing = true
            dismissController.markDismissInFlight()
            onDismiss()
        }
    }

    VeilDismissAllEffect(enabled = isVisible && !isDismissing, onDismiss = requestDismiss)

    BackHandler(enabled = isVisible && !isDismissing) {
        if (stage <= 1) {
            requestDismiss()
        } else {
            onCollapseStep()
        }
    }

    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val swipeThresholdPx = with(density) { 26.dp.toPx() }
    val alertsListState = rememberLazyListState()
    var dropdownRootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var alertsBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    val latestStage by rememberUpdatedState(stage)
    val latestExtend by rememberUpdatedState(onExtendSecondStage)
    val latestCollapse by rememberUpdatedState(onCollapseStep)
    val latestRequestDismiss by rememberUpdatedState(requestDismiss)
    val latestAlertsCoords by rememberUpdatedState(alertsBoundsInRoot)
    val latestRootCoords by rememberUpdatedState(dropdownRootCoords)
    val canAlertsScrollBackward by remember { derivedStateOf { alertsListState.canScrollBackward } }
    val canAlertsScrollForward by remember { derivedStateOf { alertsListState.canScrollForward } }
    val latestCanAlertsBackward by rememberUpdatedState(canAlertsScrollBackward)
    val latestCanAlertsForward by rememberUpdatedState(canAlertsScrollForward)

    AnimatedVisibility(
        visibleState = visibilityState,
        enter = fadeIn(animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)),
        exit = fadeOut(animationSpec = tween(durationMillis = 170, easing = FastOutLinearInEasing)),
        modifier = modifier,
    ) {
        val displayStage = if (stage > 0) stage else heldStage
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (displayStage >= 2) 0.56f else 0.34f))
                .veilBottomHomeSwipeToDismiss(
                    enabled = isVisible && !isDismissing,
                    onSwipeUpDismiss = {
                        if (isVisible && !isDismissing) {
                            isDismissing = true
                            dismissController.dismissAll()
                        }
                    },
                )
                .onGloballyPositioned { dropdownRootCoords = it }
                .clickable(
                    enabled = isVisible && !isDismissing,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = requestDismiss,
                )
                .pointerInput(swipeThresholdPx) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val rootPos = latestRootCoords?.localToRoot(down.position) ?: down.position
                        var totalDx = 0f
                        var totalDy = 0f
                        var lastPos = down.position
                        var decidedVertical = false
                        var handled = false

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break

                            val delta = change.position - lastPos
                            lastPos = change.position
                            totalDx += delta.x
                            totalDy += delta.y

                            if (!decidedVertical) {
                                if (hypot(totalDx, totalDy) <= touchSlop) continue
                                if (abs(totalDx) >= abs(totalDy)) {
                                    // Horizontal swipe (alert dismiss)
                                    break
                                }
                                val isDown = totalDy > 0f
                                val inAlerts = latestAlertsCoords != Rect.Zero &&
                                    latestAlertsCoords.contains(rootPos)
                                if (inAlerts) {
                                    if (isDown && latestCanAlertsBackward) break
                                    if (!isDown && latestCanAlertsForward) break
                                }
                                decidedVertical = true
                            }

                            event.changes.forEach { if (it.pressed) it.consume() }

                            if (!handled) {
                                if (totalDy > swipeThresholdPx && latestStage == 1) {
                                    handled = true
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestExtend()
                                } else if (totalDy < -swipeThresholdPx) {
                                    handled = true
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (latestStage <= 1) {
                                        latestRequestDismiss()
                                    } else {
                                        latestCollapse()
                                    }
                                }
                            }
                        }
                    }
                }
                .testTag("quick_controls_dropdown"),
        ) {
            val shadeShape = RoundedCornerShape(
                bottomStart = veilTheme.shape.largeCornerDp.dp,
                bottomEnd = veilTheme.shape.largeCornerDp.dp,
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .widthIn(max = 580.dp)
                    .animateEnterExit(
                        enter = slideInVertically(
                            initialOffsetY = { -it },
                            animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
                        ),
                        exit = slideOutVertically(
                            targetOffsetY = { -it / 3 },
                            animationSpec = tween(durationMillis = 170, easing = FastOutLinearInEasing),
                        ),
                    )
                    .veilSurface(
                        tier = VeilSurfaceTier.OVERLAY,
                        shape = shadeShape,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .animateContentSize(
                        animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                ) {
                    // Header bar with time, date, battery, and expand/collapse toggle
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.titleMedium.copy(
                                ),
                                color = VeilSilver,
                            )
                            Text(
                                text = "·",
                                color = VeilMutedSilver,
                            )
                            Text(
                                text = dateText,
                                style = MaterialTheme.typography.labelMedium,
                                color = VeilMutedSilver,
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            VeilVerticalBatteryIcon(
                                batteryPercent = batteryPercent,
                                isCharging = isCharging,
                                iconSize = 14.dp,
                                outlineColor = VeilSilver,
                                adaptiveAccentColor = accentColor,
                                dropShadowEnabled = false,
                            )
                            Text(
                                text = "$batteryPercent%",
                                style = MaterialTheme.typography.labelMedium,
                                color = accentColor,
                            )
                            IconButton(
                                onClick = {
                                    if (stage == 1) onExtendSecondStage() else onCollapseStep()
                                },
                            ) {
                                Icon(
                                    imageVector = if (stage >= 2) {
                                        Icons.Rounded.KeyboardArrowUp
                                    } else {
                                        Icons.Rounded.KeyboardArrowDown
                                    },
                                    contentDescription = stringResource(R.string.shade_quick_settings_title),
                                    tint = accentColor,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (stage == 1) {
                        // Compact 1st-swipe dropdown bar (4 quick pills)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CompactShadeTile(
                                icon = Icons.Outlined.Wifi,
                                label = stringResource(R.string.shade_wifi),
                                onClick = { launchConnectivityPanel(context) },
                                modifier = Modifier.weight(1f),
                            )
                            CompactShadeTile(
                                icon = Icons.Outlined.Bluetooth,
                                label = stringResource(R.string.shade_bluetooth),
                                onClick = { launchSettingsAction(context, Settings.ACTION_BLUETOOTH_SETTINGS) },
                                modifier = Modifier.weight(1f),
                            )
                            CompactShadeTile(
                                icon = Icons.AutoMirrored.Outlined.VolumeUp,
                                label = stringResource(R.string.shade_sound),
                                onClick = { launchVolumePanel(context) },
                                modifier = Modifier.weight(1f),
                            )
                            CompactShadeTile(
                                icon = Icons.Outlined.Brightness6,
                                label = stringResource(R.string.shade_display),
                                onClick = { launchSettingsAction(context, Settings.ACTION_DISPLAY_SETTINGS) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        // Extended 2nd-swipe Pixel-inspired Quick Controls panel
                        Text(
                            text = stringResource(R.string.shade_quick_settings_title).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            ExpandedShadeTile(
                                icon = Icons.Outlined.Wifi,
                                label = stringResource(R.string.shade_wifi),
                                onClick = { launchConnectivityPanel(context) },
                                modifier = Modifier.weight(1f),
                            )
                            ExpandedShadeTile(
                                icon = Icons.Outlined.Bluetooth,
                                label = stringResource(R.string.shade_bluetooth),
                                onClick = { launchSettingsAction(context, Settings.ACTION_BLUETOOTH_SETTINGS) },
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            ExpandedShadeTile(
                                icon = Icons.AutoMirrored.Outlined.VolumeUp,
                                label = stringResource(R.string.shade_sound),
                                onClick = { launchVolumePanel(context) },
                                modifier = Modifier.weight(1f),
                            )
                            ExpandedShadeTile(
                                icon = Icons.Outlined.Brightness6,
                                label = stringResource(R.string.shade_display),
                                onClick = { launchSettingsAction(context, Settings.ACTION_DISPLAY_SETTINGS) },
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            ExpandedShadeTile(
                                icon = Icons.Outlined.BatteryStd,
                                label = "${stringResource(R.string.shade_battery)} · $batteryPercent%",
                                onClick = { launchSettingsAction(context, Intent.ACTION_POWER_USAGE_SUMMARY) },
                                modifier = Modifier.weight(1f),
                            )
                            ExpandedShadeTile(
                                icon = Icons.Outlined.Notifications,
                                label = stringResource(R.string.shade_notifications),
                                onClick = { launchNotificationSettings(context) },
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            ExpandedShadeTile(
                                icon = Icons.Outlined.Settings,
                                label = stringResource(R.string.shade_settings),
                                onClick = {
                                    requestDismiss()
                                    launchSettingsAction(context, Settings.ACTION_SETTINGS)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }

                        if (musicPlayback.hasActiveSession) {
                            Spacer(modifier = Modifier.height(12.dp))
                            HomeMusicPlayerCard(
                                playback = musicPlayback,
                                musicApp = musicApp,
                                onOpenMusicApp = {
                                    requestDismiss()
                                    onOpenMusicApp()
                                },
                                onRewind15 = onMediaRewind15,
                                onPlayPause = onMediaPlayPause,
                                onFastForward15 = onMediaFastForward15,
                                onSeekTo = onMediaSeekTo,
                            )
                        }
                    }

                    if (!hasNotificationListenerAccess && activeAlerts.isEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        VeilCard(
                            tier = VeilSurfaceTier.ELEVATED,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            onClick = {
                                requestDismiss()
                                onOpenNotificationAccessSettings()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("shade_enable_notification_access"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.shade_enable_notifications_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VeilMutedSilver,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.notification_access_enable_btn),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                    ),
                                    color = accentColor,
                                )
                            }
                        }
                    }

                    if (activeAlerts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.shade_active_alerts_title).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor,
                            )
                            TextButton(
                                onClick = onClearAllAlerts,
                                modifier = Modifier.testTag("shade_clear_all_alerts"),
                            ) {
                                Text(
                                    text = stringResource(R.string.shade_clear_all_alerts),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentColor,
                                )
                            }
                        }
                        LazyColumn(
                            state = alertsListState,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 190.dp)
                                .onGloballyPositioned { alertsBoundsInRoot = it.boundsInRoot() }
                                .testTag("shade_alerts_list"),
                        ) {
                            items(activeAlerts, key = { it.app.badgeKey() }) { alert ->
                                var dragX by remember(alert.app.badgeKey()) { mutableFloatStateOf(0f) }
                                val dismissThresholdPx = with(density) { 80.dp.toPx() }
                                VeilCard(
                                    tier = VeilSurfaceTier.ELEVATED,
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            translationX = dragX
                                            alpha = (1f - (kotlin.math.abs(dragX) / (dismissThresholdPx * 1.4f)))
                                                .coerceIn(0.25f, 1f)
                                        }
                                        .pointerInput(alert.app.badgeKey(), dismissThresholdPx) {
                                            detectHorizontalDragGestures(
                                                onDragCancel = { dragX = 0f },
                                                onDragEnd = {
                                                    if (kotlin.math.abs(dragX) >= dismissThresholdPx) {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        onDismissAlert(alert.app.badgeKey())
                                                    } else {
                                                        dragX = 0f
                                                    }
                                                },
                                                onHorizontalDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragX += dragAmount
                                                },
                                            )
                                        }
                                        .clickable {
                                            requestDismiss()
                                            onOpenAlertApp(alert.app)
                                        }
                                        .testTag("shade_alert_${alert.app.packageName}"),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(accentColor),
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = alert.app.label,
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                    ),
                                                    color = VeilSilver,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                if (alert.count > 1) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = accentColor.copy(alpha = 0.22f),
                                                    ) {
                                                        Text(
                                                            text = "${alert.count}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = accentColor,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            if (notificationPreviewPrivacy == NotificationPreviewPrivacy.FULL &&
                                                alert.message.isNotBlank()
                                            ) {
                                                Text(
                                                    text = alert.message,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = VeilMutedSilver,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { onDismissAlert(alert.app.badgeKey()) },
                                            modifier = Modifier
                                                .testTag("shade_dismiss_alert_${alert.app.packageName}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = stringResource(R.string.cd_dismiss_alert),
                                                tint = VeilMutedSilver,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (stage == 1) {
                                stringResource(R.string.shade_swipe_more)
                            } else {
                                stringResource(R.string.shade_swipe_close)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = VeilMutedSilver,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .width(38.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(VeilSilver.copy(alpha = 0.42f)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactShadeTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    VeilCard(
        tier = VeilSurfaceTier.ELEVATED,
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
        onClick = onClick,
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = LocalVeilAccent.current,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = VeilSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ExpandedShadeTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    VeilCard(
        tier = VeilSurfaceTier.ELEVATED,
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        onClick = onClick,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = LocalVeilAccent.current,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = VeilSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun launchConnectivityPanel(context: Context) {
    val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        Settings.Panel.ACTION_INTERNET_CONNECTIVITY
    } else {
        Settings.ACTION_WIFI_SETTINGS
    }
    launchSettingsAction(context, action, fallback = Settings.ACTION_WIFI_SETTINGS)
}

private fun launchVolumePanel(context: Context) {
    val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        Settings.Panel.ACTION_VOLUME
    } else {
        Settings.ACTION_SOUND_SETTINGS
    }
    launchSettingsAction(context, action, fallback = Settings.ACTION_SOUND_SETTINGS)
}

private fun launchNotificationSettings(context: Context) {
    val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS
    } else {
        Settings.ACTION_SETTINGS
    }
    launchSettingsAction(context, action, fallback = Settings.ACTION_SETTINGS)
}

private fun launchSettingsAction(
    context: Context,
    action: String,
    fallback: String = Settings.ACTION_SETTINGS,
) {
    val started = runCatching {
        context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)

    if (!started && action != fallback) {
        runCatching {
            context.startActivity(Intent(fallback).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
