package com.example.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.os.UserManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.LauncherWidgetHost
import com.example.model.AppItem
import com.example.model.FolderPopupLayout
import com.example.model.HomeFolderUi
import com.example.model.LauncherUiState
import com.example.model.NotificationPreviewPrivacy
import com.example.model.StackedWidgetPage
import com.example.model.UnifiedVeilColorScale
import com.example.model.WidgetSlotConfig
import com.example.ui.components.FloatingGlassActionMenuPopup
import com.example.ui.components.FloatingMenuAction
import com.example.ui.components.FolderVectorGlyph
import com.example.ui.components.MonochromeAppIcon
import com.example.ui.components.WidgetSlotView
import com.example.ui.components.monochromeTintColorFilter
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalIsLightWallpaper
import com.example.ui.theme.LocalMasterAccentColor
import com.example.ui.theme.LocalSurfaceStyle
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.UnreadFolderOrange
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilErrorSoft
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilSurface
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

private fun Modifier.verticalFadingEdge(
    fadeTop: Boolean,
    fadeBottom: Boolean,
    topFadeHeight: Dp = 16.dp,
    bottomFadeHeight: Dp = 28.dp,
): Modifier {
    if (!fadeTop && !fadeBottom) return this
    return this
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            val heightPx = size.height
            if (heightPx <= 0f) return@drawWithContent
            val topPx = if (fadeTop) minOf(topFadeHeight.toPx(), heightPx * 0.4f) else 0f
            val bottomPx = if (fadeBottom) minOf(bottomFadeHeight.toPx(), heightPx * 0.4f) else 0f
            val topFraction = (topPx / heightPx).coerceIn(0f, 0.45f)
            val bottomStartFraction = (1f - bottomPx / heightPx).coerceIn(0.55f, 1f)

            val stops = buildList {
                if (fadeTop && topFraction > 0f) {
                    add(0f to Color.Transparent)
                    add(topFraction to Color.Black)
                } else {
                    add(0f to Color.Black)
                }
                if (fadeBottom && bottomStartFraction < 1f) {
                    add(bottomStartFraction to Color.Black)
                    add(1f to Color.Transparent)
                } else {
                    add(1f to Color.Black)
                }
            }.toTypedArray()

            drawRect(
                brush = Brush.verticalGradient(*stops),
                blendMode = BlendMode.DstIn,
            )
        }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PinnedOpenFolderOverlay(
    folderUi: HomeFolderUi,
    packBitmap: ImageBitmap?,
    state: LauncherUiState,
    widgetHost: LauncherWidgetHost,
    overlaySlideFraction: Float,
    overlayAlpha: Float,
    scrimAlpha: Float,
    isClosing: Boolean,
    onCollapseToHome: () -> Unit,
    onStartReorder: () -> Unit,
    onStopReorder: () -> Unit,
    onCommitFolderOrder: (List<String>) -> Unit,
    onLaunchApp: (AppItem) -> Unit,
    onRenameApp: (AppItem) -> Unit,
    onChangeAppIcon: (AppItem) -> Unit,
    onDismissUnread: (AppItem) -> Unit,
    onOpenAppInfo: (AppItem) -> Unit,
    onUninstallApp: (AppItem) -> Unit,
    onRemoveAppFromFolder: (AppItem) -> Unit,
    onClearFolderAlerts: () -> Unit,
    onRequestEditFolder: () -> Unit,
    onRequestEditFolderApps: () -> Unit,
    onRequestAddFolderWidget: () -> Unit,
    onRequestReplaceFolderWidget: () -> Unit,
    onMoveToDesktop: () -> Unit = {},
    onMoveToRadialFan: () -> Unit = {},
    onDeleteFolder: () -> Unit,
    onOpenClockSettings: () -> Unit,
    onOpenWeatherWidgetSettings: () -> Unit = {},
    onOpenFolderWidgetSettings: (pageId: String?) -> Unit = { onOpenClockSettings() },
    onEnterWidgetEditMode: (String) -> Unit,
    onExitWidgetEditMode: () -> Unit,
    onUpdateFolderWidgetLayout: (
        widthFraction: Float,
        customHeightDp: Int?,
        offsetXdp: Float,
        offsetYdp: Float,
    ) -> Unit,
    onSetFolderWidgetStackable: (Boolean) -> Unit,
    onRequestAddFolderStackPage: () -> Unit,
    onRemoveFolderStackPage: (StackedWidgetPage) -> Unit,
    onClearFolderWidget: () -> Unit,
    onRequestWeatherPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
) {
    val veilTheme = LocalVeilTheme.current
    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val surfaceStyle = LocalSurfaceStyle.current
    val isLightWallpaper = LocalIsLightWallpaper.current
    val masterAccent = LocalMasterAccentColor.current
    val popupVisuals = remember(veilTheme, adaptiveContrast) {
        resolveVeilSurfaceVisuals(
            theme = veilTheme,
            tier = VeilSurfaceTier.ELEVATED,
            componentKey = VeilComponentKeys.FOLDERS,
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        )
    }
    val cardOpacity = popupVisuals.spec.opacity
    val popupLuma = remember(popupVisuals, adaptiveContrast) {
        val bgLuma = adaptiveContrast.wallpaperLuminance.coerceIn(0f, 1f)
        val baseLuma = bgLuma + (popupVisuals.baseColor.luminance() - bgLuma) * popupVisuals.baseColor.alpha
        if (popupVisuals.scrimColor.alpha > 0.001f) {
            baseLuma + (popupVisuals.scrimColor.luminance() - baseLuma) * popupVisuals.scrimColor.alpha
        } else {
            baseLuma
        }.coerceIn(0f, 1f)
    }
    val popupIsLight = !adaptiveContrast.isOverrideActive &&
        popupVisuals.effectiveContentColor.luminance() < 0.45f
    val density = LocalDensity.current
    val popupTextShadow: Shadow? = null
    val defaultPopupInk = remember(popupLuma, popupIsLight, adaptiveContrast) {
        if (adaptiveContrast.isOverrideActive) {
            Color.White
        } else {
            resolveAdaptiveColor(
                baseColor = if (popupIsLight) Color(0xFF0F172A) else VeilSilver,
                backgroundLuminance = popupLuma,
                adaptive = adaptiveContrast,
                allowLightSurfaceDeepening = popupIsLight,
            )
        }
    }
    val customAppIconTint = remember(state.preferences.appIconColorArgb, masterAccent, adaptiveContrast, popupLuma, popupIsLight) {
        if (adaptiveContrast.isOverrideActive && state.preferences.appIconColorArgb == null) {
            Color.White
        } else {
            (UnifiedVeilColorScale.colorFromArgb(state.preferences.appIconColorArgb) ?: masterAccent)?.let { base ->
                resolveAdaptiveColor(
                    baseColor = base,
                    backgroundLuminance = popupLuma,
                    adaptive = adaptiveContrast,
                    allowLightSurfaceDeepening = popupIsLight,
                )
            }
        }
    }
    val effectiveLabelColor = remember(state.preferences.labelFontColorArgb, masterAccent, adaptiveContrast, popupLuma, popupIsLight) {
        if (adaptiveContrast.isOverrideActive && state.preferences.labelFontColorArgb == null) {
            Color.White
        } else {
            resolveAdaptiveColor(
                baseColor = UnifiedVeilColorScale.colorFromArgb(state.preferences.labelFontColorArgb)
                    ?: masterAccent
                    ?: if (popupIsLight) Color(0xFF0F172A) else VeilSilver,
                backgroundLuminance = popupLuma,
                adaptive = adaptiveContrast,
                allowLightSurfaceDeepening = popupIsLight,
            )
        }
    }
    val mutedLabelColor = remember(popupLuma, popupIsLight, adaptiveContrast, effectiveLabelColor) {
        if (adaptiveContrast.isOverrideActive) {
            Color(0xFFF8FAFC).copy(alpha = 0.88f)
        } else {
            resolveAdaptiveColor(
                baseColor = if (popupIsLight) Color(0xFF475569) else effectiveLabelColor.copy(alpha = 0.78f),
                backgroundLuminance = popupLuma,
                adaptive = adaptiveContrast,
                allowLightSurfaceDeepening = popupIsLight,
            )
        }
    }
    val isRightAligned = false
    val isReordering = state.reorderingFolderId == folderUi.folder.id
    val isTileLayout = state.preferences.folderPopupLayout == FolderPopupLayout.TILE
    val tileColumns = 4
    val showTileLabels = state.preferences.folderPopupShowLabels

    BackHandler(enabled = !isClosing && state.editingWidgetKey == null) {
        if (isReordering) {
            onStopReorder()
        } else {
            onCollapseToHome()
        }
    }

    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val userManager = remember(context) {
        context.getSystemService(Context.USER_SERVICE) as? UserManager
    }
    val myUserHandle = remember { Process.myUserHandle() }
    var workUserHandle by remember(userManager) {
        mutableStateOf(resolveWorkUserHandle(userManager, myUserHandle))
    }
    var isWorkProfileActive by remember(folderUi.folder.id, workUserHandle) {
        mutableStateOf(
            if (userManager != null && workUserHandle != null) {
                !runCatching { userManager.isQuietModeEnabled(workUserHandle) }.getOrDefault(false)
            } else {
                true
            },
        )
    }
    DisposableEffect(context, userManager, folderUi.folder.id) {
        if (userManager == null) {
            onDispose { }
        } else {
            fun syncWorkState() {
                val resolvedHandle = resolveWorkUserHandle(userManager, myUserHandle)
                workUserHandle = resolvedHandle
                if (resolvedHandle != null) {
                    isWorkProfileActive = !runCatching {
                        userManager.isQuietModeEnabled(resolvedHandle)
                    }.getOrDefault(false)
                }
            }
            syncWorkState()
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    when (intent?.action) {
                        Intent.ACTION_MANAGED_PROFILE_AVAILABLE,
                        Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE -> syncWorkState()
                    }
                }
            }
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
                addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
            }
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED,
            )
            onDispose {
                runCatching { context.unregisterReceiver(receiver) }
            }
        }
    }
    val showWorkProfileSwitch = shouldShowWorkProfileToggle(
        folderName = folderUi.folder.name,
        apps = folderUi.apps,
        hasManagedWorkProfile = workUserHandle != null,
    )
    val isWorkProfilePaused = workUserHandle != null && !isWorkProfileActive
    val resolvedFolderBaseColor = UnifiedVeilColorScale.colorFromArgb(state.preferences.globalFolderColorArgb)
        ?: masterAccent
    val hasExplicitFolderColor = resolvedFolderBaseColor != null || adaptiveContrast.isOverrideActive
    val resolvedFolderTint = if (adaptiveContrast.isOverrideActive) {
        Color.White
    } else {
        resolveAdaptiveColor(
            baseColor = resolvedFolderBaseColor ?: accentColor,
            backgroundLuminance = popupLuma,
            adaptive = adaptiveContrast,
            allowLightSurfaceDeepening = popupIsLight,
        )
    }
    val folderWidgetKey = "folder_${folderUi.folder.id}"
    val showFolderUnread = state.preferences.showNotificationDots && folderUi.hasUnread
    val iconScale = state.preferences.menuIconScale
    val baseFolderAppIcon = 28f
    val folderAppIconSize = (baseFolderAppIcon * iconScale).dp
    val minFolderAppRowHeight = maxOf(48f, baseFolderAppIcon * iconScale + 14f).dp
    val tileIconSize = if (tileColumns == 4) 45.dp else 50.dp
    val unreadMessages = state.unreadMessagesByBadgeKey

    var allowItemEntranceStagger by remember(folderUi.folder.id) { mutableStateOf(true) }
    LaunchedEffect(folderUi.folder.id) {
        allowItemEntranceStagger = true
        delay(280L)
        allowItemEntranceStagger = false
    }

    val clampedScrimFactor = (cardOpacity / 0.75f).coerceIn(0f, 1f)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Color.Black.copy(
                    alpha = if (cardOpacity > 0.02f) 0.25f * scrimAlpha * clampedScrimFactor else 0f,
                ),
            )
            .clickable(
                enabled = !isClosing,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCollapseToHome,
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(start = 24.dp, end = 24.dp, top = 10.dp),
    ) {
        val maxCardHeight = (maxHeight - 168.dp).coerceIn(240.dp, 540.dp)

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 86.dp)
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .heightIn(max = maxCardHeight),
        ) {
            val folderPopupShape = RoundedCornerShape(veilTheme.shape.largeCornerDp.dp)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationY = size.height * overlaySlideFraction
                        alpha = overlayAlpha
                    }
                    .veilSurface(
                        tier = VeilSurfaceTier.ELEVATED,
                        componentKey = VeilComponentKeys.FOLDERS,
                        shape = folderPopupShape,
                        wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                        isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .testTag("open_folder_card_${folderUi.folder.id}"),
                shape = folderPopupShape,
                color = Color.Transparent,
                border = null,
                shadowElevation = 0.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    var showHeaderHoldMenu by remember(folderUi.folder.id) { mutableStateOf(false) }
                    var headerHoldMenuFocusable by remember(folderUi.folder.id) { mutableStateOf(false) }
                    val headerMenuActions = buildList {
                        add(
                            FloatingMenuAction(
                                id = "edit_folder",
                                label = stringResource(R.string.folder_action_edit),
                                icon = Icons.Outlined.Edit,
                                testTag = "open_folder_menu_edit_${folderUi.folder.id}",
                                onClick = onRequestEditFolder,
                            ),
                        )
                        add(
                            FloatingMenuAction(
                                id = "add_apps",
                                label = stringResource(R.string.folder_action_add_apps),
                                icon = Icons.Outlined.PlaylistAdd,
                                testTag = "open_folder_menu_add_apps_${folderUi.folder.id}",
                                onClick = onRequestEditFolderApps,
                            ),
                        )
                        if (folderUi.apps.isNotEmpty() && folderUi.hasUnread) {
                            add(
                                FloatingMenuAction(
                                    id = "clear_alerts",
                                    label = stringResource(R.string.folder_action_clear_alerts),
                                    icon = Icons.Outlined.DoneAll,
                                    testTag = "open_folder_menu_clear_alerts_${folderUi.folder.id}",
                                    onClick = onClearFolderAlerts,
                                ),
                            )
                        }
                        add(
                            FloatingMenuAction(
                                id = "add_widget",
                                label = stringResource(R.string.folder_action_add_widget),
                                icon = Icons.Outlined.Widgets,
                                testTag = "open_folder_menu_add_widget_${folderUi.folder.id}",
                                onClick = onRequestAddFolderWidget,
                            ),
                        )
                        if (folderUi.folder.topWidget != null) {
                            add(
                                FloatingMenuAction(
                                    id = "replace_widget",
                                    label = stringResource(R.string.folder_action_replace_widget),
                                    icon = Icons.Outlined.SwapHoriz,
                                    testTag = "open_folder_menu_replace_widget_${folderUi.folder.id}",
                                    onClick = onRequestReplaceFolderWidget,
                                ),
                            )
                            add(
                                FloatingMenuAction(
                                    id = "remove_widget",
                                    label = stringResource(R.string.folder_action_remove_widget),
                                    icon = Icons.Outlined.DeleteOutline,
                                    isDestructive = true,
                                    testTag = "open_folder_menu_remove_widget_${folderUi.folder.id}",
                                    onClick = onClearFolderWidget,
                                ),
                            )
                        }
                        if (folderUi.folder.showInRadialFan) {
                            add(
                                FloatingMenuAction(
                                    id = "move_to_desktop",
                                    label = stringResource(R.string.folder_action_move_to_desktop),
                                    icon = Icons.Outlined.Home,
                                    testTag = "open_folder_menu_move_to_desktop_${folderUi.folder.id}",
                                    onClick = {
                                        onMoveToDesktop()
                                        onCollapseToHome()
                                    },
                                ),
                            )
                        } else {
                            add(
                                FloatingMenuAction(
                                    id = "move_to_fan",
                                    label = stringResource(R.string.folder_action_move_to_fan),
                                    icon = Icons.Outlined.RadioButtonChecked,
                                    testTag = "open_folder_menu_move_to_fan_${folderUi.folder.id}",
                                    onClick = {
                                        onMoveToRadialFan()
                                        onCollapseToHome()
                                    },
                                ),
                            )
                        }
                        add(
                            FloatingMenuAction(
                                id = "delete_folder",
                                label = stringResource(R.string.folder_action_delete_folder),
                                icon = Icons.Outlined.DeleteOutline,
                                isDestructive = true,
                                testTag = "open_folder_menu_delete_${folderUi.folder.id}",
                                onClick = onDeleteFolder,
                            ),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .combinedClickable(
                                        enabled = !isClosing && !isReordering,
                                        onClick = {},
                                        onLongClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            headerHoldMenuFocusable = true
                                            showHeaderHoldMenu = true
                                        },
                                    )
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                                    .testTag("open_folder_header_${folderUi.folder.id}"),
                            ) {
                                val effectiveOpenFolderTint = if (showFolderUnread) UnreadFolderOrange else resolvedFolderTint
                                val openFolderPackFilter = remember(
                                    showFolderUnread,
                                    hasExplicitFolderColor,
                                    resolvedFolderTint,
                                ) {
                                    when {
                                        showFolderUnread -> monochromeTintColorFilter(UnreadFolderOrange)
                                        hasExplicitFolderColor -> monochromeTintColorFilter(resolvedFolderTint)
                                        else -> null
                                    }
                                }
                                if (packBitmap != null) {
                                    Image(
                                        bitmap = packBitmap,
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        colorFilter = openFolderPackFilter,
                                        modifier = Modifier.size(20.dp),
                                    )
                                } else {
                                    FolderVectorGlyph(
                                        iconKey = folderUi.folder.iconKey,
                                        useFilledColor = state.preferences.useFilledColorIcons,
                                        tint = effectiveOpenFolderTint,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = folderUi.folder.name,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = if (showFolderUnread) {
                                            FontWeight.Bold
                                        } else {
                                            MaterialTheme.typography.titleMedium.fontWeight
                                        },
                                        shadow = popupTextShadow,
                                    ),
                                    color = effectiveLabelColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (showFolderUnread) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    UnreadIndicatorDot(size = 6.dp)
                                }
                            }
                            if (showWorkProfileSwitch) {
                                val workActiveBlue = Color(0xFF1A73E8)
                                val defaultLauncherToastMsg = stringResource(R.string.work_profile_default_launcher_required)
                                val workStatusText = if (isWorkProfileActive) {
                                    stringResource(R.string.work_profile_status_active)
                                } else {
                                    stringResource(R.string.work_profile_status_paused)
                                }
                                val workSwitchCd = if (isWorkProfileActive) {
                                    stringResource(R.string.cd_work_profile_toggle_pause)
                                } else {
                                    stringResource(R.string.cd_work_profile_toggle_resume)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.WorkOutline,
                                        contentDescription = null,
                                        tint = if (isWorkProfileActive) workActiveBlue else mutedLabelColor,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = workStatusText,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Medium,
                                            shadow = popupTextShadow,
                                        ),
                                        color = if (isWorkProfileActive) workActiveBlue else mutedLabelColor,
                                        maxLines = 1,
                                    )
                                    Switch(
                                        checked = isWorkProfileActive,
                                        onCheckedChange = { newChecked ->
                                            val targetHandle = workUserHandle
                                            if (!isClosing && userManager != null && targetHandle != null) {
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                                    try {
                                                        val enableQuietMode = !newChecked
                                                        val accepted = userManager.requestQuietModeEnabled(
                                                            enableQuietMode,
                                                            targetHandle,
                                                        )
                                                        isWorkProfileActive = if (accepted) {
                                                            newChecked
                                                        } else {
                                                            !runCatching {
                                                                userManager.isQuietModeEnabled(targetHandle)
                                                            }.getOrDefault(false)
                                                        }
                                                    } catch (_: SecurityException) {
                                                        Toast.makeText(
                                                            context,
                                                            defaultLauncherToastMsg,
                                                            Toast.LENGTH_SHORT,
                                                        ).show()
                                                        isWorkProfileActive = !runCatching {
                                                            userManager.isQuietModeEnabled(targetHandle)
                                                        }.getOrDefault(false)
                                                    }
                                                } else {
                                                    isWorkProfileActive = !runCatching {
                                                        userManager.isQuietModeEnabled(targetHandle)
                                                    }.getOrDefault(false)
                                                }
                                            }
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = workActiveBlue,
                                            checkedBorderColor = workActiveBlue,
                                            uncheckedThumbColor = mutedLabelColor,
                                            uncheckedTrackColor = Color.Transparent,
                                            uncheckedBorderColor = mutedLabelColor.copy(alpha = 0.72f),
                                        ),
                                        modifier = Modifier
                                            .graphicsLayer {
                                                scaleX = 0.76f
                                                scaleY = 0.76f
                                            }
                                            .semantics { contentDescription = workSwitchCd }
                                            .testTag("open_folder_work_profile_switch"),
                                    )
                                }
                            }
                            if (folderUi.apps.size > 1) {
                                Spacer(modifier = Modifier.width(6.dp))
                                IconButton(
                                    onClick = {
                                        if (!isClosing) {
                                            if (isReordering) onStopReorder() else onStartReorder()
                                        }
                                    },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isReordering) {
                                                accentColor.copy(alpha = 0.20f)
                                            } else {
                                                Color.Transparent
                                            },
                                        )
                                        .testTag("open_folder_reorder_toggle"),
                                ) {
                                    Icon(
                                        imageVector = if (isReordering) Icons.Rounded.Check else Icons.Rounded.DragHandle,
                                        contentDescription = stringResource(R.string.cd_folder_reorder_toggle),
                                        tint = if (isReordering) accentColor else mutedLabelColor,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        FloatingGlassActionMenuPopup(
                            expanded = showHeaderHoldMenu,
                            focusable = headerHoldMenuFocusable,
                            actions = headerMenuActions,
                            onDismiss = {
                                showHeaderHoldMenu = false
                                headerHoldMenuFocusable = false
                            },
                            alignment = Alignment.TopStart,
                            offset = IntOffset(
                                x = with(density) { 4.dp.roundToPx() },
                                y = with(density) { 44.dp.roundToPx() },
                            ),
                            menuTestTag = "open_folder_header_action_menu_${folderUi.folder.id}",
                        )
                    }

                    val topWidget = folderUi.folder.topWidget
                    if (topWidget != null) {
                        WidgetSlotView(
                            slot = topWidget,
                            widgetHost = widgetHost,
                            timeText = state.timeText,
                            dateText = state.dateText,
                            weekdayShortText = state.weekdayShortText,
                            weekdayFullText = state.weekdayFullText,
                            shortDateText = state.shortDateText,
                            ordinalDateText = state.ordinalDateText,
                            nextAlarmText = state.nextAlarmText,
                            clockStyleId = state.preferences.clockStyleId,
                            clockPrimaryFontFamily = state.preferences.clockPrimaryFontFamily,
                            clockSecondaryFontFamily = state.preferences.clockSecondaryFontFamily,
                            clockTextAlignment = state.preferences.clockTextAlignment,
                            clockDarkTranslucent = state.preferences.clockDarkTranslucent,
                            widgetAppearanceMode = state.preferences.widgetAppearanceMode,
                            clockGlassOpacity = state.preferences.clockGlassOpacity,
                            weatherFourDayBackgroundMode = state.preferences.weatherFourDayBackgroundMode,
                            clockWidgetColorArgb = state.preferences.clockWidgetColorArgb,
                            labelFontColorArgb = state.preferences.labelFontColorArgb,
                            showClockAlarm = state.preferences.showClockAlarm,
                            showClockBattery = state.preferences.showClockBattery,
                            batteryPercent = state.batteryPercent,
                            isCharging = state.isCharging,
                            weatherState = state.weatherState,
                            useFahrenheit = state.preferences.useFahrenheit,
                            fontScale = state.preferences.headerFontScale,
                            clockPrimaryFontScale = state.preferences.clockPrimaryFontScale,
                            clockSecondaryFontScale = state.preferences.clockSecondaryFontScale,
                            compact = true,
                            widgetKey = folderWidgetKey,
                            isEditing = state.editingWidgetKey == folderWidgetKey,
                            maxStackSize = WidgetSlotConfig.MAX_FOLDER_STACK_SIZE,
                            onEnterEditMode = { onEnterWidgetEditMode(folderWidgetKey) },
                            onExitEditMode = onExitWidgetEditMode,
                            onCommitLayout = onUpdateFolderWidgetLayout,
                            onToggleStackable = onSetFolderWidgetStackable,
                            onRequestAddStackPage = onRequestAddFolderStackPage,
                            onRemoveStackPage = onRemoveFolderStackPage,
                            onDeleteWidget = onClearFolderWidget,
                            onOpenClockSettings = onOpenClockSettings,
                            onOpenWeatherWidgetSettings = onOpenWeatherWidgetSettings,
                            onOpenPageSettings = onOpenFolderWidgetSettings,
                            onRequestWeatherPermission = onRequestWeatherPermission,
                            onOpenWeatherApp = onOpenWeatherApp,
                            modifier = Modifier
                                .padding(bottom = 10.dp)
                                .testTag("folder_top_widget_view_${folderUi.folder.id}"),
                        )
                    }

                    if (folderUi.apps.isEmpty()) {
                        Text(
                            text = stringResource(R.string.empty_folder_hint),
                            style = MaterialTheme.typography.bodyMedium.copy(shadow = popupTextShadow),
                            color = mutedLabelColor,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    } else {
                        val draggableApps = remember(folderUi.folder.id) {
                            folderUi.apps.toMutableStateList()
                        }
                        val folderDragScope = rememberCoroutineScope()
                        var draggedKey by remember(folderUi.folder.id) { mutableStateOf<String?>(null) }
                        var settlingKey by remember(folderUi.folder.id) { mutableStateOf<String?>(null) }
                        val dragOffsetX = remember(folderUi.folder.id) { mutableFloatStateOf(0f) }
                        val dragOffsetY = remember(folderUi.folder.id) { mutableFloatStateOf(0f) }
                        val settleOffsetX = remember(folderUi.folder.id) { Animatable(0f) }
                        val settleOffsetY = remember(folderUi.folder.id) { Animatable(0f) }
                        var rowHeightPx by remember { mutableFloatStateOf(140f) }
                        var cellWidthPx by remember { mutableFloatStateOf(180f) }
                        var cellHeightPx by remember { mutableFloatStateOf(180f) }
                        var removeDropBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
                        var isHoveringRemoveZone by remember(folderUi.folder.id) { mutableStateOf(false) }

                        LaunchedEffect(folderUi.apps) {
                            if (draggedKey == null) {
                                draggableApps.clear()
                                draggableApps.addAll(folderUi.apps)
                            }
                        }

                        val hasUnreadAppInFolder = !isReordering &&
                            state.preferences.showNotificationDots &&
                            draggableApps.any { it.badgeKey() in folderUi.unreadBadgeKeys }
                        val notifPhase by if (hasUnreadAppInFolder) {
                            rememberInfiniteTransition(label = "folder_unread_sync").animateFloat(
                                initialValue = 0f,
                                targetValue = 1f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(durationMillis = 1050, easing = LinearEasing),
                                    repeatMode = RepeatMode.Restart,
                                ),
                                label = "folder_unread_phase",
                            )
                        } else {
                            remember { mutableFloatStateOf(0f) }
                        }
                        val beatActive = hasUnreadAppInFolder && notifPhase <= 0.46f
                        val beatProgress = if (beatActive) notifPhase / 0.46f else 0f
                        val unreadBounceYPx = if (beatActive) {
                            with(density) { (-7f * sin(beatProgress * PI).toFloat()).dp.toPx() }
                        } else {
                            0f
                        }
                        val unreadVibrationXPx = if (beatActive) {
                            with(density) { (2.4f * sin(beatProgress * 6f * PI).toFloat()).dp.toPx() }
                        } else {
                            0f
                        }
                        val unreadVibrationRotDeg = if (beatActive) {
                            4.5f * sin(beatProgress * 6f * PI).toFloat()
                        } else {
                            0f
                        }
                        val syncedDotScale = if (beatActive) {
                            1f + 0.50f * sin(beatProgress * PI).toFloat()
                        } else {
                            1f
                        }

                        if (isReordering) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accentColor.copy(alpha = 0.12f))
                                    .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                    .testTag("folder_reorder_banner"),
                            ) {
                                Text(
                                    text = stringResource(R.string.folder_reorder_banner),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accentColor,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = onStopReorder,
                                    modifier = Modifier.testTag("folder_reorder_done_button"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.folder_reorder_done),
                                        color = accentColor,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }

                        if (isTileLayout) {
                            val gridState = rememberLazyGridState()
                            LaunchedEffect(folderUi.folder.id) {
                                gridState.scrollToItem(0)
                            }
                            val canGridScrollBackward by remember {
                                derivedStateOf { gridState.canScrollBackward }
                            }
                            val canGridScrollForward by remember {
                                derivedStateOf { gridState.canScrollForward }
                            }
                            val tileHorizontalSpacingDp = if (tileColumns == 4) 8.dp else 12.dp
                            val tileVerticalSpacingDp = if (showTileLabels) 12.dp else 8.dp
                            val tileHorizontalSpacingPx = with(density) { tileHorizontalSpacingDp.toPx() }
                            val tileVerticalSpacingPx = with(density) { tileVerticalSpacingDp.toPx() }
                            val dragShadowElevationPx = with(density) { 14.dp.toPx() }

                            LazyVerticalGrid(
                                columns = GridCells.Fixed(tileColumns),
                                state = gridState,
                                horizontalArrangement = Arrangement.spacedBy(tileHorizontalSpacingDp),
                                verticalArrangement = Arrangement.spacedBy(tileVerticalSpacingDp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .verticalFadingEdge(
                                        fadeTop = canGridScrollBackward,
                                        fadeBottom = canGridScrollForward,
                                        topFadeHeight = 14.dp,
                                        bottomFadeHeight = 24.dp,
                                    )
                                    .testTag("open_folder_app_grid"),
                            ) {
                                gridItemsIndexed(
                                    items = draggableApps,
                                    key = { _, app -> "open_${folderUi.folder.id}_${app.componentKey}" },
                                ) { index, app ->
                                    val isDragged = draggedKey == app.componentKey
                                    val isSettling = settlingKey == app.componentKey
                                    val dragScale by animateFloatAsState(
                                        targetValue = if (isDragged) 1.08f else 1f,
                                        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                                        label = "tile_drag_scale",
                                    )
                                    val appHasUnread = state.preferences.showNotificationDots &&
                                        app.badgeKey() in folderUi.unreadBadgeKeys
                                    var appMenuExpanded by remember(app.componentKey) { mutableStateOf(false) }
                                    val tileInteractionSource = remember { MutableInteractionSource() }
                                    val isPressed by tileInteractionSource.collectIsPressedAsState()
                                    val pressScale by animateFloatAsState(
                                        targetValue = if (isPressed && !isDragged && !isReordering) {
                                            veilTheme.motion.pressScale
                                        } else {
                                            1f
                                        },
                                        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                                        label = "tile_press_scale",
                                    )
                                    var tileCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

                                    StaggeredFolderItemContainer(
                                        folderId = folderUi.folder.id,
                                        index = index,
                                        animateOnOpen = allowItemEntranceStagger,
                                        modifier = Modifier
                                            .animateItem(
                                                fadeInSpec = null,
                                                fadeOutSpec = null,
                                                placementSpec = if (isDragged) null else veilTheme.motion.fluid.toAnimationSpec(),
                                            )
                                            .zIndex(if (isDragged) 10f else if (isSettling) 5f else 0f)
                                            .graphicsLayer {
                                                translationX = when {
                                                    isDragged -> dragOffsetX.floatValue
                                                    isSettling -> settleOffsetX.value
                                                    else -> 0f
                                                }
                                                translationY = when {
                                                    isDragged -> dragOffsetY.floatValue
                                                    isSettling -> settleOffsetY.value
                                                    else -> 0f
                                                }
                                                scaleX = dragScale * pressScale
                                                scaleY = dragScale * pressScale
                                                shadowElevation = if (isDragged) dragShadowElevationPx else 0f
                                            }
                                            .onGloballyPositioned { coords ->
                                                tileCoords = coords
                                            }
                                            .onSizeChanged { size ->
                                                if (size.width > 0) cellWidthPx = size.width.toFloat()
                                                if (size.height > 0) cellHeightPx = size.height.toFloat()
                                            },
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .then(
                                                        if (isDragged) {
                                                            Modifier
                                                                .veilSurface(
                                                                    tier = VeilSurfaceTier.ELEVATED,
                                                                    shape = RoundedCornerShape(14.dp),
                                                                    wallpaperLuminance = state.adaptiveContrastStatus.wallpaperLuminance,
                                                                    isAdaptiveNightActive = adaptiveContrast.isDimOrBedtime,
                                                                )
                                                                .border(1.25.dp, accentColor, RoundedCornerShape(14.dp))
                                                        } else if (isReordering) {
                                                            Modifier.background(Color.White.copy(alpha = 0.04f))
                                                        } else {
                                                            Modifier.background(
                                                                VeilHairline.copy(alpha = if (isPressed) 0.22f else 0f),
                                                            )
                                                        },
                                                    )
                                                    .semantics(mergeDescendants = true) {
                                                        onClick(label = app.label) {
                                                            if (!isClosing && !isReordering) onLaunchApp(app)
                                                            true
                                                        }
                                                        onLongClick(label = app.label) {
                                                            if (!isClosing && !isReordering) {
                                                                appMenuExpanded = true
                                                            }
                                                            true
                                                        }
                                                    }
                                                    .folderItemGestures(
                                                        itemKey = "tile_${folderUi.folder.id}_${app.componentKey}_$tileColumns",
                                                        isReordering = isReordering,
                                                        enabled = !isClosing,
                                                        haptics = haptics,
                                                        interactionSource = tileInteractionSource,
                                                        rootCoordsProvider = { tileCoords },
                                                        onTap = { onLaunchApp(app) },
                                                        onLongPressMenu = { appMenuExpanded = true },
                                                        onStartDrag = {
                                                            if (draggableApps.any { it.componentKey == app.componentKey }) {
                                                                settlingKey = null
                                                                draggedKey = app.componentKey
                                                                dragOffsetX.floatValue = 0f
                                                                dragOffsetY.floatValue = 0f
                                                                isHoveringRemoveZone = false
                                                            }
                                                        },
                                                        onDragDelta = { dx, dy, pointerRootPos ->
                                                            val activeKey = draggedKey ?: return@folderItemGestures
                                                            dragOffsetX.floatValue += dx
                                                            dragOffsetY.floatValue += dy
                                                            isHoveringRemoveZone = !isReordering &&
                                                                removeDropBoundsInRoot != Rect.Zero &&
                                                                removeDropBoundsInRoot.contains(pointerRootPos)

                                                            val stepX = (cellWidthPx + tileHorizontalSpacingPx).coerceAtLeast(48f)
                                                            val stepY = (cellHeightPx + tileVerticalSpacingPx).coerceAtLeast(48f)
                                                            var safety = 0
                                                            while (safety++ < 8) {
                                                                val from = draggableApps.indexOfFirst { it.componentKey == activeKey }
                                                                if (from !in draggableApps.indices) break
                                                                val col = from % tileColumns
                                                                val row = from / tileColumns
                                                                val lastRow = draggableApps.lastIndex / tileColumns
                                                                var swapped = false

                                                                if (dragOffsetX.floatValue > stepX * 0.50f &&
                                                                    col < tileColumns - 1 &&
                                                                    from + 1 < draggableApps.size
                                                                ) {
                                                                    val moved = draggableApps.removeAt(from)
                                                                    draggableApps.add(from + 1, moved)
                                                                    dragOffsetX.floatValue -= stepX
                                                                    swapped = true
                                                                } else if (dragOffsetX.floatValue < -stepX * 0.50f && col > 0) {
                                                                    val moved = draggableApps.removeAt(from)
                                                                    draggableApps.add(from - 1, moved)
                                                                    dragOffsetX.floatValue += stepX
                                                                    swapped = true
                                                                } else if (dragOffsetY.floatValue > stepY * 0.50f && row < lastRow) {
                                                                    val target = min(from + tileColumns, draggableApps.lastIndex)
                                                                    val targetCol = target % tileColumns
                                                                    val moved = draggableApps.removeAt(from)
                                                                    draggableApps.add(target, moved)
                                                                    dragOffsetY.floatValue -= stepY
                                                                    dragOffsetX.floatValue += (col - targetCol) * stepX
                                                                    swapped = true
                                                                } else if (dragOffsetY.floatValue < -stepY * 0.50f && from - tileColumns >= 0) {
                                                                    val target = from - tileColumns
                                                                    val moved = draggableApps.removeAt(from)
                                                                    draggableApps.add(target, moved)
                                                                    dragOffsetY.floatValue += stepY
                                                                    swapped = true
                                                                }

                                                                if (swapped) {
                                                                    if (veilTheme.motion.hapticsEnabled) {
                                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    }
                                                                } else {
                                                                    break
                                                                }
                                                            }
                                                        },
                                                        onFinishDrag = {
                                                            val activeKey = draggedKey
                                                            val finishedIdx = if (activeKey != null) {
                                                                draggableApps.indexOfFirst { it.componentKey == activeKey }
                                                            } else {
                                                                -1
                                                            }
                                                            val residualX = dragOffsetX.floatValue
                                                            val residualY = dragOffsetY.floatValue
                                                            draggedKey = null
                                                            dragOffsetX.floatValue = 0f
                                                            dragOffsetY.floatValue = 0f
                                                            val dropOnRemove = !isReordering && isHoveringRemoveZone
                                                            isHoveringRemoveZone = false

                                                            if (finishedIdx in draggableApps.indices) {
                                                                val draggedApp = draggableApps[finishedIdx]
                                                                if (dropOnRemove) {
                                                                    if (veilTheme.motion.hapticsEnabled) {
                                                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                    }
                                                                    onRemoveAppFromFolder(draggedApp)
                                                                } else {
                                                                    onCommitFolderOrder(draggableApps.map { it.componentKey })
                                                                    if (abs(residualX) > 1f || abs(residualY) > 1f) {
                                                                        settlingKey = draggedApp.componentKey
                                                                        folderDragScope.launch {
                                                                            settleOffsetX.snapTo(residualX)
                                                                            settleOffsetY.snapTo(residualY)
                                                                            coroutineScope {
                                                                                launch {
                                                                                    settleOffsetX.animateTo(
                                                                                        targetValue = 0f,
                                                                                        animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
                                                                                    )
                                                                                }
                                                                                launch {
                                                                                    settleOffsetY.animateTo(
                                                                                        targetValue = 0f,
                                                                                        animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
                                                                                    )
                                                                                }
                                                                            }
                                                                            if (settlingKey == draggedApp.componentKey) {
                                                                                settlingKey = null
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        },
                                                    )
                                                    .padding(
                                                        horizontal = 4.dp,
                                                        vertical = if (showTileLabels) 6.dp else 4.dp,
                                                    )
                                                    .testTag("folder_app_${app.packageName}"),
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.graphicsLayer {
                                                        if (appHasUnread && !isReordering) {
                                                            translationX = unreadVibrationXPx
                                                            translationY = unreadBounceYPx
                                                            rotationZ = unreadVibrationRotDeg
                                                        }
                                                    },
                                                ) {
                                                    MonochromeAppIcon(
                                                        app = app,
                                                        size = tileIconSize,
                                                        tint = customAppIconTint ?: defaultPopupInk,
                                                        showGlassBackdrop = false,
                                                        packBitmap = state.appPackIcons[app.componentKey],
                                                        monochrome = state.preferences.useMonochromeIcons,
                                                        tintBitmap = state.preferences.appIconColorArgb != null,
                                                        isPaused = app.isWorkProfile && isWorkProfilePaused,
                                                    )
                                                    if (appHasUnread && !isReordering) {
                                                        val appUnreadCount = folderUi.unreadCountsByBadgeKey[app.badgeKey()] ?: 1
                                                        UnreadIndicatorDot(
                                                            size = 9.dp,
                                                            count = appUnreadCount,
                                                            withDarkBorder = true,
                                                            scale = syncedDotScale,
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .offset(x = 2.dp, y = (-2).dp)
                                                                .testTag("folder_app_unread_dot_${app.packageName}"),
                                                        )
                                                    }
                                                }
                                                if (showTileLabels) {
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Text(
                                                        text = app.label,
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            fontSize = 12.sp,
                                                            fontWeight = if (appHasUnread) FontWeight.Bold else FontWeight.Medium,
                                                            shadow = popupTextShadow,
                                                        ),
                                                        color = effectiveLabelColor,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        textAlign = TextAlign.Center,
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                }
                                            }

                                            if (!isReordering) {
                                                AppUnreadActionMenu(
                                                    expanded = appMenuExpanded,
                                                    hasUnread = appHasUnread,
                                                    onDismiss = { appMenuExpanded = false },
                                                    onRenameApp = { onRenameApp(app) },
                                                    onChangeAppIcon = { onChangeAppIcon(app) },
                                                    onDismissUnread = { onDismissUnread(app) },
                                                    onOpenAppInfo = { onOpenAppInfo(app) },
                                                    onUninstallApp = { onUninstallApp(app) },
                                                    onRemoveFromFolder = { onRemoveAppFromFolder(app) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            val folderListState = rememberLazyListState()
                            LaunchedEffect(folderUi.folder.id) {
                                folderListState.scrollToItem(0)
                            }
                            val canFolderScrollBackward by remember {
                                derivedStateOf { folderListState.canScrollBackward }
                            }
                            val canFolderScrollForward by remember {
                                derivedStateOf { folderListState.canScrollForward }
                            }
                            val rowSpacingPx = with(density) { 2.dp.toPx() }
                            val dragShadowElevationPx = with(density) { 12.dp.toPx() }

                            LazyColumn(
                                state = folderListState,
                                horizontalAlignment = if (isRightAligned) Alignment.End else Alignment.Start,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .verticalFadingEdge(
                                        fadeTop = canFolderScrollBackward,
                                        fadeBottom = canFolderScrollForward,
                                        topFadeHeight = 16.dp,
                                        bottomFadeHeight = 28.dp,
                                    )
                                    .testTag("open_folder_app_list"),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                itemsIndexed(
                                    items = draggableApps,
                                    key = { _, app -> "open_${folderUi.folder.id}_${app.componentKey}" },
                                ) { index, app ->
                                    val isDragged = draggedKey == app.componentKey
                                    val isSettling = settlingKey == app.componentKey
                                    val dragScale by animateFloatAsState(
                                        targetValue = if (isDragged) 1.06f else 1f,
                                        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                                        label = "list_drag_scale",
                                    )
                                    val appHasUnread = state.preferences.showNotificationDots &&
                                        app.badgeKey() in folderUi.unreadBadgeKeys
                                    val showFullPreview = state.preferences.notificationPreviewPrivacy == NotificationPreviewPrivacy.FULL
                                    val previewText = unreadMessages[app.badgeKey()]?.takeIf { appHasUnread && showFullPreview }
                                    var appMenuExpanded by remember(app.componentKey) { mutableStateOf(false) }
                                    val rowInteractionSource = remember { MutableInteractionSource() }
                                    val isPressed by rowInteractionSource.collectIsPressedAsState()
                                    var rowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

                                    StaggeredFolderItemContainer(
                                        folderId = folderUi.folder.id,
                                        index = index,
                                        animateOnOpen = allowItemEntranceStagger,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .animateItem(
                                                fadeInSpec = null,
                                                fadeOutSpec = null,
                                                placementSpec = if (isDragged) null else veilTheme.motion.fluid.toAnimationSpec(),
                                            )
                                            .zIndex(if (isDragged) 10f else if (isSettling) 5f else 0f)
                                            .graphicsLayer {
                                                translationY = when {
                                                    isDragged -> dragOffsetY.floatValue
                                                    isSettling -> settleOffsetY.value
                                                    else -> 0f
                                                }
                                                scaleX = dragScale
                                                scaleY = dragScale
                                                shadowElevation = if (isDragged) dragShadowElevationPx else 0f
                                            }
                                            .onGloballyPositioned { coords ->
                                                rowCoords = coords
                                            }
                                            .onSizeChanged { size ->
                                                if (size.height > 0) {
                                                    rowHeightPx = size.height.toFloat()
                                                }
                                            },
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = if (isRightAligned) Arrangement.End else Arrangement.Start,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = minFolderAppRowHeight)
                                                .clip(RoundedCornerShape(12.dp))
                                                .then(
                                                    if (isDragged) {
                                                        Modifier
                                                            .veilSurface(
                                                                tier = VeilSurfaceTier.ELEVATED,
                                                                shape = RoundedCornerShape(12.dp),
                                                                wallpaperLuminance = state.adaptiveContrastStatus.wallpaperLuminance,
                                                                isAdaptiveNightActive = adaptiveContrast.isDimOrBedtime,
                                                            )
                                                            .border(1.25.dp, accentColor, RoundedCornerShape(12.dp))
                                                    } else if (isReordering) {
                                                        Modifier.background(Color.White.copy(alpha = 0.03f))
                                                    } else {
                                                        Modifier.background(
                                                            VeilHairline.copy(alpha = if (isPressed) 0.22f else 0f),
                                                        )
                                                    },
                                                )
                                                .semantics(mergeDescendants = true) {
                                                    onClick(label = app.label) {
                                                        if (!isClosing && !isReordering) onLaunchApp(app)
                                                        true
                                                    }
                                                    onLongClick(label = app.label) {
                                                        if (!isClosing && !isReordering) {
                                                            appMenuExpanded = true
                                                        }
                                                        true
                                                    }
                                                }
                                                .folderItemGestures(
                                                    itemKey = "list_${folderUi.folder.id}_${app.componentKey}",
                                                    isReordering = isReordering,
                                                    enabled = !isClosing,
                                                    haptics = haptics,
                                                    interactionSource = rowInteractionSource,
                                                    rootCoordsProvider = { rowCoords },
                                                    onTap = { onLaunchApp(app) },
                                                    onLongPressMenu = { appMenuExpanded = true },
                                                    onStartDrag = {
                                                        if (draggableApps.any { it.componentKey == app.componentKey }) {
                                                            settlingKey = null
                                                            draggedKey = app.componentKey
                                                            dragOffsetY.floatValue = 0f
                                                            isHoveringRemoveZone = false
                                                        }
                                                    },
                                                    onDragDelta = { _, dy, pointerRootPos ->
                                                        val activeKey = draggedKey ?: return@folderItemGestures
                                                        dragOffsetY.floatValue += dy
                                                        isHoveringRemoveZone = !isReordering &&
                                                            removeDropBoundsInRoot != Rect.Zero &&
                                                            removeDropBoundsInRoot.contains(pointerRootPos)

                                                        val stepPx = (rowHeightPx + rowSpacingPx).coerceAtLeast(48f)
                                                        var safety = 0
                                                        while (safety++ < 8) {
                                                            val from = draggableApps.indexOfFirst { it.componentKey == activeKey }
                                                            if (from !in draggableApps.indices) break
                                                            if (dragOffsetY.floatValue > stepPx * 0.50f &&
                                                                from < draggableApps.lastIndex
                                                            ) {
                                                                val moved = draggableApps.removeAt(from)
                                                                draggableApps.add(from + 1, moved)
                                                                dragOffsetY.floatValue -= stepPx
                                                                if (veilTheme.motion.hapticsEnabled) {
                                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                }
                                                            } else if (dragOffsetY.floatValue < -stepPx * 0.50f && from > 0) {
                                                                val moved = draggableApps.removeAt(from)
                                                                draggableApps.add(from - 1, moved)
                                                                dragOffsetY.floatValue += stepPx
                                                                if (veilTheme.motion.hapticsEnabled) {
                                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                }
                                                            } else {
                                                                break
                                                            }
                                                        }
                                                    },
                                                    onFinishDrag = {
                                                        val activeKey = draggedKey
                                                        val finishedIdx = if (activeKey != null) {
                                                            draggableApps.indexOfFirst { it.componentKey == activeKey }
                                                        } else {
                                                            -1
                                                        }
                                                        val residualY = dragOffsetY.floatValue
                                                        draggedKey = null
                                                        dragOffsetY.floatValue = 0f
                                                        val dropOnRemove = !isReordering && isHoveringRemoveZone
                                                        isHoveringRemoveZone = false

                                                        if (finishedIdx in draggableApps.indices) {
                                                            val draggedApp = draggableApps[finishedIdx]
                                                            if (dropOnRemove) {
                                                                if (veilTheme.motion.hapticsEnabled) {
                                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                }
                                                                onRemoveAppFromFolder(draggedApp)
                                                            } else {
                                                                onCommitFolderOrder(draggableApps.map { it.componentKey })
                                                                if (abs(residualY) > 1f) {
                                                                    settlingKey = draggedApp.componentKey
                                                                    folderDragScope.launch {
                                                                        settleOffsetY.snapTo(residualY)
                                                                        settleOffsetY.animateTo(
                                                                            targetValue = 0f,
                                                                            animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
                                                                        )
                                                                        if (settlingKey == draggedApp.componentKey) {
                                                                            settlingKey = null
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    },
                                                )
                                                .padding(horizontal = 6.dp, vertical = 6.dp)
                                                .testTag("folder_app_${app.packageName}"),
                                        ) {
                                            if (!isRightAligned) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.graphicsLayer {
                                                        if (appHasUnread && !isReordering) {
                                                            translationX = unreadVibrationXPx
                                                            translationY = unreadBounceYPx
                                                            rotationZ = unreadVibrationRotDeg
                                                        }
                                                    },
                                                ) {
                                                    MonochromeAppIcon(
                                                        app = app,
                                                        size = folderAppIconSize,
                                                        tint = customAppIconTint ?: defaultPopupInk,
                                                        showGlassBackdrop = false,
                                                        packBitmap = state.appPackIcons[app.componentKey],
                                                        monochrome = state.preferences.useMonochromeIcons,
                                                        tintBitmap = state.preferences.appIconColorArgb != null,
                                                        isPaused = app.isWorkProfile && isWorkProfilePaused,
                                                    )
                                                    if (appHasUnread && !isReordering) {
                                                        val appUnreadCount = folderUi.unreadCountsByBadgeKey[app.badgeKey()] ?: 1
                                                        UnreadIndicatorDot(
                                                            size = 8.dp,
                                                            count = appUnreadCount,
                                                            withDarkBorder = true,
                                                            scale = syncedDotScale,
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .offset(x = 2.dp, y = (-2).dp)
                                                                .testTag("folder_app_unread_dot_${app.packageName}"),
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(
                                                            text = app.label,
                                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                                fontWeight = if (appHasUnread) FontWeight.Bold else FontWeight.Normal,
                                                                shadow = popupTextShadow,
                                                            ),
                                                            color = effectiveLabelColor,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f, fill = false),
                                                        )
                                                        if (appHasUnread && !isReordering) {
                                                            Spacer(modifier = Modifier.width(8.dp))
                                                            UnreadIndicatorDot(
                                                                size = 6.dp,
                                                                scale = syncedDotScale,
                                                                modifier = Modifier.testTag("folder_app_label_unread_dot_${app.packageName}"),
                                                            )
                                                        }
                                                    }
                                                    if (!previewText.isNullOrBlank() && !isReordering) {
                                                        Text(
                                                            text = previewText,
                                                            style = MaterialTheme.typography.bodyMedium.copy(shadow = popupTextShadow),
                                                            color = mutedLabelColor,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                                if (isReordering) {
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Icon(
                                                        imageVector = Icons.Rounded.DragHandle,
                                                        contentDescription = stringResource(R.string.folder_action_reorder_apps),
                                                        tint = if (isDragged) accentColor else VeilMutedSilver,
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                }
                                            } else {
                                                if (isReordering) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DragHandle,
                                                        contentDescription = stringResource(R.string.folder_action_reorder_apps),
                                                        tint = if (isDragged) accentColor else VeilMutedSilver,
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                }
                                                Column(
                                                    horizontalAlignment = Alignment.End,
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.End,
                                                    ) {
                                                        if (appHasUnread && !isReordering) {
                                                            UnreadIndicatorDot(
                                                                size = 6.dp,
                                                                scale = syncedDotScale,
                                                                modifier = Modifier.testTag("folder_app_label_unread_dot_${app.packageName}"),
                                                            )
                                                            Spacer(modifier = Modifier.width(8.dp))
                                                        }
                                                        Text(
                                                            text = app.label,
                                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                                fontWeight = if (appHasUnread) FontWeight.Bold else FontWeight.Normal,
                                                                shadow = popupTextShadow,
                                                            ),
                                                            color = effectiveLabelColor,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            textAlign = TextAlign.End,
                                                            modifier = Modifier.weight(1f, fill = false),
                                                        )
                                                    }
                                                    if (!previewText.isNullOrBlank() && !isReordering) {
                                                        Text(
                                                            text = previewText,
                                                            style = MaterialTheme.typography.bodyMedium.copy(shadow = popupTextShadow),
                                                            color = mutedLabelColor,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            textAlign = TextAlign.End,
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.graphicsLayer {
                                                        if (appHasUnread && !isReordering) {
                                                            translationX = unreadVibrationXPx
                                                            translationY = unreadBounceYPx
                                                            rotationZ = unreadVibrationRotDeg
                                                        }
                                                    },
                                                ) {
                                                    MonochromeAppIcon(
                                                        app = app,
                                                        size = folderAppIconSize,
                                                        tint = customAppIconTint ?: defaultPopupInk,
                                                        showGlassBackdrop = false,
                                                        packBitmap = state.appPackIcons[app.componentKey],
                                                        monochrome = state.preferences.useMonochromeIcons,
                                                        tintBitmap = state.preferences.appIconColorArgb != null,
                                                        isPaused = app.isWorkProfile && isWorkProfilePaused,
                                                    )
                                                    if (appHasUnread && !isReordering) {
                                                        val appUnreadCount = folderUi.unreadCountsByBadgeKey[app.badgeKey()] ?: 1
                                                        UnreadIndicatorDot(
                                                            size = 8.dp,
                                                            count = appUnreadCount,
                                                            withDarkBorder = true,
                                                            scale = syncedDotScale,
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .offset(x = 2.dp, y = (-2).dp)
                                                                .testTag("folder_app_unread_dot_${app.packageName}"),
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        if (!isReordering) {
                                            AppUnreadActionMenu(
                                                expanded = appMenuExpanded,
                                                hasUnread = appHasUnread,
                                                onDismiss = { appMenuExpanded = false },
                                                onRenameApp = { onRenameApp(app) },
                                                onChangeAppIcon = { onChangeAppIcon(app) },
                                                onDismissUnread = { onDismissUnread(app) },
                                                onOpenAppInfo = { onOpenAppInfo(app) },
                                                onUninstallApp = { onUninstallApp(app) },
                                                onRemoveFromFolder = { onRemoveAppFromFolder(app) },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = draggedKey != null && !isReordering,
                            enter = expandVertically(animationSpec = veilTheme.motion.fluid.toAnimationSpec()) +
                                fadeIn(animationSpec = veilTheme.motion.snappy.toAnimationSpec()),
                            exit = shrinkVertically(animationSpec = veilTheme.motion.fluid.toAnimationSpec()) +
                                fadeOut(animationSpec = veilTheme.motion.snappy.toAnimationSpec()),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        VeilErrorSoft.copy(alpha = if (isHoveringRemoveZone) 0.34f else 0.14f),
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = VeilErrorSoft.copy(alpha = if (isHoveringRemoveZone) 0.85f else 0.38f),
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    .onGloballyPositioned { coords ->
                                        removeDropBoundsInRoot = coords.boundsInRoot()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("folder_remove_drop_zone"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FolderOff,
                                    contentDescription = null,
                                    tint = VeilErrorSoft,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.folder_reorder_remove_drop_zone),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isHoveringRemoveZone) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = VeilErrorSoft,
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
private fun StaggeredFolderItemContainer(
    folderId: String,
    index: Int,
    animateOnOpen: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val veilTheme = LocalVeilTheme.current
    val alphaAnim = remember(folderId) { Animatable(if (animateOnOpen) 0f else 1f) }
    val offsetYAnim = remember(folderId) { Animatable(if (animateOnOpen) 16f else 0f) }

    LaunchedEffect(folderId) {
        if (animateOnOpen) {
            delay((index.coerceAtMost(8) * 22L))
            coroutineScope {
                launch {
                    alphaAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                    )
                }
                launch {
                    offsetYAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
                    )
                }
            }
        } else {
            alphaAnim.snapTo(1f)
            offsetYAnim.snapTo(0f)
        }
    }

    Box(
        modifier = modifier.graphicsLayer {
            alpha = alphaAnim.value
            translationY = offsetYAnim.value
        },
    ) {
        content()
    }
}

private fun Modifier.folderItemGestures(
    itemKey: Any,
    isReordering: Boolean,
    enabled: Boolean,
    haptics: HapticFeedback,
    interactionSource: MutableInteractionSource,
    rootCoordsProvider: () -> LayoutCoordinates?,
    onTap: () -> Unit,
    onLongPressMenu: () -> Unit,
    onStartDrag: () -> Unit,
    onDragDelta: (dx: Float, dy: Float, pointerRootPos: Offset) -> Unit,
    onFinishDrag: () -> Unit,
): Modifier = pointerInput(itemKey, isReordering, enabled) {
    if (!enabled) return@pointerInput
    val touchSlop = viewConfiguration.touchSlop
    val dragStartSlop = (touchSlop * 0.75f).coerceAtLeast(10f)
    val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis

    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val downUptimeMs = down.uptimeMillis
        val pressInteraction = PressInteraction.Press(down.position)
        interactionSource.tryEmit(pressInteraction)

        var currentPos = down.position
        var movedBeforeLongPress = false
        var longPressTriggered = false
        var pointerReleased = false

        while (!pointerReleased && !longPressTriggered) {
            val elapsed = SystemClock.uptimeMillis() - downUptimeMs
            val remaining = (longPressTimeoutMs - elapsed).coerceAtLeast(0L)
            if (remaining == 0L) {
                longPressTriggered = true
                break
            }
            val event = withTimeoutOrNull(remaining) {
                awaitPointerEvent(PointerEventPass.Main)
            }
            if (event == null) {
                longPressTriggered = true
                break
            }
            val change = event.changes.firstOrNull { it.id == down.id }
            if (change == null || !change.pressed) {
                pointerReleased = true
                break
            }
            if (change.isConsumed) {
                movedBeforeLongPress = true
                break
            }
            currentPos = change.position
            val movedDist = hypot(currentPos.x - down.position.x, currentPos.y - down.position.y)
            if (isReordering && movedDist > (touchSlop * 0.5f).coerceAtLeast(6f)) {
                change.consume()
                longPressTriggered = true
                break
            }
            if (movedDist > touchSlop) {
                movedBeforeLongPress = true
                break
            }
        }

        if (movedBeforeLongPress) {
            interactionSource.tryEmit(PressInteraction.Cancel(pressInteraction))
            return@awaitEachGesture
        }

        if (pointerReleased && !longPressTriggered) {
            interactionSource.tryEmit(PressInteraction.Release(pressInteraction))
            if (!isReordering) {
                onTap()
            }
            return@awaitEachGesture
        }

        interactionSource.tryEmit(PressInteraction.Release(pressInteraction))
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)

        val anchorPos = currentPos
        var lastLocalPos = anchorPos
        var lastRootPos: Offset? = rootCoordsProvider()?.localToRoot(anchorPos)
        var dragStarted = false
        if (isReordering) {
            dragStarted = true
            onStartDrag()
            val initialDx = currentPos.x - down.position.x
            val initialDy = currentPos.y - down.position.y
            if (abs(initialDx) > 0.5f || abs(initialDy) > 0.5f) {
                val rootPos = lastRootPos ?: currentPos
                onDragDelta(initialDx, initialDy, rootPos)
            }
        }

        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            val change = event.changes.firstOrNull { it.id == down.id }
            if (change == null || !change.pressed) {
                break
            }
            val pos = change.position
            val rootPos = rootCoordsProvider()?.localToRoot(pos)
            change.consume()
            if (!dragStarted) {
                val movedFromAnchor = if (rootPos != null && lastRootPos != null) {
                    hypot(rootPos.x - lastRootPos.x, rootPos.y - lastRootPos.y)
                } else {
                    hypot(pos.x - anchorPos.x, pos.y - anchorPos.y)
                }
                if (movedFromAnchor > dragStartSlop) {
                    dragStarted = true
                    onStartDrag()
                    val dx = if (rootPos != null && lastRootPos != null) rootPos.x - lastRootPos.x else pos.x - lastLocalPos.x
                    val dy = if (rootPos != null && lastRootPos != null) rootPos.y - lastRootPos.y else pos.y - lastLocalPos.y
                    onDragDelta(dx, dy, rootPos ?: pos)
                    lastRootPos = rootPos
                    lastLocalPos = pos
                }
            } else {
                val dx = if (rootPos != null && lastRootPos != null) rootPos.x - lastRootPos.x else pos.x - lastLocalPos.x
                val dy = if (rootPos != null && lastRootPos != null) rootPos.y - lastRootPos.y else pos.y - lastLocalPos.y
                onDragDelta(dx, dy, rootPos ?: pos)
                lastRootPos = rootPos
                lastLocalPos = pos
            }
        }

        if (dragStarted) {
            onFinishDrag()
        } else if (!isReordering) {
            onLongPressMenu()
        }
    }
}

@Composable
private fun AppUnreadActionMenu(
    expanded: Boolean,
    hasUnread: Boolean,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    canReorderFavorites: Boolean = false,
    onDismiss: () -> Unit,
    onRenameApp: () -> Unit,
    onChangeAppIcon: () -> Unit,
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {},
    onReorderFavorites: () -> Unit = {},
    onDismissUnread: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onUninstallApp: () -> Unit,
    onRemoveFromFolder: (() -> Unit)? = null,
) {
    val veilTheme = LocalVeilTheme.current
    val accentColor = LocalVeilAccent.current
    val isNightActive = LocalAdaptiveContrast.current.isDimOrBedtime
    val menuVisuals = remember(veilTheme, isNightActive) {
        resolveVeilSurfaceVisuals(
            theme = veilTheme,
            tier = VeilSurfaceTier.OVERLAY,
            isAdaptiveNightActive = isNightActive,
        )
    }
    val menuShape = RoundedCornerShape(veilTheme.shape.mediumCornerDp.dp)
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = menuShape,
        containerColor = menuVisuals.baseColor,
        border = BorderStroke(1.dp, menuVisuals.borderHighlightColor),
        modifier = Modifier.widthIn(min = 250.dp, max = 310.dp),
    ) {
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
        if (canReorderFavorites) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.action_reorder_favorites),
                        color = VeilSilver,
                        softWrap = true,
                        maxLines = 2,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = null,
                        tint = accentColor,
                    )
                },
                onClick = {
                    onDismiss()
                    onReorderFavorites()
                },
            )
        }
        if (canMoveUp) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.action_move_up),
                        color = VeilSilver,
                        softWrap = true,
                        maxLines = 2,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.ArrowUpward,
                        contentDescription = null,
                        tint = VeilMutedSilver,
                    )
                },
                onClick = {
                    onDismiss()
                    onMoveUp()
                },
            )
        }
        if (canMoveDown) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.action_move_down),
                        color = VeilSilver,
                        softWrap = true,
                        maxLines = 2,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.ArrowDownward,
                        contentDescription = null,
                        tint = VeilMutedSilver,
                    )
                },
                onClick = {
                    onDismiss()
                    onMoveDown()
                },
            )
        }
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
        if (onRemoveFromFolder != null) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.folder_action_remove_app),
                        color = VeilSilver,
                        softWrap = true,
                        maxLines = 2,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.FolderOff,
                        contentDescription = null,
                        tint = VeilMutedSilver,
                    )
                },
                onClick = {
                    onDismiss()
                    onRemoveFromFolder()
                },
            )
        }
        HorizontalDivider(color = VeilHairline)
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
