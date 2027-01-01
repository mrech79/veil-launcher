package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FolderPopupDefaults
import com.example.ui.theme.AMBIENT_WIDGET_TEXT_OPACITY_DEFAULT
import com.example.ui.theme.AMBIENT_WIDGET_TEXT_OPACITY_MAX
import com.example.ui.theme.AMBIENT_WIDGET_TEXT_OPACITY_MIN
import com.example.ui.theme.GLOBAL_FONT_SCALE_DEFAULT
import com.example.ui.theme.GLOBAL_FONT_SCALE_MAX
import com.example.ui.theme.GLOBAL_FONT_SCALE_MIN
import com.example.ui.theme.GlobalFontFamilyId
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilMasterThemeEdits
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilStepperControl
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.VeilSwitch
import com.example.ui.theme.VeilThemePolarity
import com.example.ui.theme.VeilThemeSpec
import com.example.ui.theme.resolveGlobalFontFamily
import kotlin.math.roundToInt

/**
 * Tab 2: Customize — Global Typography (Font Family, Font Size stepper)
 * and Master Properties (Polarity pills, Global Surface Opacity, and Motion Feel / Haptics).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VeilCustomizeTab(
    activeTheme: VeilThemeSpec,
    masterEdits: VeilMasterThemeEdits?,
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
    onUpdateMasterEdits: (VeilMasterThemeEdits?) -> Unit,
    globalFontFamily: String = GlobalFontFamilyId.GOOGLE_SANS,
    globalFontScale: Float = GLOBAL_FONT_SCALE_DEFAULT,
    globalSurfaceOpacity: Float = FolderPopupDefaults.DEFAULT_OPACITY,
    useAmbientWidgetText: Boolean = false,
    ambientWidgetTextOpacity: Float = AMBIENT_WIDGET_TEXT_OPACITY_DEFAULT,
    useAmbientOrbSmoke: Boolean = false,
    onSetGlobalFontFamily: (String) -> Unit = {},
    onSetGlobalFontScale: (Float) -> Unit = {},
    onSetGlobalSurfaceOpacity: (Float) -> Unit = {},
    onSetUseAmbientWidgetText: (Boolean) -> Unit = {},
    onSetAmbientWidgetTextOpacity: (Float) -> Unit = {},
    onSetUseAmbientOrbSmoke: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val currentEdits = masterEdits ?: VeilMasterThemeEdits()
    val currentFontScale = globalFontScale.coerceIn(GLOBAL_FONT_SCALE_MIN, GLOBAL_FONT_SCALE_MAX)
    val currentFontScalePercent = (currentFontScale * 100f).roundToInt()
    val minFontScalePercent = (GLOBAL_FONT_SCALE_MIN * 100f).roundToInt()
    val maxFontScalePercent = (GLOBAL_FONT_SCALE_MAX * 100f).roundToInt()
    val currentSurfaceOpacityPercent = (
        globalSurfaceOpacity.coerceIn(FolderPopupDefaults.MIN_OPACITY, FolderPopupDefaults.MAX_OPACITY) * 100f
        ).roundToInt()
    val minSurfaceOpacityPercent = (FolderPopupDefaults.MIN_OPACITY * 100f).roundToInt()
    val maxSurfaceOpacityPercent = (FolderPopupDefaults.MAX_OPACITY * 100f).roundToInt()

    val currentPolarity = masterEdits?.polarity ?: activeTheme.polarity
    val currentHapticsEnabled = masterEdits?.hapticsEnabled ?: activeTheme.motion.hapticsEnabled
    val primaryAccent = Color(activeTheme.primaryAccentArgb.toInt()).copy(alpha = 1f)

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

            val fontSizeTitle = stringResource(R.string.theme_global_font_size_title)
            Text(
                text = fontSizeTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor,
            )
            Spacer(modifier = Modifier.height(8.dp))
            VeilStepperControl(
                valueLabel = "$currentFontScalePercent%",
                onDecrement = {
                    val nextPercent = (currentFontScalePercent - 5).coerceIn(minFontScalePercent, maxFontScalePercent)
                    onSetGlobalFontScale(nextPercent / 100f)
                },
                onIncrement = {
                    val nextPercent = (currentFontScalePercent + 5).coerceIn(minFontScalePercent, maxFontScalePercent)
                    onSetGlobalFontScale(nextPercent / 100f)
                },
                canDecrement = currentFontScalePercent > minFontScalePercent,
                canIncrement = currentFontScalePercent < maxFontScalePercent,
                decrementContentDescription = stringResource(R.string.cd_stepper_decrease, fontSizeTitle),
                incrementContentDescription = stringResource(R.string.cd_stepper_increase, fontSizeTitle),
                accentColor = primaryAccent,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
                decrementTestTag = "global_font_size_decrease",
                incrementTestTag = "global_font_size_increase",
                valueTestTag = "global_font_size_value",
                modifier = Modifier.testTag("global_font_size_stepper"),
            )

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = contentColor.copy(alpha = 0.14f))
            Spacer(modifier = Modifier.height(12.dp))

            val clampedAmbientOpacity = ambientWidgetTextOpacity.coerceIn(
                AMBIENT_WIDGET_TEXT_OPACITY_MIN,
                AMBIENT_WIDGET_TEXT_OPACITY_MAX,
            )
            val ambientOpacityPercent = (clampedAmbientOpacity * 100f).roundToInt()

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.theme_ambient_widget_text_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor,
                    )
                    Text(
                        text = stringResource(R.string.theme_ambient_widget_text_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor,
                    )
                }
                VeilSwitch(
                    checked = useAmbientWidgetText,
                    onCheckedChange = onSetUseAmbientWidgetText,
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isAdaptiveNightActive,
                    modifier = Modifier.testTag("ambient_widget_text_switch"),
                )
            }

            AnimatedVisibility(visible = useAmbientWidgetText) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.theme_ambient_widget_text_opacity_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = contentColor,
                        )
                        Text(
                            text = stringResource(
                                R.string.theme_ambient_widget_text_opacity_percent,
                                ambientOpacityPercent,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = primaryAccent,
                            modifier = Modifier.testTag("ambient_widget_text_opacity_value"),
                        )
                    }
                    Slider(
                        value = clampedAmbientOpacity,
                        onValueChange = { next ->
                            onSetAmbientWidgetTextOpacity(
                                next.coerceIn(
                                    AMBIENT_WIDGET_TEXT_OPACITY_MIN,
                                    AMBIENT_WIDGET_TEXT_OPACITY_MAX,
                                ),
                            )
                        },
                        valueRange = AMBIENT_WIDGET_TEXT_OPACITY_MIN..AMBIENT_WIDGET_TEXT_OPACITY_MAX,
                        colors = SliderDefaults.colors(
                            thumbColor = primaryAccent,
                            activeTrackColor = primaryAccent,
                            inactiveTrackColor = contentColor.copy(alpha = 0.26f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ambient_widget_text_opacity_slider"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = contentColor.copy(alpha = 0.14f))
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.theme_ambient_orb_smoke_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor,
                    )
                    Text(
                        text = stringResource(R.string.theme_ambient_orb_smoke_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor,
                    )
                }
                VeilSwitch(
                    checked = useAmbientOrbSmoke,
                    onCheckedChange = onSetUseAmbientOrbSmoke,
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isAdaptiveNightActive,
                    modifier = Modifier.testTag("ambient_orb_smoke_switch"),
                )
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

            // Polarity Segmented Pills (Auto, Light, Dark)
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

            // Unified Global Surface Opacity stepper
            val surfaceOpacityTitle = stringResource(R.string.settings_folder_popup_opacity)
            Text(
                text = surfaceOpacityTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.theme_global_surface_opacity_desc),
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
            )
            Spacer(modifier = Modifier.height(8.dp))
            VeilStepperControl(
                valueLabel = "$currentSurfaceOpacityPercent%",
                onDecrement = {
                    val nextPercent = (currentSurfaceOpacityPercent - 5)
                        .coerceIn(minSurfaceOpacityPercent, maxSurfaceOpacityPercent)
                    onSetGlobalSurfaceOpacity(nextPercent / 100f)
                },
                onIncrement = {
                    val nextPercent = (currentSurfaceOpacityPercent + 5)
                        .coerceIn(minSurfaceOpacityPercent, maxSurfaceOpacityPercent)
                    onSetGlobalSurfaceOpacity(nextPercent / 100f)
                },
                canDecrement = currentSurfaceOpacityPercent > minSurfaceOpacityPercent,
                canIncrement = currentSurfaceOpacityPercent < maxSurfaceOpacityPercent,
                decrementContentDescription = stringResource(R.string.cd_stepper_decrease, surfaceOpacityTitle),
                incrementContentDescription = stringResource(R.string.cd_stepper_increase, surfaceOpacityTitle),
                accentColor = primaryAccent,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
                decrementTestTag = "global_surface_opacity_decrease",
                incrementTestTag = "global_surface_opacity_increase",
                valueTestTag = "global_surface_opacity_value",
                modifier = Modifier.testTag("global_surface_opacity_stepper"),
            )

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = contentColor.copy(alpha = 0.14f))
            Spacer(modifier = Modifier.height(12.dp))

            // Motion Feel / Haptics VeilSwitch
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
    }
}
