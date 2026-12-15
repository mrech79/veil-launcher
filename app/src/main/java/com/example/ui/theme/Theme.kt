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
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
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
import androidx.compose.runtime.LaunchedEffect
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
import com.example.model.SurfaceStyleId
import com.example.model.UnifiedVeilColorScale
import kotlin.math.abs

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

internal enum class BrightnessSettingSource {
    AUTO,
    RAW_INT,
    FLOAT,
}

internal const val LOW_BRIGHTNESS_RAW_THRESHOLD = 38
internal const val LOW_BRIGHTNESS_FLOAT_THRESHOLD = 0.15f
internal const val SETTINGS_SCREEN_BRIGHTNESS_FLOAT = "screen_brightness_float"

internal fun readAdaptiveContrastState(
    context: Context,
    config: Configuration,
    preferredBrightnessSource: BrightnessSettingSource = BrightnessSettingSource.AUTO,
    adaptiveNightContrastEnabled: Boolean = true,
    wallpaperLuminance: Float = 0.25f,
): AdaptiveContrastState {
    val resolver = context.contentResolver
    val floatBrightness = runCatching {
        Settings.System.getFloat(resolver, SETTINGS_SCREEN_BRIGHTNESS_FLOAT, -1f)
    }.getOrDefault(-1f)
    val rawBrightnessInt = runCatching {
        Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, -1)
    }.getOrDefault(-1)

    val hasValidFloat = floatBrightness.isFinite() && floatBrightness in 0f..1f
    val hasValidRawInt = rawBrightnessInt in 0..255

    // On Pixel / modern Android OLED panels, screen_brightness_float (0.0f..1.0f) is the
    // authoritative brightness curve; legacy integer screen_brightness can lag or disagree
    // nonlinearly, so always prefer screen_brightness_float whenever valid.
    val (normalizedBrightness, isLowBrightness) = when {
        hasValidFloat -> {
            floatBrightness to (floatBrightness < LOW_BRIGHTNESS_FLOAT_THRESHOLD)
        }
        hasValidRawInt -> {
            (rawBrightnessInt / 255f).coerceIn(0f, 1f) to (rawBrightnessInt < LOW_BRIGHTNESS_RAW_THRESHOLD)
        }
        else -> 1f to false
    }

    val daltonizerEnabled = runCatching {
        Settings.Secure.getInt(
            resolver,
            "accessibility_display_daltonizer_enabled",
            0,
        ) == 1
    }.getOrDefault(false)

    val nightDisplayActivated = runCatching {
        Settings.Secure.getInt(resolver, "night_display_activated", 0) == 1
    }.getOrDefault(false)

    val extraDimActivated = runCatching {
        Settings.Secure.getInt(resolver, "reduce_bright_colors_activated", 0) == 1
    }.getOrDefault(false)

    val bedtimeSettingActive = runCatching {
        Settings.Secure.getInt(resolver, "bedtime_mode", 0) == 1 ||
            Settings.Secure.getInt(resolver, "wind_down_activated", 0) == 1 ||
            Settings.Secure.getInt(resolver, "grayscale_mode", 0) == 1 ||
            Settings.Secure.getInt(resolver, "bedtime_grayscale_enabled", 0) == 1 ||
            Settings.Global.getInt(resolver, "bedtime_mode", 0) == 1
    }.getOrDefault(false)

    val isDimOrBedtime = daltonizerEnabled ||
        nightDisplayActivated ||
        extraDimActivated ||
        bedtimeSettingActive
    val overrideActive = adaptiveNightContrastEnabled && (isLowBrightness || isDimOrBedtime)

    return AdaptiveContrastState(
        brightnessFraction = normalizedBrightness,
        isLowBrightness = isLowBrightness,
        isDimOrBedtime = isDimOrBedtime,
        dimLiftFactor = if (overrideActive) 1.0f else 0f,
        adaptiveNightContrastEnabled = adaptiveNightContrastEnabled,
        wallpaperLuminance = wallpaperLuminance.coerceIn(0f, 1f),
    )
}

@Composable
fun MyApplicationTheme(
    dynamicWallpaperAccent: Boolean = true,
    surfaceStyle: String = SurfaceStyleId.AUTO_GLASS,
    masterAccentColorArgb: Long? = null,
    adaptiveNightContrastEnabled: Boolean = true,
    externalRefreshSignal: Int = 0,
    adaptiveContrastOverride: AdaptiveContrastState? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val wallpaperManager = remember(context) {
        runCatching { WallpaperManager.getInstance(context) }.getOrNull()
    }
    val wallpaperSampler = remember(context) { WallpaperLuminanceSampler(context) }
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

    LaunchedEffect(wallpaperSampler) {
        wallpaperSampler.refreshAsync()
    }

    var brightnessTick by remember { mutableIntStateOf(0) }
    var preferredBrightnessSource by remember { mutableStateOf(BrightnessSettingSource.AUTO) }

    LaunchedEffect(externalRefreshSignal) {
        if (externalRefreshSignal > 0) {
            preferredBrightnessSource = BrightnessSettingSource.AUTO
        }
    }

    DisposableEffect(context, lifecycleOwner, wallpaperSampler) {
        val handler = Handler(Looper.getMainLooper())
        val rawBrightnessUri = runCatching {
            Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS)
        }.getOrNull()
        val floatBrightnessUri = runCatching {
            Settings.System.getUriFor(SETTINGS_SCREEN_BRIGHTNESS_FLOAT)
        }.getOrNull()
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                onChange(selfChange, null)
            }

            override fun onChange(selfChange: Boolean, uri: Uri?) {
                when (uri) {
                    floatBrightnessUri -> preferredBrightnessSource = BrightnessSettingSource.FLOAT
                    rawBrightnessUri -> preferredBrightnessSource = BrightnessSettingSource.AUTO
                }
                brightnessTick++
            }
        }
        val resolver = context.contentResolver
        listOfNotNull(
            floatBrightnessUri,
            rawBrightnessUri,
            runCatching { Settings.System.getUriFor("screen_auto_brightness_adj") }.getOrNull(),
            runCatching { Settings.Secure.getUriFor("accessibility_display_daltonizer_enabled") }.getOrNull(),
            runCatching { Settings.Secure.getUriFor("accessibility_display_daltonizer") }.getOrNull(),
            runCatching { Settings.Secure.getUriFor("night_display_activated") }.getOrNull(),
            runCatching { Settings.Secure.getUriFor("reduce_bright_colors_activated") }.getOrNull(),
            runCatching { Settings.Secure.getUriFor("bedtime_mode") }.getOrNull(),
            runCatching { Settings.Secure.getUriFor("wind_down_activated") }.getOrNull(),
            runCatching { Settings.Secure.getUriFor("grayscale_mode") }.getOrNull(),
            runCatching { Settings.Secure.getUriFor("bedtime_grayscale_enabled") }.getOrNull(),
            runCatching { Settings.Secure.getUriFor("ui_night_mode") }.getOrNull(),
            runCatching { Settings.Global.getUriFor("bedtime_mode") }.getOrNull(),
        ).forEach { uri ->
            runCatching {
                resolver.registerContentObserver(uri, false, observer)
            }
        }

        val wallpaperChangedReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                wallpaperSampler.refreshAsync()
            }
        }
        runCatching {
            @Suppress("DEPRECATION")
            ContextCompat.registerReceiver(
                context,
                wallpaperChangedReceiver,
                IntentFilter(Intent.ACTION_WALLPAPER_CHANGED),
                ContextCompat.RECEIVER_EXPORTED,
            )
        }

        val configChangedReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                brightnessTick++
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                configChangedReceiver,
                IntentFilter(Intent.ACTION_CONFIGURATION_CHANGED),
                ContextCompat.RECEIVER_EXPORTED,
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
                preferredBrightnessSource = BrightnessSettingSource.AUTO
                brightnessTick++
                wallpaperSampler.refreshAsync()
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            runCatching { resolver.unregisterContentObserver(observer) }
            runCatching { context.unregisterReceiver(wallpaperChangedReceiver) }
            runCatching { context.unregisterReceiver(configChangedReceiver) }
            runCatching { displayManager?.unregisterDisplayListener(displayListener) }
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && wallpaperManager != null) {
        DisposableEffect(wallpaperManager, wallpaperSampler) {
            val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
                if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
                    veilAccent = computeVeilAccentFromWallpaperColors(colors)
                    wallpaperTint = computeRawWallpaperTint(colors)
                    isLightWallpaper = computeIsLightWallpaper(colors)
                    brightnessTick++
                    wallpaperSampler.refreshAsync()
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

    val localWallpaperLuminance = remember(wallpaperSampler, wallpaperSampler.revision, isLightWallpaper) {
        if (wallpaperSampler.hasSampledBitmap) {
            wallpaperSampler.sampleTopCenterLuminance()
        } else {
            if (isLightWallpaper) 0.78f else 0.25f
        }
    }
    val adaptiveContrast = adaptiveContrastOverride ?: remember(
        brightnessTick,
        externalRefreshSignal,
        preferredBrightnessSource,
        adaptiveNightContrastEnabled,
        configuration.uiMode,
        localWallpaperLuminance,
    ) {
        readAdaptiveContrastState(
            context = context,
            config = configuration,
            preferredBrightnessSource = preferredBrightnessSource,
            adaptiveNightContrastEnabled = adaptiveNightContrastEnabled,
            wallpaperLuminance = localWallpaperLuminance,
        )
    }
    val effectiveIsLightWallpaper = adaptiveContrastOverride?.isLightWallpaperRegion ?: isLightWallpaper
    val customMasterAccent = remember(masterAccentColorArgb) {
        UnifiedVeilColorScale.colorFromArgb(masterAccentColorArgb)
    }
    val activeAccent = when {
        dynamicWallpaperAccent -> veilAccent
        customMasterAccent != null -> resolveAdaptiveColor(
            baseColor = customMasterAccent,
            backgroundLuminance = if (effectiveIsLightWallpaper) 0.78f else 0.18f,
            adaptive = adaptiveContrast,
            allowLightSurfaceDeepening = false,
        )
        else -> VeilIceCyan
    }
    val colorScheme = remember(activeAccent) { veilColorScheme(activeAccent) }

    CompositionLocalProvider(
        LocalVeilAccent provides activeAccent,
        LocalWallpaperTint provides wallpaperTint,
        LocalIsLightWallpaper provides effectiveIsLightWallpaper,
        LocalAdaptiveContrast provides adaptiveContrast,
        LocalWallpaperLuminanceSampler provides wallpaperSampler,
        LocalSurfaceStyle provides surfaceStyle,
        LocalMasterAccentColor provides customMasterAccent,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = VeilShapes,
            content = content,
        )
    }
}
