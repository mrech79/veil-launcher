package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.service.BackTapDebugEntry
import com.example.service.BackTapDebugLog
import com.example.service.BackTapDebugVerdict
import com.example.service.ENABLE_BACK_TAP_DEBUG
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.VeilSwitch
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Isolated, easily removable live Back-Tap diagnostic toggle and 6-event rolling readout card.
 * Completely gated by [ENABLE_BACK_TAP_DEBUG].
 */
@Composable
fun BackTapDebugSection() {
    if (!ENABLE_BACK_TAP_DEBUG) return

    val context = LocalContext.current
    val showReadout by BackTapDebugLog.showReadout.collectAsStateWithLifecycle()
    val entries by BackTapDebugLog.entries.collectAsStateWithLifecycle()
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val hairlineColor = contentColor.copy(alpha = 0.14f)
    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val wallpaperLuminance = adaptiveContrast.wallpaperLuminance
    val isNightActive = adaptiveContrast.isOverrideActive

    var justCopied by remember { mutableStateOf(false) }
    LaunchedEffect(justCopied) {
        if (justCopied) {
            delay(1600L)
            justCopied = false
        }
    }

    HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 10.dp))

    // Toggle row: "Show live debug readout" (defaults to true while testing)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { BackTapDebugLog.setShowReadout(!showReadout) }
            .padding(vertical = 4.dp)
            .testTag("setting_back_tap_debug_toggle"),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.settings_back_tap_debug_toggle_title),
                style = MaterialTheme.typography.bodyLarge,
                color = contentColor,
            )
            Text(
                text = stringResource(R.string.settings_back_tap_debug_toggle_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = mutedColor,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        VeilSwitch(
            checked = showReadout,
            onCheckedChange = { BackTapDebugLog.setShowReadout(it) },
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isNightActive,
        )
    }

    AnimatedVisibility(
        visible = showReadout,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        VeilCard(
            tier = VeilSurfaceTier.SUBTLE,
            shape = RoundedCornerShape(14.dp),
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isNightActive,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .testTag("setting_back_tap_debug_card"),
        ) {
            val cardContent = LocalContentColor.current
            val cardMuted = cardContent.copy(alpha = 0.68f)
            val cardHairline = cardContent.copy(alpha = 0.12f)

            // Header row with title, buffer count, Copy Log, and Clear controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(R.string.settings_back_tap_debug_card_title),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = cardContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${entries.size}/${BackTapDebugLog.MAX_ENTRIES}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontFeatureSettings = "tnum",
                        ),
                        color = accentColor,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    VeilPillButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clipText = BackTapDebugLog.formatAsPlainText(entries)
                            clipboard?.setPrimaryClip(ClipData.newPlainText("Back-Tap Debug Log", clipText))
                            justCopied = true
                        },
                        selected = justCopied,
                        tier = VeilSurfaceTier.ELEVATED,
                        wallpaperLuminance = wallpaperLuminance,
                        isAdaptiveNightActive = isNightActive,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("setting_back_tap_debug_copy_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (justCopied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                contentDescription = null,
                                tint = if (justCopied) accentColor else cardContent,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = stringResource(
                                    if (justCopied) {
                                        R.string.settings_back_tap_debug_copied
                                    } else {
                                        R.string.settings_back_tap_debug_copy
                                    },
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (justCopied) accentColor else cardContent,
                                maxLines = 1,
                            )
                        }
                    }

                    VeilPillButton(
                        onClick = { BackTapDebugLog.clear() },
                        selected = false,
                        tier = VeilSurfaceTier.ELEVATED,
                        wallpaperLuminance = wallpaperLuminance,
                        isAdaptiveNightActive = isNightActive,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("setting_back_tap_debug_clear_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                tint = cardMuted,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = stringResource(R.string.settings_back_tap_debug_clear),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = cardMuted,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (entries.isEmpty()) {
                Text(
                    text = stringResource(R.string.settings_back_tap_debug_empty),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                    ),
                    color = cardMuted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .testTag("setting_back_tap_debug_empty"),
                )
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    entries.forEachIndexed { index, entry ->
                        if (index > 0) {
                            HorizontalDivider(color = cardHairline)
                        }
                        BackTapDebugEntryRow(
                            entry = entry,
                            contentColor = cardContent,
                            mutedColor = cardMuted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BackTapDebugEntryRow(
    entry: BackTapDebugEntry,
    contentColor: Color,
    mutedColor: Color,
) {
    val verdictColor = when (entry.verdict) {
        BackTapDebugVerdict.PASS -> Color(0xFF4ADE80)
        BackTapDebugVerdict.WAIT -> Color(0xFFF59E0B)
        BackTapDebugVerdict.FAIL -> Color(0xFFF87171)
    }
    val monoStyle = MaterialTheme.typography.labelSmall.copy(
        fontFamily = JetBrainsMonoFontFamily,
        fontFeatureSettings = "tnum",
        fontSize = 11.sp,
        lineHeight = 15.sp,
    )
    val intervalText = entry.intervalMs?.let { "${it}ms" } ?: "--"
    val metricsLine = String.format(
        Locale.US,
        "Pk %.2f/%.2f m/s² · Gap %s · Gyro %.2f r/s",
        entry.peakMagMps2,
        entry.minPeakFloorMps2,
        intervalText,
        entry.peakGyroRadPerSec,
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = entry.timestampFormatted,
                    style = monoStyle,
                    color = mutedColor,
                    maxLines = 1,
                )
                Text(
                    text = "${entry.toleranceLabel()}·${entry.gesture.label}",
                    style = monoStyle.copy(fontWeight = FontWeight.Medium),
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = verdictColor.copy(alpha = 0.16f),
                border = BorderStroke(0.75.dp, verdictColor.copy(alpha = 0.45f)),
            ) {
                Text(
                    text = "${entry.verdict.label} · ${entry.reason}",
                    style = monoStyle.copy(fontWeight = FontWeight.SemiBold, fontSize = 10.sp),
                    color = verdictColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
        }
        Text(
            text = metricsLine,
            style = monoStyle,
            color = mutedColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
