package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.veilSurface

enum class WallpaperThemeHubTab {
    THEMES,
    CUSTOMIZE,
    WALLPAPER_CONTRAST,
}

/**
 * Top segmented pill tab bar animated with `theme.motion.snappy` for switching between
 * Themes, Customize, and Wallpaper & Contrast.
 */
@Composable
fun VeilHubSegmentedTabBar(
    selectedTab: WallpaperThemeHubTab,
    onSelectTab: (WallpaperThemeHubTab) -> Unit,
    modifier: Modifier = Modifier,
    wallpaperLuminance: Float = 0.25f,
    isAdaptiveNightActive: Boolean = false,
) {
    val theme = LocalVeilTheme.current
    val haptic = LocalHapticFeedback.current
    val primaryAccent = Color(theme.primaryAccentArgb.toInt()).copy(alpha = 1f)
    val onSurface = Color(theme.onSurfaceArgb.toInt()).copy(alpha = 1f)
    val onSurfaceMuted = Color(theme.onSurfaceMutedArgb.toInt()).copy(alpha = 1f)

    val tabs = remember {
        listOf(
            Triple(WallpaperThemeHubTab.THEMES, R.string.theme_hub_tab_themes, "theme_hub_tab_themes"),
            Triple(WallpaperThemeHubTab.CUSTOMIZE, R.string.theme_hub_tab_customize, "theme_hub_tab_customize"),
            Triple(
                WallpaperThemeHubTab.WALLPAPER_CONTRAST,
                R.string.theme_hub_tab_wallpaper_contrast,
                "theme_hub_tab_wallpaper_contrast",
            ),
        )
    }
    val selectedIndex = tabs.indexOfFirst { it.first == selectedTab }.coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .veilSurface(
                tier = VeilSurfaceTier.SUBTLE,
                shape = CircleShape,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
            )
            .padding(4.dp)
            .testTag("theme_hub_segmented_tab_bar"),
    ) {
        val segmentWidth = maxWidth / tabs.size
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = theme.motion.snappy.toAnimationSpec(),
            label = "theme_hub_tab_indicator",
        )

        // Sliding pill selection indicator
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(primaryAccent.copy(alpha = 0.24f), CircleShape)
                .border(1.dp, primaryAccent.copy(alpha = 0.72f), CircleShape),
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { (tab, labelRes, tag) ->
                val isSelected = tab == selectedTab
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .semantics { selected = isSelected }
                        .clickable(role = Role.Tab) {
                            if (theme.motion.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onSelectTab(tab)
                        }
                        .padding(horizontal = 6.dp)
                        .testTag(tag),
                ) {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (isSelected) onSurface else onSurfaceMuted,
                        softWrap = true,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
