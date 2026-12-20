package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.model.ClockWidgetDefaults
import com.example.model.WeatherState
import com.example.model.WeatherWidgetBackgroundMode
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilCardGlass
import com.example.ui.theme.VeilDarkGlassDeep
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilSlider
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.veilSurface
import kotlin.math.roundToInt

@Composable
fun WeatherBackgroundStyleSelector(
    selectedMode: String,
    onSelectMode: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = LocalVeilAccent.current
    val options = listOf(
        Triple(
            WeatherWidgetBackgroundMode.GLASS,
            stringResource(R.string.weather_widget_bg_glass),
            Icons.Outlined.Layers,
        ),
        Triple(
            WeatherWidgetBackgroundMode.TRANSPARENT,
            stringResource(R.string.weather_widget_bg_transparent),
            Icons.Outlined.Wallpaper,
        ),
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.weather_widget_bg_style_label),
            style = MaterialTheme.typography.bodyLarge,
            color = VeilSilver,
        )
        Text(
            text = stringResource(R.string.weather_widget_bg_style_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = VeilMutedSilver,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            options.forEach { (mode, label, icon) ->
                val selected = selectedMode == mode
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) accentColor.copy(alpha = 0.20f) else VeilCardGlass,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) accentColor else VeilHairlineStrong,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectMode(mode) }
                        .testTag("weather_widget_bg_mode_$mode"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) accentColor else VeilMutedSilver,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) accentColor else VeilSilver,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WeatherWidgetSettingsDialog(
    visible: Boolean,
    backgroundMode: String,
    glassOpacity: Float,
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    dateText: String,
    primaryFont: FontFamily,
    secondaryFont: FontFamily,
    onSelectBackgroundMode: (String) -> Unit,
    onSetGlassOpacity: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    val veilTheme = LocalVeilTheme.current

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = veilTheme.motion.settle.toAnimationSpec()),
        exit = fadeOut(animationSpec = veilTheme.motion.snappy.toAnimationSpec()),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(40f),
    ) {
        BackHandler(enabled = visible) {
            onDismiss()
        }

        val dialogShape = RoundedCornerShape(veilTheme.shape.largeCornerDp.dp)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .statusBarsPadding()
                .navigationBarsPadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.93f)
                    .heightIn(max = 720.dp)
                    .veilSurface(
                        tier = VeilSurfaceTier.OVERLAY,
                        shape = dialogShape,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .testTag("weather_widget_settings_dialog"),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WbSunny,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.weather_widget_settings_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = VeilSilver,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("weather_widget_settings_close_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.picker_done),
                                    tint = VeilMutedSilver,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Live preview over subtle wallpaper-style backdrop
                        val previewBrush = Brush.linearGradient(
                            colors = listOf(VeilDarkGlassDeep, accentColor.copy(alpha = 0.28f)),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(previewBrush)
                                .padding(10.dp),
                        ) {
                            WeatherAndFourDayForecastWidget(
                                weatherState = weatherState,
                                useFahrenheit = useFahrenheit,
                                dateText = dateText,
                                primaryFont = primaryFont,
                                secondaryFont = secondaryFont,
                                scale = 0.84f,
                                glassOpacity = glassOpacity,
                                backgroundMode = backgroundMode,
                                compact = false,
                                onRequestWeatherPermission = {},
                                onOpenWeatherApp = {},
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        WeatherBackgroundStyleSelector(
                            selectedMode = backgroundMode,
                            onSelectMode = onSelectBackgroundMode,
                        )

                        AnimatedVisibility(
                            visible = backgroundMode == WeatherWidgetBackgroundMode.GLASS,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            val clampedGlassOpacity = glassOpacity.coerceIn(
                                ClockWidgetDefaults.MIN_GLASS_OPACITY,
                                ClockWidgetDefaults.MAX_GLASS_OPACITY,
                            )
                            val opacityPercent = (clampedGlassOpacity * 100f).roundToInt()
                            Column(modifier = Modifier.fillMaxWidth()) {
                                HorizontalDivider(
                                    color = VeilHairline,
                                    modifier = Modifier.padding(vertical = 14.dp),
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.clock_setting_glass_opacity),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = VeilSilver,
                                        )
                                        Text(
                                            text = stringResource(R.string.weather_widget_glass_opacity_desc),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = VeilMutedSilver,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "$opacityPercent%",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = accentColor,
                                        modifier = Modifier.testTag("weather_widget_glass_opacity_value"),
                                    )
                                }
                                VeilSlider(
                                    value = clampedGlassOpacity,
                                    onValueChange = { raw ->
                                        val snapped = ((raw.coerceIn(0f, 1f) * 20f).roundToInt() / 20f)
                                            .coerceIn(0f, 1f)
                                        onSetGlassOpacity(snapped)
                                    },
                                    valueRange = ClockWidgetDefaults.MIN_GLASS_OPACITY..ClockWidgetDefaults.MAX_GLASS_OPACITY,
                                    steps = 19,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("weather_widget_glass_opacity_slider"),
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = VeilHairline)

                    Row(
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                    ) {
                        VeilPillButton(
                            onClick = onDismiss,
                            selected = true,
                            tier = VeilSurfaceTier.ELEVATED,
                            modifier = Modifier.testTag("weather_widget_settings_done_btn"),
                        ) {
                            Text(stringResource(R.string.picker_done))
                        }
                    }
                }
            }
        }
    }
}
