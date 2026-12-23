package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.model.AnalogClockColorMode
import com.example.model.AnalogClockStyleId
import com.example.ui.theme.ADAPTIVE_CONTRAST_ANIMATION_MS
import com.example.ui.theme.ADAPTIVE_LIGHT_WALLPAPER_THRESHOLD
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.AdaptiveDayCharcoal
import com.example.ui.theme.AdaptiveNightSoftWhite
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalGlobalFontScale
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalWallpaperPrimaryColor
import com.example.ui.theme.LocalWallpaperTint
import com.example.ui.theme.rememberEffectiveWallpaperLuminance
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val AnalogAutoLightRing = Color(0xFFF5F7FA)
private val AnalogAutoLightTicks = Color(0xFFE5EAF2)
private val AnalogAutoLightHands = Color(0xFFFFFFFF)
private val AnalogAutoLightSecond = Color(0xFFD0D9E6)

private val AnalogAutoDarkRing = AdaptiveDayCharcoal
private val AnalogAutoDarkTicks = Color(0xFF23272E)
private val AnalogAutoDarkHands = Color(0xFF111316)
private val AnalogAutoDarkSecond = Color(0xFF3E4652)

private val AnalogNightSoftRing = AdaptiveNightSoftWhite
private val AnalogNightSoftTicks = Color(0xFFE6ECF5)
private val AnalogNightSoftHands = Color(0xFFF8FAFC)
private val AnalogNightSoftSecond = Color(0xFFCBD5E1)

private val AnalogLightInkShadow = Color.Black.copy(alpha = 0.56f)
private val AnalogDarkInkShadow = Color.White.copy(alpha = 0.42f)

private const val ANALOG_MIN_CONTRAST_RATIO = 4.2

private val KNOWN_CLOCK_PACKAGES = listOf(
    "com.google.android.deskclock",
    "com.android.deskclock",
    "com.sec.android.app.clockpackage",
    "com.oneplus.deskclock",
    "com.oplus.alarmclock",
    "com.miui.clock",
    "com.sonyericsson.organizer",
    "com.htc.android.worldclock",
    "com.asus.deskclock",
    "com.motorola.blur.alarmclock",
)

@Immutable
internal data class AnalogClockPalette(
    val ringColor: Color,
    val ringHighlightColor: Color,
    val ringShadowColor: Color,
    val tickColor: Color,
    val hourHandColor: Color,
    val minuteHandColor: Color,
    val secondHandColor: Color,
    val pivotColor: Color,
    val shadowColor: Color,
    val isNightContrastActive: Boolean,
    val isLightInk: Boolean,
)

/**
 * Ensures [candidate] achieves at least [minContrastRatio] against a neutral gray background
 * representing [backgroundLuminance] by nudging HSL lightness in the preferred direction.
 */
private fun enforceAnalogContrastFloor(
    candidate: Color,
    backgroundLuminance: Float,
    preferLightInk: Boolean,
    minContrastRatio: Double = ANALOG_MIN_CONTRAST_RATIO,
): Color {
    val bgL = backgroundLuminance.coerceIn(0f, 1f)
    val bgGray = (bgL * 255f).toInt().coerceIn(0, 255)
    val bgArgb = android.graphics.Color.rgb(bgGray, bgGray, bgGray)

    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(candidate.copy(alpha = 1f).toArgb(), hsl)

    repeat(24) {
        val currentArgb = ColorUtils.HSLToColor(hsl)
        if (ColorUtils.calculateContrast(currentArgb, bgArgb) >= minContrastRatio) {
            return Color(currentArgb).copy(alpha = 1f)
        }
        hsl[2] = if (preferLightInk) {
            (hsl[2] + 0.04f).coerceAtMost(0.97f)
        } else {
            (hsl[2] - 0.04f).coerceAtLeast(0.05f)
        }
    }

    return if (preferLightInk) AnalogNightSoftHands else AnalogAutoDarkHands
}

internal fun resolveAnalogClockPalette(
    colorMode: String,
    wallpaperLuminance: Float,
    wallpaperPrimaryColor: Color,
    wallpaperTintColor: Color,
    veilAccentColor: Color,
    adaptive: AdaptiveContrastState,
    forceLightPreviewInk: Boolean = false,
): AnalogClockPalette {
    val safeMode = AnalogClockColorMode.normalize(colorMode)
    val effectiveLuma = if (forceLightPreviewInk) 0.16f else wallpaperLuminance.coerceIn(0f, 1f)
    val isNightActive = !forceLightPreviewInk &&
        (adaptive.isOverrideActive || adaptive.brightnessPercent < 15)
    val isLightWallpaper = !forceLightPreviewInk && !isNightActive &&
        effectiveLuma > ADAPTIVE_LIGHT_WALLPAPER_THRESHOLD

    if (isNightActive) {
        val ring = if (safeMode == AnalogClockColorMode.DYNAMIC) {
            enforceAnalogContrastFloor(
                candidate = lerp(AnalogNightSoftRing, veilAccentColor, 0.18f),
                backgroundLuminance = minOf(effectiveLuma, 0.18f),
                preferLightInk = true,
                minContrastRatio = 7.0,
            )
        } else {
            AnalogNightSoftRing
        }
        val second = if (safeMode == AnalogClockColorMode.DYNAMIC) {
            enforceAnalogContrastFloor(
                candidate = lerp(AnalogNightSoftSecond, veilAccentColor, 0.30f),
                backgroundLuminance = minOf(effectiveLuma, 0.18f),
                preferLightInk = true,
                minContrastRatio = 5.5,
            )
        } else {
            AnalogNightSoftSecond
        }
        return AnalogClockPalette(
            ringColor = ring,
            ringHighlightColor = Color.White,
            ringShadowColor = Color(0xFFB6C2D4),
            tickColor = AnalogNightSoftTicks,
            hourHandColor = AnalogNightSoftHands,
            minuteHandColor = AnalogNightSoftHands,
            secondHandColor = second,
            pivotColor = AnalogNightSoftHands,
            shadowColor = Color.Black.copy(alpha = 0.62f),
            isNightContrastActive = true,
            isLightInk = true,
        )
    }

    if (safeMode == AnalogClockColorMode.DYNAMIC) {
        val preferLight = !isLightWallpaper
        val blendedAccent = lerp(wallpaperPrimaryColor.copy(alpha = 1f), veilAccentColor.copy(alpha = 1f), 0.45f)
        val tintBase = lerp(wallpaperTintColor.copy(alpha = 1f), blendedAccent, 0.50f)

        val ring = enforceAnalogContrastFloor(
            candidate = lerp(tintBase, if (preferLight) AnalogAutoLightRing else AnalogAutoDarkRing, 0.30f),
            backgroundLuminance = effectiveLuma,
            preferLightInk = preferLight,
        )
        val hands = enforceAnalogContrastFloor(
            candidate = lerp(blendedAccent, if (preferLight) AnalogAutoLightHands else AnalogAutoDarkHands, 0.52f),
            backgroundLuminance = effectiveLuma,
            preferLightInk = preferLight,
        )
        val ticks = enforceAnalogContrastFloor(
            candidate = lerp(tintBase, if (preferLight) AnalogAutoLightTicks else AnalogAutoDarkTicks, 0.44f),
            backgroundLuminance = effectiveLuma,
            preferLightInk = preferLight,
        )
        val second = enforceAnalogContrastFloor(
            candidate = blendedAccent,
            backgroundLuminance = effectiveLuma,
            preferLightInk = preferLight,
        )
        val ringHi = enforceAnalogContrastFloor(
            candidate = lerp(ring, Color.White, if (preferLight) 0.48f else 0.18f),
            backgroundLuminance = effectiveLuma,
            preferLightInk = preferLight,
            minContrastRatio = 3.2,
        )
        val ringLo = lerp(ring, Color.Black, if (preferLight) 0.22f else 0.34f)
        return AnalogClockPalette(
            ringColor = ring,
            ringHighlightColor = ringHi,
            ringShadowColor = ringLo,
            tickColor = ticks,
            hourHandColor = hands,
            minuteHandColor = hands,
            secondHandColor = second,
            pivotColor = hands,
            shadowColor = if (preferLight) AnalogLightInkShadow else AnalogDarkInkShadow,
            isNightContrastActive = false,
            isLightInk = preferLight,
        )
    }

    return if (isLightWallpaper) {
        AnalogClockPalette(
            ringColor = AnalogAutoDarkRing,
            ringHighlightColor = Color(0xFF4B5563),
            ringShadowColor = Color(0xFF0A0C0F),
            tickColor = AnalogAutoDarkTicks,
            hourHandColor = AnalogAutoDarkHands,
            minuteHandColor = AnalogAutoDarkHands,
            secondHandColor = AnalogAutoDarkSecond,
            pivotColor = AnalogAutoDarkHands,
            shadowColor = AnalogDarkInkShadow,
            isNightContrastActive = false,
            isLightInk = false,
        )
    } else {
        AnalogClockPalette(
            ringColor = AnalogAutoLightRing,
            ringHighlightColor = Color.White,
            ringShadowColor = Color(0xFFA8B3C2),
            tickColor = AnalogAutoLightTicks,
            hourHandColor = AnalogAutoLightHands,
            minuteHandColor = AnalogAutoLightHands,
            secondHandColor = AnalogAutoLightSecond,
            pivotColor = AnalogAutoLightHands,
            shadowColor = AnalogLightInkShadow,
            isNightContrastActive = false,
            isLightInk = true,
        )
    }
}

fun openSystemClockApp(context: Context) {
    val launched = runCatching {
        val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)
    if (launched) return

    val categoryLaunched = runCatching {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory("android.intent.category.APP_CLOCK")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)
    if (categoryLaunched) return

    for (pkg in KNOWN_CLOCK_PACKAGES) {
        val launchIntent = runCatching {
            context.packageManager.getLaunchIntentForPackage(pkg)
        }.getOrNull() ?: continue
        val ok = runCatching {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
        if (ok) return
    }

    Toast.makeText(context, R.string.error_open_clock_app, Toast.LENGTH_SHORT).show()
}

@Composable
fun AnalogClockWidget(
    styleId: String = AnalogClockStyleId.MINIMAL_DOTS,
    colorMode: String = AnalogClockColorMode.AUTO,
    showSecondHand: Boolean = false,
    boundsInScreen: Rect = Rect.Zero,
    forceLightPreviewInk: Boolean = false,
    interactive: Boolean = true,
    allowLiveTick: Boolean = interactive,
    onTap: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val adaptive = LocalAdaptiveContrast.current
    val wallpaperPrimary = LocalWallpaperPrimaryColor.current
    val wallpaperTint = LocalWallpaperTint.current
    val veilAccent = LocalVeilAccent.current

    val safeStyle = AnalogClockStyleId.normalize(styleId)
    val safeColorMode = AnalogClockColorMode.normalize(colorMode)

    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isForegroundInteractive by com.example.ui.rememberIsForegroundInteractive()
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isResumed, isForegroundInteractive, showSecondHand, allowLiveTick) {
        nowMs = System.currentTimeMillis()
        if (!allowLiveTick || !isResumed || !isForegroundInteractive) return@LaunchedEffect
        while (true) {
            val current = System.currentTimeMillis()
            nowMs = current
            val stepMs = if (showSecondHand) {
                (1000L - (current % 1000L)).coerceIn(50L, 1000L)
            } else {
                (60_000L - (current % 60_000L)).coerceIn(250L, 60_000L)
            }
            delay(stepMs)
        }
    }

    val sampledLuma = if (forceLightPreviewInk) {
        0.16f
    } else {
        rememberEffectiveWallpaperLuminance(
            boundsInScreen = boundsInScreen,
            adaptive = adaptive,
        )
    }

    val targetPalette = remember(
        safeColorMode,
        sampledLuma,
        wallpaperPrimary,
        wallpaperTint,
        veilAccent,
        adaptive,
        forceLightPreviewInk,
    ) {
        resolveAnalogClockPalette(
            colorMode = safeColorMode,
            wallpaperLuminance = sampledLuma,
            wallpaperPrimaryColor = wallpaperPrimary,
            wallpaperTintColor = wallpaperTint,
            veilAccentColor = veilAccent,
            adaptive = adaptive,
            forceLightPreviewInk = forceLightPreviewInk,
        )
    }

    val animSpec = tween<Color>(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS)
    val ringColor by animateColorAsState(targetPalette.ringColor, animSpec, label = "analog_ring")
    val ringHiColor by animateColorAsState(targetPalette.ringHighlightColor, animSpec, label = "analog_ring_hi")
    val ringLoColor by animateColorAsState(targetPalette.ringShadowColor, animSpec, label = "analog_ring_lo")
    val tickColor by animateColorAsState(targetPalette.tickColor, animSpec, label = "analog_ticks")
    val hourColor by animateColorAsState(targetPalette.hourHandColor, animSpec, label = "analog_hour")
    val minuteColor by animateColorAsState(targetPalette.minuteHandColor, animSpec, label = "analog_minute")
    val secondColor by animateColorAsState(targetPalette.secondHandColor, animSpec, label = "analog_second")
    val pivotColor by animateColorAsState(targetPalette.pivotColor, animSpec, label = "analog_pivot")
    val shadowColor by animateColorAsState(targetPalette.shadowColor, animSpec, label = "analog_shadow")

    val calendar = remember(nowMs) {
        Calendar.getInstance().apply { timeInMillis = nowMs }
    }
    val seconds = calendar.get(Calendar.SECOND)
    val minutes = calendar.get(Calendar.MINUTE)
    val hours = calendar.get(Calendar.HOUR)

    val formattedTime = remember(nowMs / 60_000L) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(nowMs))
    }
    val clockDescription = stringResource(R.string.cd_analog_clock_widget, formattedTime)

    val secondAngleDeg = seconds * 6f
    val minuteAngleDeg = (minutes + if (showSecondHand) seconds / 60f else 0f) * 6f
    val hourAngleDeg = ((hours % 12) + minutes / 60f) * 30f

    val densityPx = density.density
    val isNightBoost = targetPalette.isNightContrastActive
    val globalFontScale = LocalGlobalFontScale.current

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .wrapContentSize()
            .testTag("analog_clock_widget"),
    ) {
        val hasBoundedHeight = constraints.hasBoundedHeight && maxHeight.value.isFinite() && maxHeight > 0.dp
        val safeMaxWidth = maxWidth.takeIf { it.value.isFinite() && it >= 1.dp } ?: 168.dp
        val safeMaxHeight = maxHeight.takeIf { it.value.isFinite() && it >= 1.dp } ?: 168.dp
        val naturalDiameterDp = 168f
        val responsiveScale = computeResponsiveWidgetScale(
            maxWidth = safeMaxWidth,
            maxHeight = safeMaxHeight,
            hasBoundedHeight = hasBoundedHeight,
            baselineWidthDp = naturalDiameterDp,
            baselineHeightDp = naturalDiameterDp,
            userFontScale = globalFontScale,
            minGeometryScale = 0.35f,
            minFinalScale = 0.30f,
        )
        val maxFitDp = (if (hasBoundedHeight) minOf(safeMaxWidth, safeMaxHeight) else safeMaxWidth)
            .coerceAtLeast(1.dp)
        val minDiameter = minOf(48.dp, maxFitDp).coerceAtLeast(1.dp)
        val targetDiameter = minOf((naturalDiameterDp * responsiveScale).safePositiveDp(naturalDiameterDp, min = 1f), maxFitDp)
            .coerceAtLeast(minDiameter)

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(targetDiameter)
                .aspectRatio(1f)
                .clip(CircleShape)
                .then(
                    if (interactive) {
                        Modifier
                            .semantics { contentDescription = clockDescription }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                                onClick = {
                                    if (onTap != null) onTap() else openSystemClockApp(context)
                                },
                            )
                    } else {
                        Modifier
                    },
                )
                .testTag("analog_clock_face_$safeStyle"),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (!size.width.isFinite() || !size.height.isFinite() || size.minDimension <= 2f) {
                    return@Canvas
                }
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val maxR = (size.minDimension * 0.5f).coerceAtLeast(1f)
                val shadowShift = Offset(0f, maxR * 0.016f)

                when (safeStyle) {
                    AnalogClockStyleId.MINIMAL_DOTS -> {
                        drawMinimalDotsClock(
                            center = center,
                            maxR = maxR,
                            shadowShift = shadowShift,
                            ringColor = ringColor,
                            tickColor = tickColor,
                            hourColor = hourColor,
                            minuteColor = minuteColor,
                            secondColor = secondColor,
                            pivotColor = pivotColor,
                            shadowColor = shadowColor,
                            hourAngleDeg = hourAngleDeg,
                            minuteAngleDeg = minuteAngleDeg,
                            secondAngleDeg = secondAngleDeg,
                            showSecondHand = showSecondHand,
                            isNightBoost = isNightBoost,
                            densityPx = densityPx,
                        )
                    }

                    AnalogClockStyleId.OUTLINE_TICKS -> {
                        drawOutlineTicksClock(
                            center = center,
                            maxR = maxR,
                            shadowShift = shadowShift,
                            ringColor = ringColor,
                            tickColor = tickColor,
                            hourColor = hourColor,
                            minuteColor = minuteColor,
                            secondColor = secondColor,
                            pivotColor = pivotColor,
                            shadowColor = shadowColor,
                            hourAngleDeg = hourAngleDeg,
                            minuteAngleDeg = minuteAngleDeg,
                            secondAngleDeg = secondAngleDeg,
                            showSecondHand = showSecondHand,
                            isNightBoost = isNightBoost,
                            densityPx = densityPx,
                        )
                    }

                    AnalogClockStyleId.TAPERED_CLASSIC -> {
                        drawTaperedClassicClock(
                            center = center,
                            maxR = maxR,
                            shadowShift = shadowShift,
                            ringColor = ringColor,
                            ringHiColor = ringHiColor,
                            ringLoColor = ringLoColor,
                            tickColor = tickColor,
                            hourColor = hourColor,
                            minuteColor = minuteColor,
                            secondColor = secondColor,
                            pivotColor = pivotColor,
                            shadowColor = shadowColor,
                            hourAngleDeg = hourAngleDeg,
                            minuteAngleDeg = minuteAngleDeg,
                            secondAngleDeg = secondAngleDeg,
                            showSecondHand = showSecondHand,
                            isNightBoost = isNightBoost,
                            densityPx = densityPx,
                        )
                    }

                    else -> {
                        drawSlimMinimalClock(
                            center = center,
                            maxR = maxR,
                            shadowShift = shadowShift,
                            ringColor = ringColor,
                            tickColor = tickColor,
                            hourColor = hourColor,
                            minuteColor = minuteColor,
                            secondColor = secondColor,
                            pivotColor = pivotColor,
                            shadowColor = shadowColor,
                            hourAngleDeg = hourAngleDeg,
                            minuteAngleDeg = minuteAngleDeg,
                            secondAngleDeg = secondAngleDeg,
                            showSecondHand = showSecondHand,
                            isNightBoost = isNightBoost,
                            densityPx = densityPx,
                        )
                    }
                }
            }
        }
    }
}

private fun angleToPoint(center: Offset, radius: Float, angleDegClockwiseFrom12: Float): Offset {
    val rad = (angleDegClockwiseFrom12 - 90f) * (PI / 180.0)
    return Offset(
        x = center.x + (cos(rad) * radius).toFloat(),
        y = center.y + (sin(rad) * radius).toFloat(),
    )
}

/**
 * Style 1: Thick circular outer ring, 12 circular hour dots, rounded-cap solid hands, solid center pivot.
 * Strictly transparent interior, zero red dot.
 */
private fun DrawScope.drawMinimalDotsClock(
    center: Offset,
    maxR: Float,
    shadowShift: Offset,
    ringColor: Color,
    tickColor: Color,
    hourColor: Color,
    minuteColor: Color,
    secondColor: Color,
    pivotColor: Color,
    shadowColor: Color,
    hourAngleDeg: Float,
    minuteAngleDeg: Float,
    secondAngleDeg: Float,
    showSecondHand: Boolean,
    isNightBoost: Boolean,
    densityPx: Float,
) {
    val ringStroke = maxOf(maxR * 0.095f, if (isNightBoost) 2.2f * densityPx else 1.5f * densityPx)
    val ringR = ((maxR * 0.96f) - ringStroke * 0.5f).coerceAtLeast(1f)
    val dotOrbitR = maxR * 0.74f
    val dotR = maxR * 0.044f
    val cardinalDotR = maxR * 0.052f

    // Soft drop shadow behind ring
    drawCircle(
        color = shadowColor,
        radius = ringR,
        center = center + shadowShift,
        style = Stroke(width = ringStroke * 1.06f),
    )
    // Outer ring (transparent interior)
    drawCircle(
        color = ringColor,
        radius = ringR,
        center = center,
        style = Stroke(width = ringStroke),
    )

    // 12 circular hour dots
    for (i in 0 until 12) {
        val deg = i * 30f
        val pt = angleToPoint(center, dotOrbitR, deg)
        val r = if (i % 3 == 0) cardinalDotR else dotR
        drawCircle(
            color = shadowColor,
            radius = r,
            center = pt + shadowShift * 0.85f,
        )
        drawCircle(
            color = tickColor,
            radius = r,
            center = pt,
        )
    }

    val hourStroke = maxOf(maxR * 0.078f, if (isNightBoost) 2.4f * densityPx else 1.5f * densityPx)
    val minuteStroke = maxOf(maxR * 0.058f, if (isNightBoost) 2.0f * densityPx else 1.2f * densityPx)
    val hourEnd = angleToPoint(center, maxR * 0.46f, hourAngleDeg)
    val minuteEnd = angleToPoint(center, maxR * 0.65f, minuteAngleDeg)

    // Shadows
    drawLine(
        color = shadowColor,
        start = center + shadowShift,
        end = hourEnd + shadowShift,
        strokeWidth = hourStroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = shadowColor,
        start = center + shadowShift,
        end = minuteEnd + shadowShift,
        strokeWidth = minuteStroke,
        cap = StrokeCap.Round,
    )

    // Solid rounded-cap hands
    drawLine(
        color = hourColor,
        start = center,
        end = hourEnd,
        strokeWidth = hourStroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = minuteColor,
        start = center,
        end = minuteEnd,
        strokeWidth = minuteStroke,
        cap = StrokeCap.Round,
    )

    if (showSecondHand) {
        drawThinSecondHand(
            center = center,
            maxR = maxR,
            shadowShift = shadowShift,
            angleDeg = secondAngleDeg,
            lengthFactor = 0.72f,
            tailFactor = 0.14f,
            strokeWidth = maxOf(maxR * 0.018f, if (isNightBoost) 1.5f * densityPx else 1.0f * densityPx),
            handColor = secondColor,
            shadowColor = shadowColor,
        )
    }

    // Solid center pivot
    val pivotR = maxR * 0.074f
    drawCircle(color = shadowColor, radius = pivotR, center = center + shadowShift * 0.75f)
    drawCircle(color = pivotColor, radius = pivotR, center = center)
}

/**
 * Style 2: Medium circular outer ring, 12 pill-shaped tick marks, hollow/outlined rounded-cap hands,
 * hollow center pivot. Strictly transparent interior, zero red dot.
 */
private fun DrawScope.drawOutlineTicksClock(
    center: Offset,
    maxR: Float,
    shadowShift: Offset,
    ringColor: Color,
    tickColor: Color,
    hourColor: Color,
    minuteColor: Color,
    secondColor: Color,
    pivotColor: Color,
    shadowColor: Color,
    hourAngleDeg: Float,
    minuteAngleDeg: Float,
    secondAngleDeg: Float,
    showSecondHand: Boolean,
    isNightBoost: Boolean,
    densityPx: Float,
) {
    val ringStroke = maxOf(maxR * 0.056f, if (isNightBoost) 2.0f * densityPx else 1.4f * densityPx)
    val ringR = ((maxR * 0.96f) - ringStroke * 0.5f).coerceAtLeast(1f)
    val outlineStroke = maxOf(maxR * 0.022f, if (isNightBoost) 1.6f * densityPx else 1.15f * densityPx)

    // Outer ring shadow + ring
    drawCircle(
        color = shadowColor,
        radius = ringR,
        center = center + shadowShift,
        style = Stroke(width = ringStroke * 1.06f),
    )
    drawCircle(
        color = ringColor,
        radius = ringR,
        center = center,
        style = Stroke(width = ringStroke),
    )

    // 12 pill-shaped tick marks
    for (i in 0 until 12) {
        val deg = i * 30f
        val isCardinal = i % 3 == 0
        val innerR = maxR * (if (isCardinal) 0.71f else 0.76f)
        val outerR = maxR * 0.855f
        val tickW = maxOf(maxR * (if (isCardinal) 0.044f else 0.032f), if (isNightBoost) 1.8f * densityPx else 1.2f * densityPx)
        val start = angleToPoint(center, innerR, deg)
        val end = angleToPoint(center, outerR, deg)
        drawLine(
            color = shadowColor,
            start = start + shadowShift * 0.8f,
            end = end + shadowShift * 0.8f,
            strokeWidth = tickW,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tickColor,
            start = start,
            end = end,
            strokeWidth = tickW,
            cap = StrokeCap.Round,
        )
    }

    val pivotR = maxR * 0.072f
    // Hollow rounded-cap capsule hands starting right at the hollow pivot rim
    drawHollowRoundedHand(
        center = center,
        angleDeg = hourAngleDeg,
        startOffsetR = pivotR,
        lengthR = maxR * 0.48f,
        halfWidth = maxR * 0.042f,
        strokeWidth = outlineStroke,
        shadowShift = shadowShift,
        handColor = hourColor,
        shadowColor = shadowColor,
    )
    drawHollowRoundedHand(
        center = center,
        angleDeg = minuteAngleDeg,
        startOffsetR = pivotR,
        lengthR = maxR * 0.67f,
        halfWidth = maxR * 0.034f,
        strokeWidth = outlineStroke,
        shadowShift = shadowShift,
        handColor = minuteColor,
        shadowColor = shadowColor,
    )

    if (showSecondHand) {
        drawThinSecondHand(
            center = center,
            maxR = maxR,
            shadowShift = shadowShift,
            angleDeg = secondAngleDeg,
            lengthFactor = 0.73f,
            tailFactor = 0.14f,
            strokeWidth = maxOf(maxR * 0.017f, if (isNightBoost) 1.5f * densityPx else 1.0f * densityPx),
            handColor = secondColor,
            shadowColor = shadowColor,
            skipInnerRadius = pivotR,
        )
    }

    // Hollow center pivot (transparent interior!)
    drawCircle(
        color = shadowColor,
        radius = pivotR,
        center = center + shadowShift * 0.7f,
        style = Stroke(width = outlineStroke * 1.15f),
    )
    drawCircle(
        color = pivotColor,
        radius = pivotR,
        center = center,
        style = Stroke(width = outlineStroke * 1.15f),
    )
}

/**
 * Draws a hollow/outlined rounded-cap capsule hand whose interior stays fully transparent.
 */
private fun DrawScope.drawHollowRoundedHand(
    center: Offset,
    angleDeg: Float,
    startOffsetR: Float,
    lengthR: Float,
    halfWidth: Float,
    strokeWidth: Float,
    shadowShift: Offset,
    handColor: Color,
    shadowColor: Color,
) {
    val rad = (angleDeg - 90f) * (PI / 180.0)
    val dir = Offset(cos(rad).toFloat(), sin(rad).toFloat())
    val perp = Offset(-dir.y, dir.x)

    val pStart = center + dir * startOffsetR
    val pEnd = center + dir * lengthR

    val p1 = pStart + perp * halfWidth
    val p2 = pEnd + perp * halfWidth
    val p3 = pEnd - perp * halfWidth
    val p4 = pStart - perp * halfWidth

    val path = Path().apply {
        moveTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        // Rounded semicircle tip
        val tipCenter = pEnd
        val tipRect = Rect(
            left = tipCenter.x - halfWidth,
            top = tipCenter.y - halfWidth,
            right = tipCenter.x + halfWidth,
            bottom = tipCenter.y + halfWidth,
        )
        arcTo(
            rect = tipRect,
            startAngleDegrees = angleDeg,
            sweepAngleDegrees = -180f,
            forceMoveTo = false,
        )
        lineTo(p4.x, p4.y)
        // Rounded inner cap tucked cleanly onto the hollow pivot rim
        val baseRect = Rect(
            left = pStart.x - halfWidth,
            top = pStart.y - halfWidth,
            right = pStart.x + halfWidth,
            bottom = pStart.y + halfWidth,
        )
        arcTo(
            rect = baseRect,
            startAngleDegrees = angleDeg + 180f,
            sweepAngleDegrees = -180f,
            forceMoveTo = false,
        )
        close()
    }

    val shadowPath = Path().apply {
        addPath(path, offset = shadowShift)
    }

    drawPath(
        path = shadowPath,
        color = shadowColor,
        style = Stroke(width = strokeWidth * 1.1f, join = StrokeJoin.Round, cap = StrokeCap.Round),
    )
    drawPath(
        path = path,
        color = handColor,
        style = Stroke(width = strokeWidth, join = StrokeJoin.Round, cap = StrokeCap.Round),
    )
}

/**
 * Style 3: Medium bevel/gradient ring, 12 rounded tick marks, tapered pointed hands,
 * solid center pivot. Strictly transparent interior, zero red dot.
 */
private fun DrawScope.drawTaperedClassicClock(
    center: Offset,
    maxR: Float,
    shadowShift: Offset,
    ringColor: Color,
    ringHiColor: Color,
    ringLoColor: Color,
    tickColor: Color,
    hourColor: Color,
    minuteColor: Color,
    secondColor: Color,
    pivotColor: Color,
    shadowColor: Color,
    hourAngleDeg: Float,
    minuteAngleDeg: Float,
    secondAngleDeg: Float,
    showSecondHand: Boolean,
    isNightBoost: Boolean,
    densityPx: Float,
) {
    val ringStroke = maxOf(maxR * 0.068f, if (isNightBoost) 2.2f * densityPx else 1.6f * densityPx)
    val ringR = ((maxR * 0.955f) - ringStroke * 0.5f).coerceAtLeast(1f)

    // Drop shadow behind bezel
    drawCircle(
        color = shadowColor,
        radius = ringR,
        center = center + shadowShift * 1.05f,
        style = Stroke(width = ringStroke * 1.08f),
    )

    // Bevel/gradient outer ring (transparent interior)
    val bezelBrush = Brush.linearGradient(
        colors = listOf(ringHiColor, ringColor, ringLoColor, ringColor, ringHiColor.copy(alpha = 0.88f)),
        start = Offset(center.x - ringR, center.y - ringR),
        end = Offset(center.x + ringR, center.y + ringR),
    )
    drawCircle(
        brush = bezelBrush,
        radius = ringR,
        center = center,
        style = Stroke(width = ringStroke),
    )

    // Crisp hairline inner bevel edge
    val bevelEdgeW = maxOf(maxR * 0.012f, 0.75f * densityPx)
    drawCircle(
        color = ringLoColor.copy(alpha = 0.55f),
        radius = (ringR - ringStroke * 0.42f).coerceAtLeast(1f),
        center = center,
        style = Stroke(width = bevelEdgeW),
    )
    drawCircle(
        color = ringHiColor.copy(alpha = 0.65f),
        radius = (ringR + ringStroke * 0.36f).coerceAtLeast(1f),
        center = center,
        style = Stroke(width = bevelEdgeW),
    )

    // 12 rounded tick marks
    for (i in 0 until 12) {
        val deg = i * 30f
        val isCardinal = i % 3 == 0
        val innerR = maxR * (if (isCardinal) 0.72f else 0.77f)
        val outerR = maxR * 0.855f
        val tickW = maxOf(
            maxR * (if (isCardinal) 0.040f else 0.026f),
            if (isNightBoost) 1.8f * densityPx else 1.2f * densityPx,
        )
        val start = angleToPoint(center, innerR, deg)
        val end = angleToPoint(center, outerR, deg)
        drawLine(
            color = shadowColor,
            start = start + shadowShift * 0.85f,
            end = end + shadowShift * 0.85f,
            strokeWidth = tickW,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tickColor,
            start = start,
            end = end,
            strokeWidth = tickW,
            cap = StrokeCap.Round,
        )
    }

    // Tapered pointed hour & minute hands
    drawTaperedHand(
        center = center,
        angleDeg = hourAngleDeg,
        tipRadius = maxR * 0.51f,
        tailRadius = maxR * 0.12f,
        baseHalfWidth = maxR * 0.040f,
        shoulderHalfWidth = maxR * 0.052f,
        shoulderOffsetR = maxR * 0.11f,
        shadowShift = shadowShift,
        handColor = hourColor,
        shadowColor = shadowColor,
    )
    drawTaperedHand(
        center = center,
        angleDeg = minuteAngleDeg,
        tipRadius = maxR * 0.71f,
        tailRadius = maxR * 0.14f,
        baseHalfWidth = maxR * 0.030f,
        shoulderHalfWidth = maxR * 0.040f,
        shoulderOffsetR = maxR * 0.12f,
        shadowShift = shadowShift,
        handColor = minuteColor,
        shadowColor = shadowColor,
    )

    if (showSecondHand) {
        drawThinSecondHand(
            center = center,
            maxR = maxR,
            shadowShift = shadowShift,
            angleDeg = secondAngleDeg,
            lengthFactor = 0.76f,
            tailFactor = 0.17f,
            strokeWidth = maxOf(maxR * 0.015f, if (isNightBoost) 1.4f * densityPx else 0.95f * densityPx),
            handColor = secondColor,
            shadowColor = shadowColor,
        )
    }

    // Solid center pivot with subtle metallic rim (no red dot)
    val pivotR = maxR * 0.064f
    drawCircle(color = shadowColor, radius = pivotR, center = center + shadowShift * 0.75f)
    drawCircle(color = pivotColor, radius = pivotR, center = center)
    drawCircle(
        color = ringLoColor.copy(alpha = 0.35f),
        radius = pivotR * 0.52f,
        center = center,
        style = Stroke(width = maxOf(maxR * 0.010f, 0.7f * densityPx)),
    )
}

private fun DrawScope.drawTaperedHand(
    center: Offset,
    angleDeg: Float,
    tipRadius: Float,
    tailRadius: Float,
    baseHalfWidth: Float,
    shoulderHalfWidth: Float,
    shoulderOffsetR: Float,
    shadowShift: Offset,
    handColor: Color,
    shadowColor: Color,
) {
    val rad = (angleDeg - 90f) * (PI / 180.0)
    val dir = Offset(cos(rad).toFloat(), sin(rad).toFloat())
    val perp = Offset(-dir.y, dir.x)

    val tip = center + dir * tipRadius
    val tail = center - dir * tailRadius
    val shoulderRight = center + dir * shoulderOffsetR + perp * shoulderHalfWidth
    val shoulderLeft = center + dir * shoulderOffsetR - perp * shoulderHalfWidth
    val tailRight = tail + perp * (baseHalfWidth * 0.62f)
    val tailLeft = tail - perp * (baseHalfWidth * 0.62f)

    val path = Path().apply {
        moveTo(tailLeft.x, tailLeft.y)
        lineTo(shoulderLeft.x, shoulderLeft.y)
        lineTo(tip.x, tip.y)
        lineTo(shoulderRight.x, shoulderRight.y)
        lineTo(tailRight.x, tailRight.y)
        close()
    }
    val shadowPath = Path().apply {
        addPath(path, offset = shadowShift)
    }
    drawPath(path = shadowPath, color = shadowColor)
    drawPath(path = path, color = handColor)
}

/**
 * Style 4: Ultra-thin outer ring, 12 slim short hour ticks, slender straight hands,
 * minimal center pivot. Stroke widths gently lift in Adaptive Night Contrast so thin lines
 * stay crisply legible below 15% brightness or in Bedtime Mode.
 */
private fun DrawScope.drawSlimMinimalClock(
    center: Offset,
    maxR: Float,
    shadowShift: Offset,
    ringColor: Color,
    tickColor: Color,
    hourColor: Color,
    minuteColor: Color,
    secondColor: Color,
    pivotColor: Color,
    shadowColor: Color,
    hourAngleDeg: Float,
    minuteAngleDeg: Float,
    secondAngleDeg: Float,
    showSecondHand: Boolean,
    isNightBoost: Boolean,
    densityPx: Float,
) {
    val minThinPx = if (isNightBoost) 1.75f * densityPx else 1.0f * densityPx
    val ringStroke = maxOf(maxR * (if (isNightBoost) 0.028f else 0.018f), minThinPx)
    val ringR = ((maxR * 0.965f) - ringStroke * 0.5f).coerceAtLeast(1f)

    // Subtle shadow for busy wallpapers
    drawCircle(
        color = shadowColor,
        radius = ringR,
        center = center + shadowShift * 0.85f,
        style = Stroke(width = ringStroke * 1.45f),
    )
    // Ultra-thin outer ring (transparent interior)
    drawCircle(
        color = ringColor,
        radius = ringR,
        center = center,
        style = Stroke(width = ringStroke),
    )

    // 12 slim short hour ticks
    val tickStroke = maxOf(maxR * (if (isNightBoost) 0.024f else 0.016f), minThinPx * 0.95f)
    for (i in 0 until 12) {
        val deg = i * 30f
        val isCardinal = i % 3 == 0
        val innerR = maxR * (if (isCardinal) 0.80f else 0.835f)
        val outerR = maxR * 0.905f
        val start = angleToPoint(center, innerR, deg)
        val end = angleToPoint(center, outerR, deg)
        drawLine(
            color = shadowColor,
            start = start + shadowShift * 0.8f,
            end = end + shadowShift * 0.8f,
            strokeWidth = tickStroke * 1.35f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tickColor,
            start = start,
            end = end,
            strokeWidth = tickStroke,
            cap = StrokeCap.Round,
        )
    }

    val hourStroke = maxOf(maxR * (if (isNightBoost) 0.036f else 0.024f), minThinPx * 1.25f)
    val minuteStroke = maxOf(maxR * (if (isNightBoost) 0.028f else 0.019f), minThinPx * 1.05f)
    val hourEnd = angleToPoint(center, maxR * 0.47f, hourAngleDeg)
    val minuteEnd = angleToPoint(center, maxR * 0.70f, minuteAngleDeg)

    drawLine(
        color = shadowColor,
        start = center + shadowShift * 0.85f,
        end = hourEnd + shadowShift * 0.85f,
        strokeWidth = hourStroke * 1.3f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = shadowColor,
        start = center + shadowShift * 0.85f,
        end = minuteEnd + shadowShift * 0.85f,
        strokeWidth = minuteStroke * 1.3f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = hourColor,
        start = center,
        end = hourEnd,
        strokeWidth = hourStroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = minuteColor,
        start = center,
        end = minuteEnd,
        strokeWidth = minuteStroke,
        cap = StrokeCap.Round,
    )

    if (showSecondHand) {
        drawThinSecondHand(
            center = center,
            maxR = maxR,
            shadowShift = shadowShift,
            angleDeg = secondAngleDeg,
            lengthFactor = 0.77f,
            tailFactor = 0.14f,
            strokeWidth = maxOf(maxR * (if (isNightBoost) 0.016f else 0.011f), if (isNightBoost) 1.3f * densityPx else 0.8f * densityPx),
            handColor = secondColor,
            shadowColor = shadowColor,
        )
    }

    // Minimal center pivot
    val pivotR = maxOf(maxR * (if (isNightBoost) 0.044f else 0.036f), minThinPx * 1.15f)
    drawCircle(color = shadowColor, radius = pivotR * 1.15f, center = center + shadowShift * 0.7f)
    drawCircle(color = pivotColor, radius = pivotR, center = center)
}

private fun DrawScope.drawThinSecondHand(
    center: Offset,
    maxR: Float,
    shadowShift: Offset,
    angleDeg: Float,
    lengthFactor: Float,
    tailFactor: Float,
    strokeWidth: Float,
    handColor: Color,
    shadowColor: Color,
    skipInnerRadius: Float = 0f,
) {
    val start = if (skipInnerRadius > 0f) {
        angleToPoint(center, skipInnerRadius, angleDeg)
    } else {
        angleToPoint(center, maxR * tailFactor, angleDeg + 180f)
    }
    val end = angleToPoint(center, maxR * lengthFactor, angleDeg)
    drawLine(
        color = shadowColor,
        start = start + shadowShift * 0.7f,
        end = end + shadowShift * 0.7f,
        strokeWidth = strokeWidth * 1.25f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = handColor,
        start = start,
        end = end,
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round,
    )
}
