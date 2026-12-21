package com.example.ui.components

import android.graphics.Bitmap
import android.os.Build
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.WallpaperShuffleResolver
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilCardGlass
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilSlider
import com.example.wallpaper.WallpaperMediaManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

enum class WallpaperCollectionKind {
    PHOTOS,
    VIDEOS,
}

private val ModalContainerShape = RoundedCornerShape(24.dp)
private val GridTileShape = RoundedCornerShape(14.dp)
private val DestructiveRed = Color(0xFFF87171)
private val DaySectionAmber = Color(0xFFFBBF24)
private val NightSectionIndigo = Color(0xFF93C5FD)

@Composable
internal fun WallpaperCollectionManagerModal(
    kind: WallpaperCollectionKind,
    itemPaths: List<String>,
    itemNames: List<String>,
    activeIndex: Int,
    isCollectionActive: Boolean,
    isSolarShuffle: Boolean,
    brightnessScores: Map<String, Float> = emptyMap(),
    isBusy: Boolean,
    accentColor: Color,
    dayNightSplitPercent: Int = WallpaperShuffleResolver.DEFAULT_DAY_SPLIT_PERCENT,
    onDayNightSplitChange: (Int) -> Unit = {},
    onSelectItem: (Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onAddMore: () -> Unit,
    onDismiss: () -> Unit,
) {
    val activeTheme = LocalVeilTheme.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val surfaceColor = Color(activeTheme.surfaceBaseArgb.toInt()).copy(alpha = 0.97f)
    val onSurfaceColor = Color(activeTheme.onSurfaceArgb.toInt()).copy(alpha = 1f)
    val onSurfaceMuted = Color(activeTheme.onSurfaceMutedArgb.toInt()).copy(alpha = 1f)
    val clampedPersistedSplit = WallpaperShuffleResolver.clampDaySplitPercent(dayNightSplitPercent)
    var sliderDayPercent by remember(clampedPersistedSplit) {
        mutableIntStateOf(clampedPersistedSplit)
    }
    LaunchedEffect(sliderDayPercent, clampedPersistedSplit) {
        if (sliderDayPercent != clampedPersistedSplit) {
            delay(150L)
            onDayNightSplitChange(sliderDayPercent)
        }
    }

    val title = stringResource(
        if (kind == WallpaperCollectionKind.PHOTOS) {
            R.string.wallpaper_collection_photos_title
        } else {
            R.string.wallpaper_collection_videos_title
        },
    )
    val countLabel = formatCollectionCount(kind = kind, count = itemPaths.size)
    val modeLabel = if (itemPaths.isEmpty()) {
        null
    } else if (isSolarShuffle) {
        stringResource(R.string.wallpaper_mode_solar_shuffle)
    } else {
        stringResource(R.string.wallpaper_mode_pinned)
    }
    val subtitle = if (modeLabel != null) "$countLabel • $modeLabel" else countLabel

    val parentDensity = LocalDensity.current
    val parentTopSafeInsetDp = with(parentDensity) {
        WindowInsets.statusBars
            .union(WindowInsets.displayCutout)
            .getTop(parentDensity)
            .toDp()
    }

    Dialog(
        onDismissRequest = onDismiss,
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
                win.setLayout(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                win.setGravity(Gravity.FILL)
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

        val dialogDensity = LocalDensity.current
        val dialogTopSafeInsetDp = with(dialogDensity) {
            WindowInsets.statusBars
                .union(WindowInsets.displayCutout)
                .getTop(dialogDensity)
                .toDp()
        }
        val fallbackExtraTopDp = (parentTopSafeInsetDp - dialogTopSafeInsetDp).coerceAtLeast(0.dp)

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.65f))
                .windowInsetsPadding(
                    WindowInsets.statusBars
                        .union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                )
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = fallbackExtraTopDp + 12.dp, bottom = 20.dp),
        ) {
            Surface(
                shape = ModalContainerShape,
                color = surfaceColor,
                contentColor = onSurfaceColor,
                border = BorderStroke(1.dp, VeilHairlineStrong),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .fillMaxHeight(0.84f)
                    .testTag("wallpaper_collection_manager_modal"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                ) {
                    // Header
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.16f)),
                        ) {
                            Icon(
                                imageVector = if (kind == WallpaperCollectionKind.PHOTOS) {
                                    Icons.Outlined.PhotoLibrary
                                } else {
                                    Icons.Outlined.VideoLibrary
                                },
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = onSurfaceColor,
                                softWrap = true,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = onSurfaceMuted,
                                softWrap = true,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("collection_manager_close_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.wallpaper_collection_done),
                                tint = onSurfaceMuted,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Day / Night Split slider + live pool counts
                    val (dayPoolCount, nightPoolCount) = WallpaperShuffleResolver.computePoolCounts(
                        totalCount = itemPaths.size,
                        daySplitPercent = sliderDayPercent,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(VeilCardGlass)
                            .border(1.dp, VeilHairline, RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("collection_day_night_split_card"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.wallpaper_day_night_split_title),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = onSurfaceColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(
                                    R.string.wallpaper_day_night_split_value,
                                    sliderDayPercent,
                                    100 - sliderDayPercent,
                                ),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = accentColor,
                                maxLines = 1,
                                modifier = Modifier.testTag("collection_day_night_split_value"),
                            )
                        }
                        VeilSlider(
                            value = sliderDayPercent.toFloat(),
                            onValueChange = { raw ->
                                sliderDayPercent = WallpaperShuffleResolver.clampDaySplitPercent(raw.roundToInt())
                            },
                            onValueChangeFinished = {
                                onDayNightSplitChange(sliderDayPercent)
                            },
                            valueRange = WallpaperShuffleResolver.MIN_DAY_SPLIT_PERCENT.toFloat()..
                                WallpaperShuffleResolver.MAX_DAY_SPLIT_PERCENT.toFloat(),
                            enabled = !isBusy,
                            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("collection_day_night_split_slider"),
                        )
                        Text(
                            text = stringResource(
                                R.string.wallpaper_day_night_pool_counts,
                                dayPoolCount,
                                nightPoolCount,
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = onSurfaceMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("collection_day_night_pool_counts"),
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Body: Empty state or thumbnail grid
                    if (itemPaths.isEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(VeilCardGlass)
                                .border(1.dp, VeilHairline, RoundedCornerShape(18.dp))
                                .padding(24.dp),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (kind == WallpaperCollectionKind.PHOTOS) {
                                        Icons.Outlined.PhotoLibrary
                                    } else {
                                        Icons.Outlined.VideoLibrary
                                    },
                                    contentDescription = null,
                                    tint = VeilMutedSilver,
                                    modifier = Modifier.size(36.dp),
                                )
                                Text(
                                    text = stringResource(
                                        if (kind == WallpaperCollectionKind.PHOTOS) {
                                            R.string.wallpaper_collection_empty_photos
                                        } else {
                                            R.string.wallpaper_collection_empty_videos
                                        },
                                    ),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = VeilSilver,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = stringResource(R.string.wallpaper_collection_empty_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VeilMutedSilver,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    } else {
                        val safeActiveIdx = ((activeIndex % itemPaths.size) + itemPaths.size) % itemPaths.size
                        val partition = remember(itemPaths, brightnessScores, sliderDayPercent) {
                            WallpaperShuffleResolver.partitionByBrightness(
                                paths = itemPaths,
                                brightnessScores = brightnessScores,
                                daySplitPercent = sliderDayPercent,
                            )
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 100.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .testTag("collection_manager_grid"),
                        ) {
                            if (partition.dayIndices.isNotEmpty()) {
                                item(
                                    key = "section_header_day",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    CollectionSectionHeader(
                                        isDay = true,
                                        count = partition.dayIndices.size,
                                        onSurfaceColor = onSurfaceColor,
                                    )
                                }
                                items(
                                    items = partition.dayIndices,
                                    key = { originalIndex -> "${originalIndex}_${itemPaths[originalIndex]}" },
                                ) { originalIndex ->
                                    val path = itemPaths[originalIndex]
                                    val itemName = itemNames.getOrNull(originalIndex)?.takeIf { it.isNotBlank() }
                                        ?: path.substringAfterLast('/')
                                    val isCurrentItem = isCollectionActive && originalIndex == safeActiveIdx
                                    val score = brightnessScores[path] ?: WallpaperShuffleResolver.DEFAULT_BRIGHTNESS_SCORE
                                    CollectionThumbnailTile(
                                        kind = kind,
                                        mediaPath = path,
                                        displayName = itemName,
                                        brightnessScore = score,
                                        isDaySection = true,
                                        isActive = isCurrentItem,
                                        isPinned = !isSolarShuffle,
                                        accentColor = accentColor,
                                        enabled = !isBusy,
                                        index = originalIndex,
                                        onSelect = { onSelectItem(originalIndex) },
                                        onRemove = { onRemoveItem(originalIndex) },
                                    )
                                }
                            }

                            if (partition.nightIndices.isNotEmpty()) {
                                item(
                                    key = "section_header_night",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    CollectionSectionHeader(
                                        isDay = false,
                                        count = partition.nightIndices.size,
                                        onSurfaceColor = onSurfaceColor,
                                        modifier = Modifier.padding(top = 6.dp),
                                    )
                                }
                                items(
                                    items = partition.nightIndices,
                                    key = { originalIndex -> "${originalIndex}_${itemPaths[originalIndex]}" },
                                ) { originalIndex ->
                                    val path = itemPaths[originalIndex]
                                    val itemName = itemNames.getOrNull(originalIndex)?.takeIf { it.isNotBlank() }
                                        ?: path.substringAfterLast('/')
                                    val isCurrentItem = isCollectionActive && originalIndex == safeActiveIdx
                                    val score = brightnessScores[path] ?: WallpaperShuffleResolver.DEFAULT_BRIGHTNESS_SCORE
                                    CollectionThumbnailTile(
                                        kind = kind,
                                        mediaPath = path,
                                        displayName = itemName,
                                        brightnessScore = score,
                                        isDaySection = false,
                                        isActive = isCurrentItem,
                                        isPinned = !isSolarShuffle,
                                        accentColor = accentColor,
                                        enabled = !isBusy,
                                        index = originalIndex,
                                        onSelect = { onSelectItem(originalIndex) },
                                        onRemove = { onRemoveItem(originalIndex) },
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Footer: Add More + Done
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Button(
                            onClick = onAddMore,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = Color(0xFF06131A),
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("collection_manager_add_more_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.wallpaper_collection_add_more),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                            )
                        }

                        OutlinedButton(
                            onClick = onDismiss,
                            border = BorderStroke(1.dp, VeilHairlineStrong),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("collection_manager_done_btn"),
                        ) {
                            Text(
                                text = stringResource(R.string.wallpaper_collection_done),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = VeilSilver,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CollectionSectionHeader(
    isDay: Boolean,
    count: Int,
    onSurfaceColor: Color,
    modifier: Modifier = Modifier,
) {
    val badgeTint = if (isDay) DaySectionAmber else NightSectionIndigo
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .testTag(if (isDay) "collection_section_header_day" else "collection_section_header_night"),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(badgeTint.copy(alpha = 0.16f)),
        ) {
            Icon(
                imageVector = if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay,
                contentDescription = null,
                tint = badgeTint,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            text = stringResource(
                if (isDay) {
                    R.string.wallpaper_collection_section_day
                } else {
                    R.string.wallpaper_collection_section_night
                },
                count,
            ),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = onSurfaceColor,
            maxLines = 1,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(VeilHairline),
        )
    }
}

@Composable
private fun CollectionThumbnailTile(
    kind: WallpaperCollectionKind,
    mediaPath: String,
    displayName: String,
    brightnessScore: Float,
    isDaySection: Boolean,
    isActive: Boolean,
    isPinned: Boolean,
    accentColor: Color,
    enabled: Boolean,
    index: Int,
    onSelect: () -> Unit,
    onRemove: () -> Unit,
) {
    var thumbnail by remember(mediaPath, kind) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(mediaPath, kind) {
        thumbnail = withContext(Dispatchers.IO) {
            if (kind == WallpaperCollectionKind.PHOTOS) {
                WallpaperMediaManager.decodeScaledBitmapFromFile(mediaPath, 280)
            } else {
                WallpaperMediaManager.decodeVideoThumbnail(mediaPath, 280)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(9f / 14f)
            .clip(GridTileShape)
            .background(Color(0xFF0A0F1B))
            .border(
                width = if (isActive) 2.dp else 1.dp,
                color = if (isActive) accentColor else VeilHairline,
                shape = GridTileShape,
            )
            .clickable(enabled = enabled, onClick = onSelect)
            .testTag("collection_item_tile_$index"),
    ) {
        val bmp = thumbnail
        if (bmp != null && !bmp.isRecycled) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize(),
            ) {
                Icon(
                    imageVector = if (kind == WallpaperCollectionKind.PHOTOS) {
                        Icons.Outlined.PhotoLibrary
                    } else {
                        Icons.Outlined.VideoLibrary
                    },
                    contentDescription = null,
                    tint = VeilMutedSilver.copy(alpha = 0.5f),
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        // Bottom scrim for readable metadata
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(44.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                    ),
                ),
        )

        // Video indicator on top-left for videos
        if (kind == WallpaperCollectionKind.VIDEOS) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.62f)),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        // Delete ("X") badge on top-right with 48dp minimum touch target
        Box(
            contentAlignment = Alignment.TopEnd,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .minimumInteractiveComponentSize()
                .clickable(enabled = enabled, onClick = onRemove)
                .padding(5.dp)
                .testTag("collection_item_delete_$index"),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.wallpaper_collection_remove_item_cd),
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        // Bottom active pill and compact brightness percentage badge
        val brightnessPercent = (brightnessScore.coerceIn(0f, 1f) * 100f).roundToInt().coerceIn(0, 100)
        val brightnessTint = if (isDaySection) DaySectionAmber else NightSectionIndigo
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
        ) {
            if (isActive) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accentColor.copy(alpha = 0.90f),
                ) {
                    Text(
                        text = stringResource(
                            if (isPinned) {
                                R.string.wallpaper_collection_pinned_badge
                            } else {
                                R.string.wallpaper_collection_active_badge
                            },
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Color(0xFF06131A),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.64f),
                border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.18f)),
                modifier = Modifier.testTag("collection_item_brightness_$index"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Icon(
                        imageVector = if (isDaySection) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay,
                        contentDescription = null,
                        tint = brightnessTint,
                        modifier = Modifier.size(10.dp),
                    )
                    Text(
                        text = stringResource(
                            R.string.wallpaper_collection_brightness_badge,
                            brightnessPercent,
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = Color.White.copy(alpha = 0.94f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
internal fun DeleteAllCollectionConfirmDialog(
    kind: WallpaperCollectionKind,
    itemCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val activeTheme = LocalVeilTheme.current
    val surfaceColor = Color(activeTheme.surfaceBaseArgb.toInt()).copy(alpha = 0.98f)
    val onSurfaceColor = Color(activeTheme.onSurfaceArgb.toInt()).copy(alpha = 1f)
    val onSurfaceMuted = Color(activeTheme.onSurfaceMutedArgb.toInt()).copy(alpha = 1f)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = surfaceColor,
        titleContentColor = onSurfaceColor,
        textContentColor = onSurfaceMuted,
        icon = {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = null,
                tint = DestructiveRed,
                modifier = Modifier.size(26.dp),
            )
        },
        title = {
            Text(
                text = stringResource(
                    if (kind == WallpaperCollectionKind.PHOTOS) {
                        R.string.wallpaper_delete_all_photos_title
                    } else {
                        R.string.wallpaper_delete_all_videos_title
                    },
                ),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
        },
        text = {
            Text(
                text = stringResource(
                    if (kind == WallpaperCollectionKind.PHOTOS) {
                        R.string.wallpaper_delete_all_photos_body
                    } else {
                        R.string.wallpaper_delete_all_videos_body
                    },
                    itemCount,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = DestructiveRed,
                    contentColor = Color(0xFF1A0707),
                ),
                modifier = Modifier.testTag("delete_all_confirm_btn"),
            ) {
                Text(
                    text = stringResource(R.string.wallpaper_delete_all_confirm),
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("delete_all_cancel_btn"),
            ) {
                Text(
                    text = stringResource(R.string.wallpaper_delete_all_cancel),
                    color = VeilSilver,
                )
            }
        },
    )
}

@Composable
internal fun formatCollectionCount(
    kind: WallpaperCollectionKind,
    count: Int,
): String = when (kind) {
    WallpaperCollectionKind.PHOTOS -> when (count) {
        0 -> stringResource(R.string.wallpaper_count_photos_zero)
        1 -> stringResource(R.string.wallpaper_count_photos_one)
        else -> stringResource(R.string.wallpaper_count_photos_many, count)
    }
    WallpaperCollectionKind.VIDEOS -> when (count) {
        0 -> stringResource(R.string.wallpaper_count_videos_zero)
        1 -> stringResource(R.string.wallpaper_count_videos_one)
        else -> stringResource(R.string.wallpaper_count_videos_many, count)
    }
}
