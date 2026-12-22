package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.GLOBAL_FONT_SCALE_DEFAULT
import com.example.ui.theme.GLOBAL_FONT_SCALE_MAX
import com.example.ui.theme.GLOBAL_FONT_SCALE_MIN
import com.example.ui.theme.GLOBAL_FONT_WEIGHT_BOLD
import com.example.ui.theme.GLOBAL_FONT_WEIGHT_DEFAULT
import com.example.ui.theme.GLOBAL_FONT_WEIGHT_MEDIUM
import com.example.ui.theme.GLOBAL_FONT_WEIGHT_NORMAL
import com.example.ui.theme.GLOBAL_FONT_WEIGHT_SEMIBOLD
import com.example.ui.theme.GlobalFontFamilyId
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilComponentOverride
import com.example.ui.theme.VeilMasterThemeEdits
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSlider
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.VeilSwitch
import com.example.ui.theme.VeilThemePolarity
import com.example.ui.theme.VeilThemePresets
import com.example.ui.theme.VeilThemeSpec
import com.example.ui.theme.globalFontWeightFromStepIndex
import com.example.ui.theme.globalFontWeightLabel
import com.example.ui.theme.globalFontWeightStepIndex
import com.example.ui.theme.normalizeGlobalFontWeightValue
import com.example.ui.theme.resolveGlobalFontFamily
import kotlin.math.roundToInt

private data class AccentSwatchOption(
    val label: String,
    val argb: Long,
)

private val MasterAccentSwatches = listOf(
    AccentSwatchOption("Ice Cyan", 0xFF7FD8FFL),
    AccentSwatchOption("Aurora Mint", 0xFF56F0C8L),
    AccentSwatchOption("Solar Amber", 0xFFF4B961L),
    AccentSwatchOption("Coral Rose", 0xFFFF7B9CL),
    AccentSwatchOption("Lavender Mist", 0xFFB89CFFL),
    AccentSwatchOption("Sky Cobalt", 0xFF5FA8FFL),
    AccentSwatchOption("Emerald Glass", 0xFF52E094L),
    AccentSwatchOption("Silver Pearl", 0xFFE6EEF8L),
)

private data class ComponentOverrideRowMeta(
    val key: String,
    val titleResId: Int,
    val tier: VeilSurfaceTier,
)

private val ComponentOverrideRows = listOf(
    ComponentOverrideRowMeta(VeilComponentKeys.FOLDERS, R.string.theme_component_folders, VeilSurfaceTier.ELEVATED),
    ComponentOverrideRowMeta(VeilComponentKeys.EDGE_DRAWER, R.string.theme_component_edge_drawer, VeilSurfaceTier.SUBTLE),
    ComponentOverrideRowMeta(VeilComponentKeys.HEALTH_BAR, R.string.theme_component_health_bar, VeilSurfaceTier.SUBTLE),
    ComponentOverrideRowMeta(VeilComponentKeys.ALL_APPS, R.string.theme_component_all_apps, VeilSurfaceTier.ELEVATED),
    ComponentOverrideRowMeta(VeilComponentKeys.CLOCK_WIDGETS, R.string.theme_component_clock_widgets, VeilSurfaceTier.ELEVATED),
    ComponentOverrideRowMeta(VeilComponentKeys.RADIAL_FAN, R.string.theme_component_radial_fan, VeilSurfaceTier.OVERLAY),
    ComponentOverrideRowMeta(VeilComponentKeys.NOTIFICATIONS, R.string.theme_component_notifications, VeilSurfaceTier.OVERLAY),
)

/**
 * Tab 2: Customize — Master theme controls (Accent swatch picker, Polarity pills, Surface Opacity,
 * Blur Intensity, Corner Rounding, Flip-Clock Widgets Inherit Theme, Motion Feel / Haptics)
 * plus a collapsible Component Overrides section collapsed by default.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VeilCustomizeTab(
    activeTheme: VeilThemeSpec,
    masterEdits: VeilMasterThemeEdits?,
    componentOverrides: Map<String, VeilComponentOverride>,
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
    onUpdateMasterEdits: (VeilMasterThemeEdits?) -> Unit,
    onSetComponentOverride: (String, VeilComponentOverride?) -> Unit,
    globalFontFamily: String = GlobalFontFamilyId.GOOGLE_SANS,
    globalFontScale: Float = GLOBAL_FONT_SCALE_DEFAULT,
    globalFontWeight: Int = GLOBAL_FONT_WEIGHT_DEFAULT,
    onSetGlobalFontFamily: (String) -> Unit = {},
    onSetGlobalFontScale: (Float) -> Unit = {},
    onSetGlobalFontWeight: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val currentEdits = masterEdits ?: VeilMasterThemeEdits()
    val elevatedTier = activeTheme.surfaceTiers[VeilSurfaceTier.ELEVATED]
        ?: VeilThemePresets.defaultTheme.surfaceTiers.getValue(VeilSurfaceTier.ELEVATED)
    val overlayTier = activeTheme.surfaceTiers[VeilSurfaceTier.OVERLAY]
        ?: VeilThemePresets.defaultTheme.surfaceTiers.getValue(VeilSurfaceTier.OVERLAY)

    val currentOpacity = (masterEdits?.surfaceOpacity ?: elevatedTier.opacity).coerceIn(0.10f, 0.90f)
    val currentBlurDp = (masterEdits?.blurIntensityDp ?: overlayTier.blurRadiusDp).coerceIn(0f, 28f)
    val currentCornerDp = (masterEdits?.cornerRoundingDp ?: activeTheme.shape.mediumCornerDp).coerceIn(4f, 32f)
    val currentFontScale = globalFontScale.coerceIn(GLOBAL_FONT_SCALE_MIN, GLOBAL_FONT_SCALE_MAX)
    val currentFontWeightStep = globalFontWeightStepIndex(globalFontWeight).toFloat()
    var localOpacity by remember { mutableFloatStateOf(currentOpacity) }
    var localBlurDp by remember { mutableFloatStateOf(currentBlurDp) }
    var localCornerDp by remember { mutableFloatStateOf(currentCornerDp) }
    var localFontScale by remember { mutableFloatStateOf(currentFontScale) }
    var localFontWeightStep by remember { mutableFloatStateOf(currentFontWeightStep) }
    LaunchedEffect(currentOpacity) { localOpacity = currentOpacity }
    LaunchedEffect(currentBlurDp) { localBlurDp = currentBlurDp }
    LaunchedEffect(currentCornerDp) { localCornerDp = currentCornerDp }
    LaunchedEffect(currentFontScale) { localFontScale = currentFontScale }
    LaunchedEffect(currentFontWeightStep) { localFontWeightStep = currentFontWeightStep }

    val currentPolarity = masterEdits?.polarity ?: activeTheme.polarity
    val currentWidgetsInherit = masterEdits?.widgetsInheritTheme ?: activeTheme.widgetsInheritTheme
    val currentHapticsEnabled = masterEdits?.hapticsEnabled ?: activeTheme.motion.hapticsEnabled
    val primaryAccent = Color(activeTheme.primaryAccentArgb.toInt()).copy(alpha = 1f)

    // Collapsed by default so the screen stays uncluttered
    var overridesExpanded by rememberSaveable { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (overridesExpanded) 180f else 0f,
        animationSpec = activeTheme.motion.snappy.toAnimationSpec(),
        label = "component_overrides_chevron",
    )
    val activeOverrideCount = remember(componentOverrides) {
        ComponentOverrideRows.count { meta ->
            val ov = componentOverrides[meta.key]
            ov != null && (!ov.inheritMasterTheme || ov.hasAnyOverride)
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 12.dp)
            .testTag("theme_hub_customize_tab_content"),
    ) {
        // Global Typography Card (Single Source of Truth across launcher, dialogs, readouts & widgets)
        VeilCard(
            tier = VeilSurfaceTier.ELEVATED,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("theme_customize_typography_card"),
        ) {
            val contentColor = LocalContentColor.current
            val mutedColor = contentColor.copy(alpha = 0.72f)

            Text(
                text = stringResource(R.string.theme_global_font_section),
                style = MaterialTheme.typography.titleSmall,
                color = contentColor,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.theme_global_font_desc),
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
            )

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("global_font_family_selector"),
            ) {
                GlobalFontFamilyId.allNames.forEach { fontName ->
                    val isSelected = fontName == globalFontFamily
                    val previewFamily = remember(fontName) { resolveGlobalFontFamily(fontName) }
                    val chipTag = "global_font_chip_${fontName.lowercase().replace(" ", "_")}"
                    VeilPillButton(
                        onClick = { onSetGlobalFontFamily(fontName) },
                        selected = isSelected,
                        tier = VeilSurfaceTier.SUBTLE,
                        wallpaperLuminance = wallpaperLuminance,
                        isAdaptiveNightActive = isAdaptiveNightActive,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.testTag(chipTag),
                    ) {
                        Text(
                            text = fontName,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = previewFamily,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = contentColor.copy(alpha = 0.14f))
            Spacer(modifier = Modifier.height(10.dp))

            LabeledVeilSlider(
                title = stringResource(R.string.theme_global_font_size_title),
                valueLabel = "${(localFontScale * 100f).roundToInt()}%",
                value = localFontScale,
                valueRange = GLOBAL_FONT_SCALE_MIN..GLOBAL_FONT_SCALE_MAX,
                accentColor = primaryAccent,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
                onValueChange = { next ->
                    val snapped = ((next.coerceIn(GLOBAL_FONT_SCALE_MIN, GLOBAL_FONT_SCALE_MAX) * 20f).roundToInt() / 20f)
                        .coerceIn(GLOBAL_FONT_SCALE_MIN, GLOBAL_FONT_SCALE_MAX)
                    localFontScale = snapped
                    onSetGlobalFontScale(snapped)
                },
                onValueChangeFinished = {
                    onSetGlobalFontScale(localFontScale)
                },
                sliderTestTag = "global_font_size_slider",
            )
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "75%",
                    style = MaterialTheme.typography.labelSmall,
                    color = mutedColor,
                )
                Text(
                    text = "100%",
                    style = MaterialTheme.typography.labelSmall,
                    color = mutedColor,
                )
                Text(
                    text = "135%",
                    style = MaterialTheme.typography.labelSmall,
                    color = mutedColor,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = contentColor.copy(alpha = 0.14f))
            Spacer(modifier = Modifier.height(10.dp))

            val activeWeightValue = globalFontWeightFromStepIndex(localFontWeightStep.roundToInt())
            val activeWeightLabel = "${globalFontWeightLabel(activeWeightValue)} (W$activeWeightValue)"
            LabeledVeilSlider(
                title = stringResource(R.string.theme_global_font_weight_title),
                valueLabel = activeWeightLabel,
                value = localFontWeightStep,
                valueRange = 0f..3f,
                steps = 2,
                accentColor = primaryAccent,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
                onValueChange = { next ->
                    val snappedIdx = next.roundToInt().coerceIn(0, 3)
                    localFontWeightStep = snappedIdx.toFloat()
                    onSetGlobalFontWeight(globalFontWeightFromStepIndex(snappedIdx))
                },
                onValueChangeFinished = {
                    val snappedIdx = localFontWeightStep.roundToInt().coerceIn(0, 3)
                    onSetGlobalFontWeight(globalFontWeightFromStepIndex(snappedIdx))
                },
                sliderTestTag = "global_font_weight_slider",
            )
            Text(
                text = stringResource(R.string.theme_global_font_weight_desc),
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val stepItems = listOf(
                    GLOBAL_FONT_WEIGHT_NORMAL to R.string.theme_global_font_weight_normal,
                    GLOBAL_FONT_WEIGHT_MEDIUM to R.string.theme_global_font_weight_medium,
                    GLOBAL_FONT_WEIGHT_SEMIBOLD to R.string.theme_global_font_weight_semibold,
                    GLOBAL_FONT_WEIGHT_BOLD to R.string.theme_global_font_weight_bold,
                )
                stepItems.forEachIndexed { idx, (weightVal, labelRes) ->
                    val isSelected = normalizeGlobalFontWeightValue(activeWeightValue) == weightVal
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) primaryAccent else mutedColor,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.RadioButton) {
                                localFontWeightStep = idx.toFloat()
                                onSetGlobalFontWeight(weightVal)
                            }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("global_font_weight_step_$weightVal"),
                    )
                }
            }
        }

        // Master Properties Card
        VeilCard(
            tier = VeilSurfaceTier.ELEVATED,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("theme_customize_master_card"),
        ) {
            val contentColor = LocalContentColor.current
            val mutedColor = contentColor.copy(alpha = 0.72f)

            Text(
                text = stringResource(R.string.theme_customize_master_section),
                style = MaterialTheme.typography.titleSmall,
                color = contentColor,
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 1. Primary Accent Color Swatch Picker
            Text(
                text = stringResource(R.string.theme_customize_accent_title),
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val isPresetDefaultAccent = masterEdits?.primaryAccentArgb == null
                VeilPillButton(
                    onClick = {
                        onUpdateMasterEdits(currentEdits.copy(primaryAccentArgb = null).takeIf { it.hasAnyEdit })
                    },
                    selected = isPresetDefaultAccent,
                    tier = VeilSurfaceTier.SUBTLE,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("theme_accent_swatch_preset"),
                ) {
                    Text(
                        text = stringResource(R.string.theme_customize_accent_preset),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }

                MasterAccentSwatches.forEachIndexed { idx, swatch ->
                    val isSelected = masterEdits?.primaryAccentArgb == swatch.argb
                    val swatchColor = Color(swatch.argb.toInt()).copy(alpha = 1f)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(swatchColor, CircleShape)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.45f),
                                shape = CircleShape,
                            )
                            .semantics {
                                contentDescription = swatch.label
                                selected = isSelected
                            }
                            .clickable(role = Role.RadioButton) {
                                onUpdateMasterEdits(currentEdits.copy(primaryAccentArgb = swatch.argb))
                            }
                            .testTag("theme_accent_swatch_$idx"),
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (swatchColor.luminance() > 0.55f) Color(0xFF09111B) else Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = contentColor.copy(alpha = 0.14f))
            Spacer(modifier = Modifier.height(14.dp))

            // 2. Polarity Segmented Pills (Auto, Light, Dark)
            Text(
                text = stringResource(R.string.theme_customize_polarity_title),
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val polarities = listOf(
                    Triple(VeilThemePolarity.AUTO, R.string.theme_customize_polarity_auto, "theme_polarity_auto"),
                    Triple(VeilThemePolarity.LIGHT, R.string.theme_customize_polarity_light, "theme_polarity_light"),
                    Triple(VeilThemePolarity.DARK, R.string.theme_customize_polarity_dark, "theme_polarity_dark"),
                )
                polarities.forEach { (polarity, labelRes, tag) ->
                    VeilPillButton(
                        onClick = {
                            onUpdateMasterEdits(currentEdits.copy(polarity = polarity))
                        },
                        selected = currentPolarity == polarity,
                        tier = VeilSurfaceTier.SUBTLE,
                        wallpaperLuminance = wallpaperLuminance,
                        isAdaptiveNightActive = isAdaptiveNightActive,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag(tag),
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = contentColor.copy(alpha = 0.14f))
            Spacer(modifier = Modifier.height(12.dp))

            // 3. Surface Opacity VeilSlider
            LabeledVeilSlider(
                title = stringResource(R.string.theme_customize_opacity_title),
                valueLabel = "${(localOpacity * 100f).roundToInt()}%",
                value = localOpacity,
                valueRange = 0.10f..0.90f,
                accentColor = primaryAccent,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
                onValueChange = { next -> localOpacity = next },
                onValueChangeFinished = {
                    onUpdateMasterEdits(currentEdits.copy(surfaceOpacity = localOpacity))
                },
                sliderTestTag = "theme_master_opacity_slider",
            )

            Spacer(modifier = Modifier.height(6.dp))

            // 4. Blur Intensity VeilSlider
            LabeledVeilSlider(
                title = stringResource(R.string.theme_customize_blur_title),
                valueLabel = "${localBlurDp.roundToInt()} dp",
                value = localBlurDp,
                valueRange = 0f..28f,
                accentColor = primaryAccent,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
                onValueChange = { next -> localBlurDp = next },
                onValueChangeFinished = {
                    onUpdateMasterEdits(currentEdits.copy(blurIntensityDp = localBlurDp))
                },
                sliderTestTag = "theme_master_blur_slider",
            )

            Spacer(modifier = Modifier.height(6.dp))

            // 5. Corner Rounding VeilSlider
            LabeledVeilSlider(
                title = stringResource(R.string.theme_customize_corners_title),
                valueLabel = "${localCornerDp.roundToInt()} dp",
                value = localCornerDp,
                valueRange = 4f..32f,
                accentColor = primaryAccent,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
                onValueChange = { next -> localCornerDp = next },
                onValueChangeFinished = {
                    onUpdateMasterEdits(currentEdits.copy(cornerRoundingDp = localCornerDp))
                },
                sliderTestTag = "theme_master_corners_slider",
            )

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = contentColor.copy(alpha = 0.14f))
            Spacer(modifier = Modifier.height(10.dp))

            // 6. Flip-Clock Widgets Inherit Theme VeilSwitch
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.theme_customize_widgets_inherit_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor,
                    )
                    Text(
                        text = stringResource(R.string.theme_customize_widgets_inherit_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor,
                    )
                }
                VeilSwitch(
                    checked = currentWidgetsInherit,
                    onCheckedChange = { checked ->
                        onUpdateMasterEdits(currentEdits.copy(widgetsInheritTheme = checked))
                    },
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isAdaptiveNightActive,
                    modifier = Modifier.testTag("theme_widgets_inherit_switch"),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 7. Motion Feel / Haptics VeilSwitch
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.theme_customize_haptics_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor,
                    )
                    Text(
                        text = stringResource(R.string.theme_customize_haptics_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor,
                    )
                }
                VeilSwitch(
                    checked = currentHapticsEnabled,
                    onCheckedChange = { checked ->
                        onUpdateMasterEdits(currentEdits.copy(hapticsEnabled = checked))
                    },
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isAdaptiveNightActive,
                    modifier = Modifier.testTag("theme_haptics_switch"),
                )
            }
        }

        // Expandable Component Overrides Section (Collapsed by Default)
        VeilCard(
            tier = VeilSurfaceTier.ELEVATED,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("theme_component_overrides_card"),
        ) {
            val contentColor = LocalContentColor.current
            val mutedColor = contentColor.copy(alpha = 0.72f)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { overridesExpanded = !overridesExpanded }
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("theme_component_overrides_header"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = null,
                    tint = primaryAccent,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.theme_customize_overrides_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = contentColor,
                    )
                    Text(
                        text = stringResource(R.string.theme_customize_overrides_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (activeOverrideCount > 0) {
                    Text(
                        text = stringResource(R.string.theme_customize_overrides_count, activeOverrideCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = primaryAccent,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(primaryAccent.copy(alpha = 0.18f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = mutedColor,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(chevronRotation),
                )
            }

            AnimatedVisibility(
                visible = overridesExpanded,
                enter = expandVertically(activeTheme.motion.fluid.toAnimationSpec()) + fadeIn(),
                exit = shrinkVertically(activeTheme.motion.fluid.toAnimationSpec()) + fadeOut(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                ) {
                    ComponentOverrideRows.forEachIndexed { index, meta ->
                        if (index > 0) {
                            HorizontalDivider(color = contentColor.copy(alpha = 0.12f))
                        }
                        ComponentOverrideRowItem(
                            meta = meta,
                            activeTheme = activeTheme,
                            override = componentOverrides[meta.key],
                            accentColor = primaryAccent,
                            wallpaperLuminance = wallpaperLuminance,
                            isAdaptiveNightActive = isAdaptiveNightActive,
                            onSetOverride = { next -> onSetComponentOverride(meta.key, next) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComponentOverrideRowItem(
    meta: ComponentOverrideRowMeta,
    activeTheme: VeilThemeSpec,
    override: VeilComponentOverride?,
    accentColor: Color,
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
    onSetOverride: (VeilComponentOverride?) -> Unit,
) {
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val baseTierSpec = activeTheme.surfaceTiers[meta.tier]
        ?: VeilThemePresets.defaultTheme.surfaceTiers.getValue(meta.tier)
    val isInheriting = override == null || (override.inheritMasterTheme && !override.hasAnyOverride)
    val overrideOpacity = (override?.opacity ?: baseTierSpec.opacity).coerceIn(0.08f, 0.95f)
    val overrideBlur = (override?.blurRadiusDp ?: baseTierSpec.blurRadiusDp).coerceIn(0f, 28f)
    var localOpacity by remember(meta.key) { mutableFloatStateOf(overrideOpacity) }
    var localBlur by remember(meta.key) { mutableFloatStateOf(overrideBlur) }
    LaunchedEffect(overrideOpacity) { localOpacity = overrideOpacity }
    LaunchedEffect(overrideBlur) { localBlur = overrideBlur }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("theme_override_row_${meta.key}"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(meta.titleResId),
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor,
                )
                Text(
                    text = stringResource(R.string.theme_customize_inherit_master),
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedColor,
                )
            }
            VeilSwitch(
                checked = isInheriting,
                onCheckedChange = { inherit ->
                    if (inherit) {
                        onSetOverride(null)
                    } else {
                        onSetOverride(
                            VeilComponentOverride(
                                opacity = baseTierSpec.opacity.coerceIn(0.08f, 0.95f),
                                blurRadiusDp = baseTierSpec.blurRadiusDp.coerceIn(0f, 28f),
                                inheritMasterTheme = false,
                            ),
                        )
                    }
                },
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
                modifier = Modifier.testTag("theme_override_inherit_switch_${meta.key}"),
            )
        }

        AnimatedVisibility(
            visible = !isInheriting,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            ) {
                LabeledVeilSlider(
                    title = stringResource(R.string.theme_customize_override_opacity),
                    valueLabel = "${(localOpacity * 100f).roundToInt()}%",
                    value = localOpacity,
                    valueRange = 0.08f..0.95f,
                    accentColor = accentColor,
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isAdaptiveNightActive,
                    onValueChange = { nextOpacity -> localOpacity = nextOpacity },
                    onValueChangeFinished = {
                        onSetOverride(
                            (override ?: VeilComponentOverride(inheritMasterTheme = false)).copy(
                                opacity = localOpacity,
                                blurRadiusDp = localBlur,
                                inheritMasterTheme = false,
                            ),
                        )
                    },
                    sliderTestTag = "theme_override_opacity_slider_${meta.key}",
                )

                LabeledVeilSlider(
                    title = stringResource(R.string.theme_customize_override_blur),
                    valueLabel = "${localBlur.roundToInt()} dp",
                    value = localBlur,
                    valueRange = 0f..28f,
                    accentColor = accentColor,
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isAdaptiveNightActive,
                    onValueChange = { nextBlur -> localBlur = nextBlur },
                    onValueChangeFinished = {
                        onSetOverride(
                            (override ?: VeilComponentOverride(inheritMasterTheme = false)).copy(
                                opacity = localOpacity,
                                blurRadiusDp = localBlur,
                                inheritMasterTheme = false,
                            ),
                        )
                    },
                    sliderTestTag = "theme_override_blur_slider_${meta.key}",
                )

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    VeilPillButton(
                        onClick = { onSetOverride(null) },
                        tier = VeilSurfaceTier.SUBTLE,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("theme_override_reset_btn_${meta.key}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = stringResource(R.string.theme_customize_override_reset),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LabeledVeilSlider(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null,
    sliderTestTag: String,
    steps: Int = 0,
) {
    val contentColor = LocalContentColor.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor,
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                color = accentColor,
            )
        }
        VeilSlider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            steps = steps,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            modifier = Modifier.testTag(sliderTestTag),
        )
    }
}
