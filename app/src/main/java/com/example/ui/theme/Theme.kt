package com.example.ui.theme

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
import androidx.compose.runtime.compositionLocalOf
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.SurfaceStyleId
import com.example.model.UnifiedVeilColorScale
import kotlin.math.pow
import kotlin.math.roundToInt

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

internal const val MIN_ADAPTIVE_BRIGHTNESS_THRESHOLD_PERCENT = 5
internal const val MAX_ADAPTIVE_BRIGHTNESS_THRESHOLD_PERCENT = 50
internal const val LOW_BRIGHTNESS_RAW_THRESHOLD = 38
internal const val LOW_BRIGHTNESS_SLIDER_PERCENT_THRESHOLD = 16
internal const val DEFAULT_MIN_LINEAR_BRIGHTNESS = 0.002f
internal const val DEFAULT_MAX_LINEAR_BRIGHTNESS = 1.0f
internal const val SETTINGS_SCREEN_BRIGHTNESS_FLOAT = "screen_brightness_float"

// Pixel OLED SDR/HDR brightness curve calibration breakpoints
private const val PIXEL_SDR_UPPER_LINEAR = 0.03f
private const val PIXEL_SDR_UPPER_SLIDER = 0.52f

internal data class DisplayBrightnessHardwareSnapshot(
    val minLinear: Float = DEFAULT_MIN_LINEAR_BRIGHTNESS,
    val maxLinear: Float = DEFAULT_MAX_LINEAR_BRIGHTNESS,
    val currentLinearBrightness: Float? = null,
    val hasHardwareLinearRange: Boolean = false,
)

internal fun readDisplayBrightnessHardwareSnapshot(context: Context): DisplayBrightnessHardwareSnapshot {
    runCatching {
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        if (display != null) {
            val info = display.javaClass.getMethod("getBrightnessInfo").invoke(display)
            if (info != null) {
                val minVal = info.javaClass.getField("brightnessMinimum").getFloat(info)
                val maxVal = info.javaClass.getField("brightnessMaximum").getFloat(info)
                val curVal = runCatching { info.javaClass.getField("brightness").getFloat(info) }
                    .getOrDefault(Float.NaN)
                val validBounds = minVal.isFinite() && maxVal.isFinite() &&
                    minVal in 0f..0.25f && maxVal in 0.5f..1f && maxVal > minVal
                val validCur = curVal.isFinite() && curVal in 0f..1f
                if (validBounds || validCur) {
                    return DisplayBrightnessHardwareSnapshot(
                        minLinear = if (validBounds) minVal else DEFAULT_MIN_LINEAR_BRIGHTNESS,
                        maxLinear = if (validBounds) maxVal else DEFAULT_MAX_LINEAR_BRIGHTNESS,
                        currentLinearBrightness = if (validCur) curVal else null,
                        hasHardwareLinearRange = validBounds && minVal <= 0.01f && maxVal >= 0.9f,
                    )
                }
            }
        }
    }
    runCatching {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (powerManager != null) {
            val method = powerManager.javaClass.getMethod(
                "getBrightnessConstraint",
                Int::class.javaPrimitiveType,
            )
            val minVal = (method.invoke(powerManager, 0) as? Float) ?: Float.NaN
            val maxVal = (method.invoke(powerManager, 1) as? Float) ?: Float.NaN
            if (minVal.isFinite() && maxVal.isFinite() && minVal in 0f..0.25f && maxVal in 0.5f..1f && maxVal > minVal) {
                return DisplayBrightnessHardwareSnapshot(
                    minLinear = minVal,
                    maxLinear = maxVal,
                    currentLinearBrightness = null,
                    hasHardwareLinearRange = minVal <= 0.01f && maxVal >= 0.9f,
                )
            }
        }
    }
    val isGoogleLinearHdrOled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        Build.MANUFACTURER.equals("Google", ignoreCase = true)
    return DisplayBrightnessHardwareSnapshot(
        hasHardwareLinearRange = isGoogleLinearHdrOled,
    )
}

/**
 * Converts Pixel OLED linear hardware `screen_brightness_float` (0.0f..1.0f, where 1.0f is peak
 * HDR luminance) to Android's Display & touch brightness slider fraction (0.0f..1.0f).
 *
 * Calibrated directly to Pixel 10/11 Pro SDR/HDR breakpoints:
 * - 0.000f -> 0%
 * - 0.008f -> ~13% (< 15% threshold)
 * - 0.010f -> 16%
 * - 0.020f -> 35%
 * - 0.030f -> 52%
 * - 0.030f..1.0f -> 52%..100% via power curve (exp 0.45)
 */
internal fun convertLinearToGammaSliderFraction(
    linear: Float,
    minLinear: Float = DEFAULT_MIN_LINEAR_BRIGHTNESS,
    maxLinear: Float = DEFAULT_MAX_LINEAR_BRIGHTNESS,
): Float {
    val clamped = linear.coerceIn(0f, 1f)
    if (clamped <= 0f) return 0f
    val sliderFraction = when {
        clamped <= 0.01f -> (clamped / 0.01f) * 0.16f
        clamped <= 0.02f -> 0.16f + ((clamped - 0.01f) / 0.01f) * 0.19f
        clamped <= PIXEL_SDR_UPPER_LINEAR -> 0.35f + ((clamped - 0.02f) / 0.01f) * 0.17f
        else -> {
            val hdrNorm = ((clamped - PIXEL_SDR_UPPER_LINEAR) / (1f - PIXEL_SDR_UPPER_LINEAR))
                .coerceIn(0f, 1f)
            PIXEL_SDR_UPPER_SLIDER + (hdrNorm.toDouble().pow(0.45).toFloat() * (1f - PIXEL_SDR_UPPER_SLIDER))
        }
    }
    return sliderFraction.coerceIn(0f, 1f)
}

internal fun readAdaptiveContrastState(
    context: Context,
    config: Configuration,
    preferredBrightnessSource: BrightnessSettingSource = BrightnessSettingSource.AUTO,
    adaptiveNightContrastEnabled: Boolean = true,
    brightnessThresholdPercent: Int = LOW_BRIGHTNESS_SLIDER_PERCENT_THRESHOLD,
    wallpaperLuminance: Float = 0.25f,
): AdaptiveContrastState {
    val resolver = context.contentResolver
    val clampedThresholdPercent = brightnessThresholdPercent.coerceIn(
        MIN_ADAPTIVE_BRIGHTNESS_THRESHOLD_PERCENT,
        MAX_ADAPTIVE_BRIGHTNESS_THRESHOLD_PERCENT,
    )
    val floatBrightness = runCatching {
        Settings.System.getFloat(resolver, SETTINGS_SCREEN_BRIGHTNESS_FLOAT, -1f)
    }.getOrDefault(-1f)
    val rawBrightnessInt = runCatching {
        Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, -1)
    }.getOrDefault(-1)

    val hwSnapshot = readDisplayBrightnessHardwareSnapshot(context)
    val hasValidSettingsFloat = floatBrightness.isFinite() && floatBrightness in 0f..1f
    val displayFloatBrightness = hwSnapshot.currentLinearBrightness
    val hasValidRawInt = rawBrightnessInt in 0..255

    // Convert linear hardware brightness (from Settings float, Display BrightnessInfo, or Pixel linear
    // int fallback) via Android's perceptual gamma inverse curve so Veil matches the Quick Settings slider %.
    val (normalizedBrightness, isLowBrightness) = when {
        hasValidSettingsFloat -> {
            val sliderFraction = convertLinearToGammaSliderFraction(
                linear = floatBrightness,
                minLinear = hwSnapshot.minLinear,
                maxLinear = hwSnapshot.maxLinear,
            )
            val sliderPercent = (sliderFraction * 100f).roundToInt().coerceIn(0, 100)
            sliderFraction to (sliderPercent < clampedThresholdPercent)
        }
        displayFloatBrightness != null -> {
            val sliderFraction = convertLinearToGammaSliderFraction(
                linear = displayFloatBrightness,
                minLinear = hwSnapshot.minLinear,
                maxLinear = hwSnapshot.maxLinear,
            )
            val sliderPercent = (sliderFraction * 100f).roundToInt().coerceIn(0, 100)
            sliderFraction to (sliderPercent < clampedThresholdPercent)
        }
        hasValidRawInt -> {
            val rawFraction = (rawBrightnessInt / 255f).coerceIn(0f, 1f)
            val sliderFraction = if (hwSnapshot.hasHardwareLinearRange) {
                convertLinearToGammaSliderFraction(
                    linear = rawFraction,
                    minLinear = hwSnapshot.minLinear,
                    maxLinear = hwSnapshot.maxLinear,
                )
            } else {
                rawFraction
            }
            val sliderPercent = (sliderFraction * 100f).roundToInt().coerceIn(0, 100)
            sliderFraction to (sliderPercent < clampedThresholdPercent)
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
            Settings.Secure.getInt(resolver, "bedtime_mode_enabled", 0) == 1 ||
            Settings.Secure.getInt(resolver, "wind_down_activated", 0) == 1 ||
            Settings.Secure.getInt(resolver, "grayscale_mode", 0) == 1 ||
            Settings.Secure.getInt(resolver, "bedtime_grayscale_enabled", 0) == 1 ||
            Settings.Global.getInt(resolver, "bedtime_mode", 0) == 1 ||
            Settings.Global.getInt(resolver, "bedtime_mode_enabled", 0) == 1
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
        brightnessThresholdPercent = clampedThresholdPercent,
        wallpaperLuminance = wallpaperLuminance.coerceIn(0f, 1f),
    )
}

val LocalGlobalFontFamily = compositionLocalOf<FontFamily> { GoogleSansFontFamily }
val LocalGlobalFontScale = compositionLocalOf { GLOBAL_FONT_SCALE_DEFAULT }
val LocalAmbientWidgetTextEnabled = compositionLocalOf { false }
val LocalAmbientWidgetTextOpacity = compositionLocalOf { AMBIENT_WIDGET_TEXT_OPACITY_DEFAULT }
val LocalAmbientOrbSmokeEnabled = compositionLocalOf { false }

@Composable
fun MyApplicationTheme(
    surfaceStyle: String = SurfaceStyleId.AUTO_GLASS,
    adaptiveNightContrastEnabled: Boolean = true,
    adaptiveContrastBrightnessThresholdPercent: Int = LOW_BRIGHTNESS_SLIDER_PERCENT_THRESHOLD,
    globalFontFamily: String = GlobalFontFamilyId.GOOGLE_SANS,
    globalFontScale: Float = GLOBAL_FONT_SCALE_DEFAULT,
    useAmbientWidgetText: Boolean = false,
    ambientWidgetTextOpacity: Float = AMBIENT_WIDGET_TEXT_OPACITY_DEFAULT,
    useAmbientOrbSmoke: Boolean = false,
    externalRefreshSignal: Int = 0,
    adaptiveContrastOverride: AdaptiveContrastState? = null,
    wallpaperSamplerOverride: WallpaperLuminanceSampler? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val wallpaperManager = remember(context) {
        runCatching { WallpaperManager.getInstance(context) }.getOrNull()
    }
    val ownsWallpaperSampler = wallpaperSamplerOverride == null
    val wallpaperSampler = remember(context, wallpaperSamplerOverride) {
        wallpaperSamplerOverride ?: WallpaperLuminanceSampler(context)
    }
    DisposableEffect(wallpaperSampler, ownsWallpaperSampler) {
        onDispose {
            if (ownsWallpaperSampler) {
                wallpaperSampler.release()
            }
        }
    }

    val initialWallpaperColors = remember(wallpaperManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && wallpaperManager != null) {
            runCatching {
                wallpaperManager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
            }.getOrNull()
        } else {
            null
        }
    }
    var veilAccent by remember(initialWallpaperColors) {
        mutableStateOf(computeVeilAccentFromWallpaperColors(initialWallpaperColors))
    }
    var wallpaperTint by remember(initialWallpaperColors) {
        mutableStateOf(computeRawWallpaperTint(initialWallpaperColors))
    }
    var wallpaperPrimaryColor by remember(initialWallpaperColors) {
        mutableStateOf(computeRawWallpaperPrimaryColor(initialWallpaperColors))
    }
    var isLightWallpaper by remember(initialWallpaperColors) {
        mutableStateOf(computeIsLightWallpaper(initialWallpaperColors))
    }

    LaunchedEffect(wallpaperSampler, ownsWallpaperSampler) {
        if (ownsWallpaperSampler && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            wallpaperSampler.refreshAsync()
        }
    }

    var brightnessTick by remember { mutableIntStateOf(0) }
    var preferredBrightnessSource by remember { mutableStateOf(BrightnessSettingSource.AUTO) }

    LaunchedEffect(externalRefreshSignal, wallpaperSampler, ownsWallpaperSampler) {
        if (externalRefreshSignal > 0 && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            preferredBrightnessSource = BrightnessSettingSource.AUTO
            if (ownsWallpaperSampler) {
                wallpaperSampler.refreshAsync()
            }
        }
    }

    val needsLocalSystemContrastObservers = adaptiveContrastOverride == null
    DisposableEffect(
        context,
        lifecycleOwner,
        wallpaperSampler,
        ownsWallpaperSampler,
        needsLocalSystemContrastObservers,
    ) {
        if (!needsLocalSystemContrastObservers && !ownsWallpaperSampler) {
            onDispose { }
        } else {
            val handler = Handler(Looper.getMainLooper())
            val resolver = context.contentResolver
            var observer: ContentObserver? = null
            var configChangedReceiver: BroadcastReceiver? = null
            var displayManager: DisplayManager? = null
            var displayListener: DisplayManager.DisplayListener? = null

            if (needsLocalSystemContrastObservers) {
                val rawBrightnessUri = runCatching {
                    Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS)
                }.getOrNull()
                val floatBrightnessUri = runCatching {
                    Settings.System.getUriFor(SETTINGS_SCREEN_BRIGHTNESS_FLOAT)
                }.getOrNull()
                val localObserver = object : ContentObserver(handler) {
                    override fun onChange(selfChange: Boolean) {
                        onChange(selfChange, null)
                    }

                    override fun onChange(selfChange: Boolean, uri: Uri?) {
                        if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
                        when (uri) {
                            floatBrightnessUri -> preferredBrightnessSource = BrightnessSettingSource.FLOAT
                            rawBrightnessUri -> preferredBrightnessSource = BrightnessSettingSource.AUTO
                        }
                        brightnessTick++
                    }
                }
                observer = localObserver
                listOfNotNull(
                    floatBrightnessUri,
                    rawBrightnessUri,
                    runCatching { Settings.System.getUriFor("screen_auto_brightness_adj") }.getOrNull(),
                    runCatching { Settings.Secure.getUriFor("accessibility_display_daltonizer_enabled") }.getOrNull(),
                    runCatching { Settings.Secure.getUriFor("accessibility_display_daltonizer") }.getOrNull(),
                    runCatching { Settings.Secure.getUriFor("night_display_activated") }.getOrNull(),
                    runCatching { Settings.Secure.getUriFor("reduce_bright_colors_activated") }.getOrNull(),
                    runCatching { Settings.Secure.getUriFor("bedtime_mode") }.getOrNull(),
                    runCatching { Settings.Secure.getUriFor("bedtime_mode_enabled") }.getOrNull(),
                    runCatching { Settings.Secure.getUriFor("wind_down_activated") }.getOrNull(),
                    runCatching { Settings.Secure.getUriFor("grayscale_mode") }.getOrNull(),
                    runCatching { Settings.Secure.getUriFor("bedtime_grayscale_enabled") }.getOrNull(),
                    runCatching { Settings.Secure.getUriFor("ui_night_mode") }.getOrNull(),
                    runCatching { Settings.Global.getUriFor("bedtime_mode") }.getOrNull(),
                    runCatching { Settings.Global.getUriFor("bedtime_mode_enabled") }.getOrNull(),
                ).forEach { uri ->
                    runCatching {
                        resolver.registerContentObserver(uri, false, localObserver)
                    }
                }

                val localConfigReceiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context?, intent: Intent?) {
                        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                            brightnessTick++
                        }
                    }
                }
                configChangedReceiver = localConfigReceiver
                runCatching {
                    ContextCompat.registerReceiver(
                        context,
                        localConfigReceiver,
                        IntentFilter(Intent.ACTION_CONFIGURATION_CHANGED),
                        ContextCompat.RECEIVER_EXPORTED,
                    )
                }

                val localDisplayManager = runCatching {
                    context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
                }.getOrNull()
                val localDisplayListener = object : DisplayManager.DisplayListener {
                    override fun onDisplayAdded(displayId: Int) = Unit
                    override fun onDisplayRemoved(displayId: Int) = Unit
                    override fun onDisplayChanged(displayId: Int) {
                        if (displayId == Display.DEFAULT_DISPLAY &&
                            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                        ) {
                            brightnessTick++
                        }
                    }
                }
                displayManager = localDisplayManager
                displayListener = localDisplayListener
                runCatching {
                    localDisplayManager?.registerDisplayListener(localDisplayListener, handler)
                }
            }

            var wallpaperChangedReceiver: BroadcastReceiver? = null
            if (ownsWallpaperSampler) {
                val localWallpaperReceiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context?, intent: Intent?) {
                        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                            wallpaperSampler.refreshAsync()
                        }
                    }
                }
                wallpaperChangedReceiver = localWallpaperReceiver
                runCatching {
                    @Suppress("DEPRECATION")
                    ContextCompat.registerReceiver(
                        context,
                        localWallpaperReceiver,
                        IntentFilter(Intent.ACTION_WALLPAPER_CHANGED),
                        ContextCompat.RECEIVER_EXPORTED,
                    )
                }
            }

            val lifecycleObserver = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    if (needsLocalSystemContrastObservers) {
                        preferredBrightnessSource = BrightnessSettingSource.AUTO
                        brightnessTick++
                    }
                    if (ownsWallpaperSampler) {
                        wallpaperSampler.refreshAsync()
                    }
                }
            }
            lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

            onDispose {
                observer?.let { runCatching { resolver.unregisterContentObserver(it) } }
                wallpaperChangedReceiver?.let { runCatching { context.unregisterReceiver(it) } }
                configChangedReceiver?.let { runCatching { context.unregisterReceiver(it) } }
                displayListener?.let { listener ->
                    runCatching { displayManager?.unregisterDisplayListener(listener) }
                }
                lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            }
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && wallpaperManager != null) {
        DisposableEffect(wallpaperManager, wallpaperSampler, ownsWallpaperSampler, needsLocalSystemContrastObservers) {
            val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
                if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
                    veilAccent = computeVeilAccentFromWallpaperColors(colors)
                    wallpaperTint = computeRawWallpaperTint(colors)
                    wallpaperPrimaryColor = computeRawWallpaperPrimaryColor(colors)
                    isLightWallpaper = computeIsLightWallpaper(colors)
                    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                        if (needsLocalSystemContrastObservers) {
                            brightnessTick++
                        }
                        if (ownsWallpaperSampler) {
                            wallpaperSampler.refreshAsync()
                        }
                    }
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
        adaptiveContrastBrightnessThresholdPercent,
        configuration.uiMode,
        localWallpaperLuminance,
    ) {
        readAdaptiveContrastState(
            context = context,
            config = configuration,
            preferredBrightnessSource = preferredBrightnessSource,
            adaptiveNightContrastEnabled = adaptiveNightContrastEnabled,
            brightnessThresholdPercent = adaptiveContrastBrightnessThresholdPercent,
            wallpaperLuminance = localWallpaperLuminance,
        )
    }
    val effectiveIsLightWallpaper = adaptiveContrastOverride?.isLightWallpaperRegion ?: isLightWallpaper
    val activeAccent = remember(veilAccent, adaptiveContrast) {
        resolveAdaptiveAccentColor(
            baseColor = veilAccent,
            backgroundLuminance = adaptiveContrast.wallpaperLuminance,
            adaptive = adaptiveContrast,
        )
    }
    val colorScheme = remember(activeAccent) { veilColorScheme(activeAccent) }
    val resolvedGlobalFontFamily = remember(globalFontFamily) {
        resolveGlobalFontFamily(globalFontFamily)
    }
    val clampedGlobalFontScale = globalFontScale.coerceIn(
        GLOBAL_FONT_SCALE_MIN,
        GLOBAL_FONT_SCALE_MAX,
    )
    val scaledTypography = remember(resolvedGlobalFontFamily, clampedGlobalFontScale) {
        veilTypography(
            fontFamily = resolvedGlobalFontFamily,
            fontScale = clampedGlobalFontScale,
        )
    }

    val clampedAmbientWidgetTextOpacity = ambientWidgetTextOpacity.coerceIn(
        AMBIENT_WIDGET_TEXT_OPACITY_MIN,
        AMBIENT_WIDGET_TEXT_OPACITY_MAX,
    )

    CompositionLocalProvider(
        LocalVeilAccent provides activeAccent,
        LocalWallpaperTint provides wallpaperTint,
        LocalWallpaperPrimaryColor provides wallpaperPrimaryColor,
        LocalIsLightWallpaper provides effectiveIsLightWallpaper,
        LocalAdaptiveContrast provides adaptiveContrast,
        LocalWallpaperLuminanceSampler provides wallpaperSampler,
        LocalSurfaceStyle provides surfaceStyle,
        LocalGlobalFontFamily provides resolvedGlobalFontFamily,
        LocalGlobalFontScale provides clampedGlobalFontScale,
        LocalAmbientWidgetTextEnabled provides useAmbientWidgetText,
        LocalAmbientWidgetTextOpacity provides clampedAmbientWidgetTextOpacity,
        LocalAmbientOrbSmokeEnabled provides useAmbientOrbSmoke,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = scaledTypography,
            shapes = VeilShapes,
            content = content,
        )
    }
}
