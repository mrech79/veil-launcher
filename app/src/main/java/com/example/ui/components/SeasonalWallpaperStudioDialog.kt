package com.example.ui.components

import android.net.Uri
import android.os.Build
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.zIndex
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import com.example.R
import com.example.model.PendingWallpaperDraft
import com.example.model.SeasonalAtmospherePreset
import com.example.model.SeasonalDynamicWeatherMapper
import com.example.model.SeasonalParamDef
import com.example.model.SeasonalSlotConfig
import com.example.model.SeasonalWallpaperConfig
import com.example.model.SeasonalWeatherCatalog
import com.example.model.SeasonalWeatherType
import com.example.model.WallpaperFitMode
import com.example.model.WeatherState
import com.example.wallpaper.SeasonalLiveCanvas
import com.example.wallpaper.WallpaperMediaManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Native Jetpack Compose version of Seasonal Live Wallpaper Studio:
 * - Full-bleed locked-camera wallpaper canvas preview
 * - Upload any photo (EXIF-oriented & formatted to wallpaper scale, Cover or Contain) or Default Scene
 * - Dynamic live-weather mode driven by local weather & Location Services
 * - Dual weather layer selectors (Snow, Rain, Lightning, Fall Leaves, Fog) with dedicated parameter sliders
 * - Loop length selector (5s, 10s, 15s) and "Set Video Wallpaper" CTA that generates the formatted
 *   video loop and opens Wallpaper & Style Destination picker (Home / Lock Screen / Home & Lock Screen).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeasonalWallpaperStudioDialog(
    initialConfig: SeasonalWallpaperConfig = SeasonalWallpaperConfig(),
    weatherState: WeatherState = WeatherState.Unavailable,
    useFahrenheit: Boolean = true,
    onRequestWeatherPermission: () -> Unit = {},
    onVideoWallpaperReady: (PendingWallpaperDraft, SeasonalWallpaperConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var config by remember {
        mutableStateOf(
            if (initialConfig.dynamicWeatherEnabled) {
                SeasonalDynamicWeatherMapper.applyDynamicWeatherFromState(initialConfig, weatherState)
            } else {
                initialConfig
            },
        )
    }
    var lastManualSlot1 by remember {
        mutableStateOf(
            if (!initialConfig.dynamicWeatherEnabled && initialConfig.slot1.type != SeasonalWeatherType.NONE) {
                initialConfig.slot1
            } else {
                SeasonalWeatherCatalog.defaultSlot(SeasonalWeatherType.SNOW)
            },
        )
    }
    var lastManualSlot2 by remember {
        mutableStateOf(
            if (!initialConfig.dynamicWeatherEnabled) {
                initialConfig.slot2
            } else {
                SeasonalWeatherCatalog.defaultSlot(SeasonalWeatherType.NONE)
            },
        )
    }
    var hudHidden by remember { mutableStateOf(false) }
    var dockCollapsed by remember { mutableStateOf(false) }
    var isEncoding by remember { mutableStateOf(false) }
    var encodeProgress by remember { mutableFloatStateOf(0f) }
    var encodingJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(config.dynamicWeatherEnabled, weatherState) {
        if (config.dynamicWeatherEnabled && weatherState is WeatherState.Loaded) {
            config = SeasonalDynamicWeatherMapper.applyDynamicWeather(
                config = config,
                weatherCode = weatherState.weatherCode,
                isDay = weatherState.isDay,
            )
        }
    }

    val studioSkyAccent = Color(0xFF38BDF8)
    val studioIndigoAccent = Color(0xFF818CF8)
    val glassPanelColor = Color(0xC70D121C)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val imported = WallpaperMediaManager.importPhotoToFile(
                    context = context,
                    uri = uri,
                    prefix = "studio_bg",
                )
                if (imported != null) {
                    val (file, displayName, _) = imported
                    config = config.copy(
                        backgroundPhotoPath = file.absolutePath,
                        backgroundPhotoName = displayName,
                    )
                }
            }
        }
    }

    Dialog(
        onDismissRequest = {
            if (!isEncoding) onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val dialogView = LocalView.current
        SideEffect {
            val win = (dialogView.parent as? DialogWindowProvider)?.window
            if (win != null) {
                WindowCompat.setDecorFitsSystemWindows(win, false)
                win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                win.setGravity(Gravity.FILL)
                win.addFlags(
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS,
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val lp = win.attributes
                    lp.layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    } else {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                    win.attributes = lp
                }
                @Suppress("DEPRECATION")
                win.statusBarColor = android.graphics.Color.TRANSPARENT
                @Suppress("DEPRECATION")
                win.navigationBarColor = android.graphics.Color.TRANSPARENT
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    win.isNavigationBarContrastEnforced = false
                }
                ViewCompat.requestApplyInsets(win.decorView)
            }
        }

        BackHandler(enabled = hudHidden && !isEncoding) {
            hudHidden = false
        }

        BackHandler {
            if (isEncoding) {
                encodingJob?.cancel()
                isEncoding = false
            } else if (hudHidden) {
                hudHidden = false
            } else {
                onDismiss()
            }
        }

        val density = LocalDensity.current
        val navBottomDp = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
        val gestureBottomDp = with(density) { WindowInsets.systemGestures.getBottom(density).toDp() }
        val tappableBottomDp = with(density) { WindowInsets.tappableElement.getBottom(density).toDp() }
        val statusTopDp = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
        val cutoutTopDp = with(density) { WindowInsets.displayCutout.getTop(density).toDp() }
        val safeTopInsetDp = maxOf(statusTopDp, cutoutTopDp, 12.dp)
        val safeBottomInsetDp = maxOf(navBottomDp, gestureBottomDp, tappableBottomDp, 28.dp)
        val dockBottomPadding = safeBottomInsetDp + 16.dp

        val triggerVideoEncode: () -> Unit = {
            if (!isEncoding) {
                isEncoding = true
                encodeProgress = 0f
                encodingJob = scope.launch {
                    val draft = WallpaperMediaManager.createSeasonalVideoDraft(
                        context = context,
                        config = config,
                        onProgress = { encodeProgress = it },
                    )
                    isEncoding = false
                    onVideoWallpaperReady(draft, config)
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF07090E))
                .testTag("seasonal_studio_dialog"),
        ) {
            val dockMaxHeight = (maxHeight - safeTopInsetDp - dockBottomPadding - 72.dp).coerceAtLeast(240.dp)
            // Full-bleed locked-camera wallpaper canvas
            SeasonalLiveCanvas(
                config = config,
                isPlaying = !isEncoding,
                modifier = Modifier.fillMaxSize(),
            )

            // Top Floating Action Bar
            if (!hudHidden) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(
                            start = 14.dp,
                            end = 14.dp,
                            top = safeTopInsetDp + 8.dp,
                            bottom = 12.dp,
                        ),
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = glassPanelColor,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = !isEncoding, onClick = onDismiss)
                            .testTag("studio_back_btn"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.picker_done),
                                tint = studioSkyAccent,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.wallpaper_style_title),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFF1F5F9),
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = glassPanelColor,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { hudHidden = true }
                            .testTag("studio_hide_ui_btn"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Visibility,
                                contentDescription = null,
                                tint = Color(0xFF34D399),
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.wallpaper_studio_hide_ui),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFF1F5F9),
                            )
                        }
                    }
                }
            }

            // Restore Controls Floating Pill when UI is hidden
            if (hudHidden) {
                Surface(
                    shape = CircleShape,
                    color = glassPanelColor,
                    border = BorderStroke(1.2.dp, studioSkyAccent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .zIndex(20f)
                        .imePadding()
                        .padding(
                            start = 20.dp,
                            end = 20.dp,
                            top = 12.dp,
                            bottom = safeBottomInsetDp + 20.dp,
                        )
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .clickable { hudHidden = false }
                        .testTag("studio_show_controls_btn"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = null,
                            tint = studioSkyAccent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.wallpaper_studio_show_controls),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                        )
                    }
                }
            }

            // Bottom Glassmorphic Control Dock
            if (!hudHidden) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = glassPanelColor,
                    border = BorderStroke(
                        width = if (dockCollapsed) 1.25.dp else 1.dp,
                        color = if (dockCollapsed) studioSkyAccent.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.14f),
                    ),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .zIndex(10f)
                        .imePadding()
                        .padding(
                            start = 12.dp,
                            end = 12.dp,
                            top = 8.dp,
                            bottom = dockBottomPadding,
                        )
                        .widthIn(max = 580.dp)
                        .heightIn(max = dockMaxHeight)
                        .fillMaxWidth()
                        .then(
                            if (dockCollapsed) {
                                Modifier.testTag("studio_minimized_bar")
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = if (dockCollapsed) 12.dp else 14.dp),
                    ) {
                        // Dock Header (always remains clearly visible when minimized, with quick Set & Expand actions)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (dockCollapsed) {
                                        Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { dockCollapsed = false }
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(0xFF38BDF8), Color(0xFF6366F1)),
                                            ),
                                        ),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Cloud,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Column {
                                    Text(
                                        text = stringResource(R.string.wallpaper_studio_title),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = stringResource(R.string.wallpaper_studio_subtitle),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF94A3B8),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            if (dockCollapsed) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .heightIn(min = 42.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(studioSkyAccent, Color(0xFF6366F1)),
                                            ),
                                        )
                                        .clickable(enabled = !isEncoding, onClick = triggerVideoEncode)
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("studio_minimized_set_btn"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.wallpaper_studio_set_short),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFF020617),
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .heightIn(min = 42.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { dockCollapsed = !dockCollapsed }
                                    .testTag("studio_collapse_dock_btn"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = if (dockCollapsed) {
                                            stringResource(R.string.wallpaper_studio_expand)
                                        } else {
                                            stringResource(R.string.wallpaper_studio_minimize)
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color(0xFFE2E8F0),
                                    )
                                    Icon(
                                        imageVector = if (dockCollapsed) {
                                            Icons.Rounded.KeyboardArrowUp
                                        } else {
                                            Icons.Rounded.KeyboardArrowDown
                                        },
                                        contentDescription = null,
                                        tint = Color(0xFFE2E8F0),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = !dockCollapsed,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(top = 10.dp),
                            ) {
                                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .heightIn(max = (dockMaxHeight - 210.dp).coerceAtLeast(120.dp))
                                        .verticalScroll(rememberScrollState()),
                                ) {

                                // 1. Background Photo Loader
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.White.copy(alpha = 0.05f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(12.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(Color(0xFF1E293B))
                                                    .border(
                                                        1.dp,
                                                        Color.White.copy(alpha = 0.10f),
                                                        RoundedCornerShape(10.dp),
                                                    ),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Image,
                                                    contentDescription = null,
                                                    tint = studioSkyAccent,
                                                    modifier = Modifier.size(19.dp),
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = config.backgroundPhotoName
                                                        ?: stringResource(R.string.wallpaper_studio_default_bg),
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "Auto-scaled & formatted for phone wallpapers",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFF94A3B8),
                                                )
                                            }
                                        }

                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Button(
                                                onClick = {
                                                    photoPickerLauncher.launch(
                                                        PickVisualMediaRequest(
                                                            ActivityResultContracts.PickVisualMedia.ImageOnly,
                                                        ),
                                                    )
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = studioSkyAccent,
                                                    contentColor = Color(0xFF020617),
                                                ),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("studio_choose_photo_btn"),
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.wallpaper_studio_choose_photo),
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                    maxLines = 1,
                                                )
                                            }

                                            OutlinedButton(
                                                onClick = {
                                                    if (!config.dynamicWeatherEnabled) {
                                                        if (config.slot1.type != SeasonalWeatherType.NONE) {
                                                            lastManualSlot1 = config.slot1
                                                        }
                                                        lastManualSlot2 = config.slot2
                                                        if (weatherState is WeatherState.NeedsPermission) {
                                                            onRequestWeatherPermission()
                                                        }
                                                        config = SeasonalDynamicWeatherMapper.applyDynamicWeatherFromState(
                                                            config = config,
                                                            weatherState = weatherState,
                                                        )
                                                    } else {
                                                        config = config.copy(
                                                            dynamicWeatherEnabled = false,
                                                            atmospherePreset = SeasonalAtmospherePreset.NONE,
                                                            slot1 = lastManualSlot1,
                                                            slot2 = lastManualSlot2,
                                                        )
                                                    }
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(
                                                    width = if (config.dynamicWeatherEnabled) 1.5.dp else 1.dp,
                                                    color = if (config.dynamicWeatherEnabled) {
                                                        studioSkyAccent
                                                    } else {
                                                        Color.White.copy(alpha = 0.18f)
                                                    },
                                                ),
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    containerColor = if (config.dynamicWeatherEnabled) {
                                                        studioSkyAccent.copy(alpha = 0.22f)
                                                    } else {
                                                        Color.Transparent
                                                    },
                                                ),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("studio_dynamic_toggle_btn"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.AutoAwesome,
                                                    contentDescription = null,
                                                    tint = if (config.dynamicWeatherEnabled) {
                                                        studioSkyAccent
                                                    } else {
                                                        Color(0xFFE2E8F0)
                                                    },
                                                    modifier = Modifier.size(15.dp),
                                                )
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Text(
                                                    text = stringResource(R.string.wallpaper_studio_dynamic),
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = if (config.dynamicWeatherEnabled) {
                                                            FontWeight.Bold
                                                        } else {
                                                            FontWeight.Medium
                                                        },
                                                    ),
                                                    color = if (config.dynamicWeatherEnabled) {
                                                        Color.White
                                                    } else {
                                                        Color(0xFFE2E8F0)
                                                    },
                                                    maxLines = 1,
                                                )
                                            }

                                            OutlinedButton(
                                                onClick = {
                                                    val nextMode = if (config.fitMode == WallpaperFitMode.COVER) {
                                                        WallpaperFitMode.CONTAIN
                                                    } else {
                                                        WallpaperFitMode.COVER
                                                    }
                                                    config = config.copy(fitMode = nextMode)
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("studio_fit_mode_btn"),
                                            ) {
                                                Text(
                                                    text = if (config.fitMode == WallpaperFitMode.CONTAIN) {
                                                        stringResource(R.string.wallpaper_fit_contain)
                                                    } else {
                                                        stringResource(R.string.wallpaper_fit_cover)
                                                    },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = Color(0xFFE2E8F0),
                                                    maxLines = 1,
                                                )
                                            }

                                            if (config.backgroundPhotoPath != null) {
                                                OutlinedButton(
                                                    onClick = {
                                                        config = config.copy(
                                                            backgroundPhotoPath = null,
                                                            backgroundPhotoName = null,
                                                        )
                                                    },
                                                    shape = RoundedCornerShape(12.dp),
                                                    border = BorderStroke(
                                                        1.dp,
                                                        Color(0xFFF43F5E).copy(alpha = 0.45f),
                                                    ),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("studio_reset_bg_btn"),
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.wallpaper_reset_default),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = Color(0xFFFDA4AF),
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                        }

                                        val liveStatusText = when (weatherState) {
                                            is WeatherState.Loaded -> {
                                                val tempText = formatCompactDegree(
                                                    tempC = weatherState.temperatureC,
                                                    useFahrenheit = useFahrenheit,
                                                    includeUnit = true,
                                                )
                                                stringResource(
                                                    R.string.wallpaper_studio_dynamic_synced,
                                                    tempText,
                                                    weatherState.summary,
                                                )
                                            }
                                            is WeatherState.NeedsPermission ->
                                                stringResource(R.string.wallpaper_studio_dynamic_location_needed)
                                            WeatherState.Loading ->
                                                stringResource(R.string.wallpaper_studio_dynamic_loading)
                                            WeatherState.Unavailable ->
                                                stringResource(R.string.wallpaper_studio_dynamic_unavailable)
                                        }
                                        Text(
                                            text = liveStatusText,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                            ),
                                            color = if (config.dynamicWeatherEnabled) {
                                                Color(0xFF7DD3FC)
                                            } else {
                                                Color(0xFF94A3B8)
                                            },
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("studio_dynamic_status_line"),
                                        )
                                    }
                                }

                                // 2. Dual Weather Layer Selectors
                                val slot1DynamicFallback = when {
                                    !config.dynamicWeatherEnabled -> null
                                    config.atmospherePreset == SeasonalAtmospherePreset.CLEAR_DAY ->
                                        stringResource(R.string.wallpaper_studio_dynamic_clear_day)
                                    config.atmospherePreset == SeasonalAtmospherePreset.CLEAR_NIGHT ->
                                        stringResource(R.string.wallpaper_studio_dynamic_clear_night)
                                    else -> null
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    WeatherSlotSelectorCard(
                                        label = stringResource(R.string.wallpaper_studio_slot1),
                                        selectedType = config.slot1.type,
                                        choices = SeasonalWeatherType.primaryChoices,
                                        accentColor = studioSkyAccent,
                                        enabled = !config.dynamicWeatherEnabled,
                                        noneDisplayOverride = slot1DynamicFallback,
                                        onSelect = { newType ->
                                            val updated = SeasonalWeatherCatalog.defaultSlot(newType)
                                            lastManualSlot1 = updated
                                            config = config.copy(
                                                dynamicWeatherEnabled = false,
                                                atmospherePreset = SeasonalAtmospherePreset.NONE,
                                                slot1 = updated,
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("studio_slot1_selector"),
                                    )

                                    WeatherSlotSelectorCard(
                                        label = stringResource(R.string.wallpaper_studio_slot2),
                                        selectedType = config.slot2.type,
                                        choices = SeasonalWeatherType.secondaryChoices,
                                        accentColor = if (config.slot2.type == SeasonalWeatherType.NONE) {
                                            Color(0xFF475569)
                                        } else {
                                            studioIndigoAccent
                                        },
                                        enabled = !config.dynamicWeatherEnabled,
                                        onSelect = { newType ->
                                            val updated = SeasonalWeatherCatalog.defaultSlot(newType)
                                            lastManualSlot2 = updated
                                            config = config.copy(
                                                dynamicWeatherEnabled = false,
                                                atmospherePreset = SeasonalAtmospherePreset.NONE,
                                                slot2 = updated,
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("studio_slot2_selector"),
                                    )
                                }

                                if (config.dynamicWeatherEnabled) {
                                    Surface(
                                        shape = CircleShape,
                                        color = studioSkyAccent.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, studioSkyAccent.copy(alpha = 0.45f)),
                                        modifier = Modifier.testTag("studio_dynamic_auto_update_badge"),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF34D399)),
                                            )
                                            Text(
                                                text = stringResource(R.string.wallpaper_studio_dynamic_badge),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                color = Color(0xFFE0F2FE),
                                            )
                                        }
                                    }
                                }

                                // 3. Dedicated Parameter Filters
                                SlotParametersCard(
                                    slot = config.slot1,
                                    accentColor = studioSkyAccent,
                                    onParamChange = { key, value ->
                                        val updatedParams = config.slot1.params.toMutableMap().apply {
                                            put(key, value)
                                        }
                                        config = config.copy(slot1 = config.slot1.copy(params = updatedParams))
                                    },
                                    onResetDefaults = {
                                        config = config.copy(
                                            slot1 = SeasonalWeatherCatalog.defaultSlot(config.slot1.type),
                                        )
                                    },
                                )

                                if (config.slot2.type != SeasonalWeatherType.NONE) {
                                    SlotParametersCard(
                                        slot = config.slot2,
                                        accentColor = studioIndigoAccent,
                                        onParamChange = { key, value ->
                                            val updatedParams = config.slot2.params.toMutableMap().apply {
                                                put(key, value)
                                            }
                                            config = config.copy(slot2 = config.slot2.copy(params = updatedParams))
                                        },
                                        onResetDefaults = {
                                            config = config.copy(
                                                slot2 = SeasonalWeatherCatalog.defaultSlot(config.slot2.type),
                                            )
                                        },
                                    )
                                }
                                } // End scrollable parameters column

                                // 4. Pinned Loop Length & "Set Video Wallpaper" Footer (always visible above nav bar)
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, studioSkyAccent.copy(alpha = 0.30f)),
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(
                                                    studioSkyAccent.copy(alpha = 0.16f),
                                                    studioIndigoAccent.copy(alpha = 0.16f),
                                                ),
                                            ),
                                        ),
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(12.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.wallpaper_studio_loop_length),
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                color = Color(0xFFE2E8F0),
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(Color(0xB3020617))
                                                    .border(
                                                        1.dp,
                                                        Color.White.copy(alpha = 0.10f),
                                                        RoundedCornerShape(12.dp),
                                                    )
                                                    .padding(4.dp),
                                            ) {
                                                listOf(5, 10, 15).forEach { sec ->
                                                    val selected = config.loopDurationSec == sec
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(9.dp))
                                                            .background(
                                                                if (selected) studioSkyAccent else Color.Transparent,
                                                            )
                                                            .clickable {
                                                                config = config.copy(loopDurationSec = sec)
                                                            }
                                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                                            .testTag("studio_duration_${sec}s"),
                                                    ) {
                                                        Text(
                                                            text = "${sec}s",
                                                            style = MaterialTheme.typography.labelMedium.copy(
                                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                            ),
                                                            color = if (selected) Color(0xFF020617) else Color(0xFFCBD5E1),
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(
                                                    Brush.horizontalGradient(
                                                        listOf(studioSkyAccent, Color(0xFF6366F1)),
                                                    ),
                                                )
                                                .clickable(enabled = !isEncoding, onClick = triggerVideoEncode)
                                                .testTag("studio_set_video_wallpaper_btn"),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.wallpaper_studio_set_video_cta),
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = FontWeight.Bold,
                                                ),
                                                color = Color(0xFF020617),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Formatting / Video Creation Progress Overlay
            if (isEncoding) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.72f)),
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = glassPanelColor,
                        border = BorderStroke(1.dp, studioSkyAccent.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .padding(24.dp)
                            .widthIn(max = 360.dp)
                            .fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(20.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.wallpaper_studio_encoding,
                                    config.loopDurationSec,
                                    (encodeProgress * 100f).roundToInt().coerceIn(0, 100),
                                ),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                            )
                            LinearProgressIndicator(
                                progress = { encodeProgress },
                                color = studioSkyAccent,
                                trackColor = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                            )
                            OutlinedButton(
                                onClick = {
                                    encodingJob?.cancel()
                                    isEncoding = false
                                },
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                            ) {
                                Text(stringResource(android.R.string.cancel), color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherSlotSelectorCard(
    label: String,
    selectedType: String,
    choices: List<String>,
    accentColor: Color,
    enabled: Boolean = true,
    noneDisplayOverride: String? = null,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val selectedMeta = SeasonalWeatherCatalog.metaFor(selectedType)
    val displayText = if (selectedMeta != null) {
        "${selectedMeta.badge} ${selectedMeta.label}"
    } else {
        noneDisplayOverride ?: "🚫 None (Single)"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = if (enabled) 0.05f else 0.03f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (enabled) 0.10f else 0.06f)),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                    ),
                    color = accentColor.copy(alpha = if (enabled) 1f else 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = if (enabled) 1f else 0.5f)),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Box {
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = Color(if (enabled) 0xE60F172A else 0xAA0F172A),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = if (enabled) 0.15f else 0.08f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .clickable(enabled = enabled) { menuExpanded = true },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = displayText,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = if (enabled) 1f else 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = Color(0xFFCBD5E1).copy(alpha = if (enabled) 1f else 0.45f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = Color(0xFF0F172A),
                ) {
                    choices.forEach { choice ->
                        val meta = SeasonalWeatherCatalog.metaFor(choice)
                        val text = if (meta != null) {
                            "${meta.badge} ${meta.label}"
                        } else {
                            "🚫 None (Single Effect)"
                        }
                        DropdownMenuItem(
                            text = {
                                Text(text = text, color = Color.White)
                            },
                            onClick = {
                                menuExpanded = false
                                onSelect(choice)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SlotParametersCard(
    slot: SeasonalSlotConfig,
    accentColor: Color,
    onParamChange: (String, Float) -> Unit,
    onResetDefaults: () -> Unit,
) {
    val meta = SeasonalWeatherCatalog.metaFor(slot.type) ?: return
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.05f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "${meta.badge} ${meta.label} Parameters",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = accentColor,
                )
                Text(
                    text = stringResource(R.string.wallpaper_studio_reset_defaults),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF94A3B8),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onResetDefaults)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }

            meta.params.chunked(2).forEach { pair ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    pair.forEach { paramDef ->
                        ParamSliderTile(
                            paramDef = paramDef,
                            value = slot.paramValue(paramDef.key),
                            accentColor = accentColor,
                            onValueChange = { onParamChange(paramDef.key, it) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ParamSliderTile(
    paramDef: SeasonalParamDef,
    value: Float,
    accentColor: Color,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0x990F172A),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = paramDef.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFCBD5E1),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = paramDef.formatValue(value),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color(0xFF7DD3FC),
                )
            }
            Slider(
                value = value.coerceIn(paramDef.min, paramDef.max),
                onValueChange = { raw ->
                    val stepped = if (paramDef.step > 0f) {
                        val steps = ((raw - paramDef.min) / paramDef.step).roundToInt()
                        (paramDef.min + steps * paramDef.step).coerceIn(paramDef.min, paramDef.max)
                    } else {
                        raw
                    }
                    onValueChange(stepped)
                },
                valueRange = paramDef.min..paramDef.max,
                colors = SliderDefaults.colors(
                    thumbColor = accentColor,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                ),
                modifier = Modifier.height(28.dp),
            )
        }
    }
}
