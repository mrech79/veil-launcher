package com.example.ui.theme

import android.app.UiModeManager
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.database.ContentObserver
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Display
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.ln
import kotlin.math.sqrt

private fun veilColorScheme(accent: Color): ColorScheme = darkColorScheme(
    primary = accent,
    onPrimary = Color(0xFF06131A),
    primaryContainer = accent.copy(alpha = 0.20f),
    onPrimaryContainer = accent,
    secondary = VeilSilver,
    onSecondary = Color(0xFF0D1017),
    secondaryContainer = VeilChipGlass,
    onSecondaryContainer = VeilSilver,
    background = Color.Transparent,
    onBackground = VeilSilver,
    surface = VeilDarkGlass,
    onSurface = VeilSilver,
    surfaceVariant = VeilCardGlass,
    onSurfaceVariant = VeilMutedSilver,
    outline = VeilHairlineStrong,
    outlineVariant = VeilHairline,
    error = VeilErrorSoft,
    onError = Color(0xFF2B0705),
)

private val VeilShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/**
 * Converts Android's linear [0..1] display brightness value into the perceived [0..1] slider scale
 * used by Android / Pixel Quick Settings (AOSP HLG gamma curve), so 10% matches the actual 10%
 * brightness slider / adaptive dimming point.
 */
private fun linearBrightnessToPerceivedFraction(linear: Float): Float {
    val clamped = linear.coerceIn(0f, 1f)
    if (clamped <= 0f) return 0f
    return if (clamped <= 1f / 12f) {
        sqrt(12f * clamped) * 0.5f
    } else {
        0.17883277f * ln(12f * clamped - 0.28466892f) + 0.55991073f
    }.coerceIn(0f, 1f)
}

internal fun readAdaptiveContrastState(
    context: Context,
    config: Configuration,
): AdaptiveContrastState {
    val resolver = context.contentResolver
    val floatBrightness = runCatching {
        Settings.System.getFloat(resolver, "screen_brightness_float", -1f)
    }.getOrDefault(-1f)
    val linearBrightness = if (floatBrightness in 0f..1f) {
        floatBrightness
    } else {
        val brightnessInt = runCatching {
            Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, 255)
        }.getOrDefault(255)
        (brightnessInt / 255f).coerceIn(0f, 1f)
    }
    val perceivedBrightness = linearBrightnessToPerceivedFraction(linearBrightness)

    val powerSave = runCatching {
        (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
    }.getOrDefault(false)
    val nightDisplay = runCatching {
        Settings.Secure.getInt(resolver, "night_display_activated", 0) == 1
    }.getOrDefault(false)
    val extraDim = runCatching {
        Settings.Secure.getInt(resolver, "reduce_bright_colors_activated", 0) == 1
    }.getOrDefault(false)
    val grayscaleMode = runCatching {
        val enabled = Settings.Secure.getInt(resolver, "accessibility_display_daltonizer_enabled", 0) == 1
        val mode = Settings.Secure.getInt(resolver, "accessibility_display_daltonizer", -1)
        enabled && (mode == 0 || mode == -1)
    }.getOrDefault(false)
    val uiNight = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val nightModeSetting = runCatching {
        (context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager)?.nightMode
    }.getOrNull()
    val isScheduledNightMode = uiNight && (
        nightModeSetting == UiModeManager.MODE_NIGHT_AUTO ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && nightModeSetting == UiModeManager.MODE_NIGHT_CUSTOM)
        )

    val isDimOrBedtime = powerSave || nightDisplay || extraDim || grayscaleMode || isScheduledNightMode
    val shouldShiftToWhite = perceivedBrightness < 0.10f || isDimOrBedtime
    val dimLiftFactor = if (shouldShiftToWhite) 1.0f else 0f

    return AdaptiveContrastState(
        brightnessFraction = perceivedBrightness,
        isDimOrBedtime = isDimOrBedtime,
        dimLiftFactor = dimLiftFactor,
    )
}

@Composable
fun MyApplicationTheme(
    dynamicWallpaperAccent: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val wallpaperManager = remember(context) {
        runCatching { WallpaperManager.getInstance(context) }.getOrNull()
    }
    var veilAccent by remember(wallpaperManager) {
        val initial = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && wallpaperManager != null) {
            runCatching {
                wallpaperManager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
            }.getOrNull()
        } else {
            null
        }
        mutableStateOf(computeVeilAccentFromWallpaperColors(initial))
    }
    var wallpaperTint by remember(wallpaperManager) {
        val initial = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && wallpaperManager != null) {
            runCatching {
                wallpaperManager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
            }.getOrNull()
        } else {
            null
        }
        mutableStateOf(computeRawWallpaperTint(initial))
    }
    var isLightWallpaper by remember(wallpaperManager) {
        val initial = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && wallpaperManager != null) {
            runCatching {
                wallpaperManager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
            }.getOrNull()
        } else {
            null
        }
        mutableStateOf(computeIsLightWallpaper(initial))
    }

    var brightnessTick by remember { mutableIntStateOf(0) }
    DisposableEffect(context, lifecycleOwner) {
        val handler = Handler(Looper.getMainLooper())
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                brightnessTick++
            }
        }
        val resolver = context.contentResolver
        runCatching {
            resolver.registerContentObserver(
                Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS),
                false,
                observer,
            )
            resolver.registerContentObserver(
                Settings.System.getUriFor("screen_brightness_float"),
                false,
                observer,
            )
            resolver.registerContentObserver(
                Settings.Secure.getUriFor("night_display_activated"),
                false,
                observer,
            )
            resolver.registerContentObserver(
                Settings.Secure.getUriFor("reduce_bright_colors_activated"),
                false,
                observer,
            )
            resolver.registerContentObserver(
                Settings.Secure.getUriFor("accessibility_display_daltonizer_enabled"),
                false,
                observer,
            )
            resolver.registerContentObserver(
                Settings.Secure.getUriFor("accessibility_display_daltonizer"),
                false,
                observer,
            )
        }

        val powerSaveReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                brightnessTick++
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                powerSaveReceiver,
                IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }

        val displayManager = runCatching {
            context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        }.getOrNull()
        val displayListener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                if (displayId == Display.DEFAULT_DISPLAY) {
                    brightnessTick++
                }
            }
        }
        runCatching {
            displayManager?.registerDisplayListener(displayListener, handler)
        }

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                brightnessTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            runCatching { resolver.unregisterContentObserver(observer) }
            runCatching { context.unregisterReceiver(powerSaveReceiver) }
            runCatching { displayManager?.unregisterDisplayListener(displayListener) }
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && wallpaperManager != null) {
        DisposableEffect(wallpaperManager) {
            val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
                if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
                    veilAccent = computeVeilAccentFromWallpaperColors(colors)
                    wallpaperTint = computeRawWallpaperTint(colors)
                    isLightWallpaper = computeIsLightWallpaper(colors)
                }
            }
            val registered = runCatching {
                wallpaperManager.addOnColorsChangedListener(
                    listener,
                    Handler(Looper.getMainLooper()),
                )
            }.isSuccess
            onDispose {
                if (registered) {
                    runCatching {
                        wallpaperManager.removeOnColorsChangedListener(listener)
                    }
                }
            }
        }
    }

    val adaptiveContrast = remember(brightnessTick, configuration.uiMode) {
        readAdaptiveContrastState(context, configuration)
    }
    val activeAccent = if (dynamicWallpaperAccent) veilAccent else VeilIceCyan
    val colorScheme = remember(activeAccent) { veilColorScheme(activeAccent) }

    CompositionLocalProvider(
        LocalVeilAccent provides activeAccent,
        LocalWallpaperTint provides wallpaperTint,
        LocalIsLightWallpaper provides isLightWallpaper,
        LocalAdaptiveContrast provides adaptiveContrast,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = VeilShapes,
            content = content,
        )
    }
}
