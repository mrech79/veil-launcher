package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppItem
import com.example.model.FolderIconColorOverride
import com.example.model.FolderIconKey
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalIsLightWallpaper
import com.example.ui.theme.LocalSurfaceStyle
import com.example.ui.theme.VeilIceCyan
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveSurfacePalette

@Composable
fun MonochromeAppIcon(
    app: AppItem?,
    size: Dp,
    modifier: Modifier = Modifier,
    tint: Color = VeilSilver,
    showGlassBackdrop: Boolean = false,
    packBitmap: ImageBitmap? = null,
    monochrome: Boolean = true,
    tintBitmap: Boolean = false,
    contrastHaloColor: Color? = null,
    contrastHaloRadius: Dp = 0.dp,
    tightContrastShadow: Boolean? = null,
    isPaused: Boolean = false,
) {
    val adaptiveContrast = LocalAdaptiveContrast.current
    val surfaceStyle = LocalSurfaceStyle.current
    val isLightWallpaper = LocalIsLightWallpaper.current
    val effectiveBitmap = packBitmap ?: app?.iconBitmap
    val useGlass = showGlassBackdrop && packBitmap == null
    val showTightShadow = tightContrastShadow ?: adaptiveContrast.isOverrideActive
    val surfacePalette = remember(surfaceStyle, isLightWallpaper, adaptiveContrast) {
        resolveSurfacePalette(
            surfaceStyle = surfaceStyle,
            isLightWallpaper = isLightWallpaper,
            adaptive = adaptiveContrast,
            opacityOverride = 0.22f,
        )
    }

    val effectiveTint = if (contrastHaloColor != null) {
        // Per-region contrast already evaluated against exact wallpaper patch; run final Bedtime/night floor guard
        resolveAdaptiveColor(
            baseColor = tint,
            backgroundLuminance = if (tint.luminance() >= 0.5f) 0.18f else 0.78f,
            adaptive = adaptiveContrast,
            allowLightSurfaceDeepening = false,
        )
    } else {
        val bgLuma = if (useGlass) {
            surfacePalette.effectiveLuminance
        } else if (isLightWallpaper) {
            0.78f
        } else {
            0.18f
        }
        resolveAdaptiveColor(
            baseColor = tint,
            backgroundLuminance = bgLuma,
            adaptive = adaptiveContrast,
            allowLightSurfaceDeepening = isLightWallpaper || (useGlass && surfacePalette.isLightSurface),
        )
    }

    val grayscaleFilter = remember(adaptiveContrast.isOverrideActive) {
        val saturationMatrix = ColorMatrix().apply { setToSaturation(0f) }
        val liftBias = if (adaptiveContrast.isOverrideActive) 22f else 10f
        val contrastScale = if (adaptiveContrast.isOverrideActive) 1.18f else 1.12f
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                contrastScale, 0f, 0f, 0f, liftBias,
                0f, contrastScale, 0f, 0f, liftBias,
                0f, 0f, contrastScale, 0f, liftBias,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        saturationMatrix.timesAssign(contrastMatrix)
        ColorFilter.colorMatrix(saturationMatrix)
    }

    val tintedBitmapFilter = remember(effectiveTint, tintBitmap) {
        if (!tintBitmap) {
            null
        } else {
            monochromeTintColorFilter(effectiveTint)
        }
    }

    val activeFilter = when {
        isPaused -> grayscaleFilter
        tintedBitmapFilter != null -> tintedBitmapFilter
        monochrome && packBitmap == null -> grayscaleFilter
        else -> null
    }
    val isDarkTint = effectiveTint.luminance() < 0.35f
    val glassFillColor = when {
        contrastHaloColor != null && isDarkTint -> Color.White.copy(alpha = 0.18f)
        surfacePalette.isLightSurface && !adaptiveContrast.isOverrideActive -> Color.White.copy(alpha = 0.24f)
        else -> surfacePalette.cardColor.copy(alpha = 0.38f)
    }
    val glassBorderColor = when {
        contrastHaloColor != null && isDarkTint -> Color.Black.copy(alpha = 0.22f)
        else -> surfacePalette.borderColor
    }

    val finalEffectiveTint = if (adaptiveContrast.isOverrideActive && !useGlass && tint == VeilSilver) {
        Color.White
    } else {
        effectiveTint
    }

    val iconAlpha = if (isPaused) 0.45f else 1f
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        val containerShape = RoundedCornerShape(size * 0.28f)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(containerShape)
                .then(
                    if (useGlass) {
                        Modifier
                            .background(glassFillColor)
                            .border(0.75.dp, glassBorderColor, containerShape)
                    } else {
                        Modifier
                    },
                )
                .padding(if (useGlass) size * 0.14f else 0.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (effectiveBitmap != null) {
                if (showTightShadow) {
                    Image(
                        bitmap = effectiveBitmap,
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .offset(y = 0.9.dp)
                            .clip(RoundedCornerShape(size * 0.18f)),
                        contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.tint(
                            color = Color.Black.copy(alpha = 0.72f),
                            blendMode = BlendMode.SrcIn,
                        ),
                    )
                }
                Image(
                    bitmap = effectiveBitmap,
                    contentDescription = app?.label,
                    alpha = iconAlpha,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(size * 0.18f)),
                    contentScale = ContentScale.Fit,
                    colorFilter = activeFilter,
                )
            } else {
                if (showTightShadow) {
                    Icon(
                        imageVector = Icons.Outlined.Apps,
                        contentDescription = null,
                        tint = Color.Black.copy(alpha = 0.72f * iconAlpha),
                        modifier = Modifier
                            .size(size * 0.62f)
                            .offset(y = 0.9.dp),
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.Apps,
                    contentDescription = app?.label,
                    tint = finalEffectiveTint.copy(alpha = finalEffectiveTint.alpha * iconAlpha),
                    modifier = Modifier.size(size * 0.62f),
                )
            }
        }

        if (app?.isWorkProfile == true) {
            val badgeAccent = if (isPaused) VeilSilver.copy(alpha = 0.55f) else VeilIceCyan
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .size(size * 0.42f)
                    .clip(CircleShape)
                    .background(Color(0xE60B0E14))
                    .border(0.75.dp, badgeAccent.copy(alpha = if (isPaused) 0.45f else 0.7f), CircleShape)
                    .padding(2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.WorkOutline,
                    contentDescription = stringResource(R.string.cd_work_badge),
                    tint = badgeAccent,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

fun monochromeTintColorFilter(color: Color): ColorFilter {
    val lumaMatrix = ColorMatrix().apply { setToSaturation(0f) }
    val tintMatrix = ColorMatrix(
        floatArrayOf(
            color.red, 0f, 0f, 0f, 0f,
            0f, color.green, 0f, 0f, 0f,
            0f, 0f, color.blue, 0f, 0f,
            0f, 0f, 0f, color.alpha, 0f,
        ),
    )
    tintMatrix.timesAssign(lumaMatrix)
    return ColorFilter.colorMatrix(tintMatrix)
}

fun folderIconTintOverride(
    overrideMode: String,
    fallback: Color,
): Color = when (overrideMode) {
    FolderIconColorOverride.WHITE -> Color(0xFFF6F9FC)
    FolderIconColorOverride.BLACK -> Color(0xFF0A0D12)
    else -> fallback
}

fun folderIconColorFilter(overrideMode: String): ColorFilter? = when (overrideMode) {
    FolderIconColorOverride.WHITE -> {
        val luma = ColorMatrix().apply { setToSaturation(0f) }
        val lift = ColorMatrix(
            floatArrayOf(
                0.35f, 0f, 0f, 0f, 165f,
                0f, 0.35f, 0f, 0f, 165f,
                0f, 0f, 0.35f, 0f, 165f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        lift.timesAssign(luma)
        ColorFilter.colorMatrix(lift)
    }
    FolderIconColorOverride.BLACK -> {
        val luma = ColorMatrix().apply { setToSaturation(0f) }
        val crush = ColorMatrix(
            floatArrayOf(
                0.13f, 0f, 0f, 0f, 0f,
                0f, 0.13f, 0f, 0f, 0f,
                0f, 0f, 0.13f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        crush.timesAssign(luma)
        ColorFilter.colorMatrix(crush)
    }
    else -> null
}

fun resolveFolderEffectiveTint(
    followGlobalColor: Boolean,
    globalOverrideMode: String,
    customColor: Color,
): Color = if (followGlobalColor) {
    folderIconTintOverride(globalOverrideMode, customColor)
} else {
    customColor
}

fun resolveFolderPackColorFilter(
    followGlobalColor: Boolean,
    globalOverrideMode: String,
    customColorArgb: Long?,
): ColorFilter? = if (followGlobalColor) {
    folderIconColorFilter(globalOverrideMode)
} else {
    when (customColorArgb) {
        com.example.model.FolderIconPalette.BLACK_ARGB -> folderIconColorFilter(FolderIconColorOverride.BLACK)
        else -> null
    }
}

fun folderIconForKey(iconKey: String): ImageVector = when (iconKey) {
    FolderIconKey.MUSIC -> Icons.Outlined.MusicNote
    FolderIconKey.HOME -> Icons.Outlined.Home
    FolderIconKey.SOCIAL -> Icons.Outlined.Groups
    FolderIconKey.SHOPPING -> Icons.Outlined.ShoppingCart
    FolderIconKey.WELLNESS -> Icons.Outlined.Spa
    FolderIconKey.FINANCE -> Icons.Outlined.MonetizationOn
    FolderIconKey.TOOLS -> Icons.Outlined.Build
    FolderIconKey.WORK -> Icons.Outlined.WorkOutline
    FolderIconKey.MEDIA -> Icons.Outlined.PlayCircle
    FolderIconKey.GAMES -> Icons.Outlined.SportsEsports
    FolderIconKey.CAMERA -> Icons.Outlined.PhotoCamera
    FolderIconKey.NEWS -> Icons.Outlined.Newspaper
    FolderIconKey.TRAVEL -> Icons.Outlined.Flight
    FolderIconKey.FOOD -> Icons.Outlined.Restaurant
    FolderIconKey.FITNESS -> Icons.Outlined.FitnessCenter
    FolderIconKey.READING -> Icons.Outlined.MenuBook
    FolderIconKey.CHAT -> Icons.Outlined.Forum
    FolderIconKey.MAIL -> Icons.Outlined.MailOutline
    FolderIconKey.CLOUD -> Icons.Outlined.CloudQueue
    FolderIconKey.HEART -> Icons.Outlined.FavoriteBorder
    FolderIconKey.STAR -> Icons.Outlined.StarBorder
    FolderIconKey.SECURITY -> Icons.Outlined.Shield
    FolderIconKey.CODE -> Icons.Outlined.Terminal
    FolderIconKey.UTILITIES_WRENCH_SLIDER -> CustomFolderIcons.WrenchSlider
    FolderIconKey.HEALTH_ECG -> CustomFolderIcons.HeartEcg
    FolderIconKey.ENTERTAINMENT_HEADPHONES -> CustomFolderIcons.HeadphonesWave
    FolderIconKey.SOCIAL_CHAT_BUBBLES -> CustomFolderIcons.ChatBubbles
    FolderIconKey.SOCIAL_DUAL_USERS -> CustomFolderIcons.DualUsers
    FolderIconKey.FINANCE_BANK_CARD -> CustomFolderIcons.BankCard
    FolderIconKey.FINANCE_CARDS_GROWTH -> CustomFolderIcons.CardsGrowth
    FolderIconKey.WORK_BRIEFCASE_OUTLINE -> CustomFolderIcons.BriefcaseOutline
    FolderIconKey.WORK_DOCUMENT_FOLDER -> CustomFolderIcons.DocumentFolder
    FolderIconKey.CALENDAR -> Icons.Outlined.CalendarMonth
    else -> Icons.Outlined.Folder
}

@Composable
fun FolderVectorGlyph(
    iconKey: String,
    useFilledColor: Boolean,
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shadowTint: Color? = null,
) {
    if (useFilledColor) {
        Image(
            imageVector = filledFolderIconForKey(iconKey),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = modifier,
        )
    } else {
        val vector = folderIconForKey(iconKey)
        if (shadowTint != null) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = vector,
                    contentDescription = null,
                    tint = shadowTint,
                    modifier = modifier.offset(y = 0.8.dp),
                )
                Icon(
                    imageVector = vector,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = modifier,
                )
            }
        } else {
            Icon(
                imageVector = vector,
                contentDescription = contentDescription,
                tint = tint,
                modifier = modifier,
            )
        }
    }
}
