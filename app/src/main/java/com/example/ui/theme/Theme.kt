package com.example.ui.theme

import android.app.WallpaperManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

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

@Composable
fun MyApplicationTheme(
    dynamicWallpaperAccent: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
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

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && wallpaperManager != null) {
        DisposableEffect(wallpaperManager) {
            val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
                if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
                    veilAccent = computeVeilAccentFromWallpaperColors(colors)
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

    val activeAccent = if (dynamicWallpaperAccent) veilAccent else VeilIceCyan
    val colorScheme = remember(activeAccent) { veilColorScheme(activeAccent) }

    CompositionLocalProvider(LocalVeilAccent provides activeAccent) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = VeilShapes,
            content = content,
        )
    }
}
