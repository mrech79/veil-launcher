package com.example.wallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import com.example.model.SeasonalAtmospherePreset
import com.example.model.SeasonalDynamicWeatherMapper
import com.example.model.SeasonalSlotConfig
import com.example.model.SeasonalWallpaperConfig
import com.example.model.SeasonalWeatherType
import com.example.model.WallpaperFitMode
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Android Canvas implementation of Seasonal Live Wallpaper Studio
 * supporting locked-camera default twilight mountain scene or formatted Cover/Contain photo,
 * plus 2 independent layered seasonal weather effects (Snow, Rain, Lightning, Fall Leaves, Fog).
 */
class SeasonalWallpaperEngine {

    private data class Star(
        val xNorm: Float,
        val yNorm: Float,
        val radius: Float,
        val alpha: Int,
    )

    private data class Particle(
        var x: Float,
        var y: Float,
        val depth: Float,
        val radius: Float = 2f,
        val vy: Float = 50f,
        val vxBase: Float = 0f,
        val swayAmp: Float = 20f,
        val swayFreq: Float = 1f,
        val phase: Float = 0f,
        val alpha: Float = 0.8f,
        val strokeWidth: Float = 1.5f,
        var rot: Float = 0f,
        val rotSpeed: Float = 0f,
        var flipPhase: Float = 0f,
        val flipSpeed: Float = 2f,
        val colorInt: Int = Color.WHITE,
    )

    private data class FogBank(
        var x: Float,
        val yRatio: Float,
        var radiusX: Float,
        var radiusY: Float,
        val speedFactor: Float,
        val phase: Float,
        val swirlFreq: Float,
        val swirlAmpX: Float,
        val swirlAmpY: Float,
        val waveFreq: Float,
        val alphaWeight: Float,
        val warmTint: Boolean,
    )

    private data class SunRaySpec(
        val centerXNorm: Float,
        val centerYNorm: Float,
        val halfWidthNorm: Float,
        val halfLengthNorm: Float,
        val angleDeg: Float,
        val pulseCycleSec: Float,
        val swayCycleSec: Float,
        val angleCycleSec: Float,
        val swayAmpNorm: Float,
        val angleBreathDeg: Float,
        val minAlpha: Float,
        val maxAlpha: Float,
        val phase: Float,
    )

    private data class CloudLobe(
        val dxNorm: Float,
        val dyNorm: Float,
        val rxScale: Float,
        val ryScale: Float,
        val alphaScale: Float,
        val isHighlight: Boolean = false,
    )

    private data class CloudFormation(
        val phaseX: Float,
        val speedX: Float,
        val yNorm: Float,
        val widthNorm: Float,
        val heightNorm: Float,
        val alpha: Float,
        val layerIndex: Int,
        val bobPeriodSec: Float,
        val bobPhase: Float,
        val lobes: List<CloudLobe>,
    )

    private data class GlassDropletSpec(
        val phaseOffset: Float,
        val cycleSec: Float,
        val radiusDp: Float,
        val slideDistanceDp: Float,
        val trailMaxDp: Float,
        val maxAlpha: Float,
        val wobblePhase: Float,
        val canDrip: Boolean,
        val dripStartFrac: Float,
        val hasMerger: Boolean,
        val mergeFrac: Float,
        val mergeAngleRad: Float,
    )

    private data class BoltSegment(
        val x1: Float,
        val y1: Float,
        val x2: Float,
        val y2: Float,
        val depth: Int,
    )

    private data class LightningBolt(
        val segments: List<BoltSegment>,
        var life: Float,
        val maxLife: Float,
    )

    private class LayerRuntime(
        var type: String = SeasonalWeatherType.NONE,
        var params: Map<String, Float> = emptyMap(),
        val particles: MutableList<Particle> = mutableListOf(),
        val bolts: MutableList<LightningBolt> = mutableListOf(),
        val fogBanks: MutableList<FogBank> = mutableListOf(),
        var nextBoltTimer: Float = 1.1f,
        var flashAlpha: Float = 0f,
    )

    private val slots = arrayOf(LayerRuntime(), LayerRuntime())
    private var widthPx: Int = 0
    private var heightPx: Int = 0
    private var fitMode: String = WallpaperFitMode.COVER
    private var dynamicWeatherEnabled: Boolean = false
    private var atmospherePreset: String = SeasonalAtmospherePreset.NONE
    private var isLockScreenLayer: Boolean = false
    private var duskDawnProgression: Float = 1f
    private var adaptiveNightDimmingEnabled: Boolean = false
    private var activeMediaBrightnessScore: Float? = null
    private var solarSunriseMinutes: Int = SeasonalDynamicWeatherMapper.DEFAULT_SUNRISE_MINUTES
    private var solarSunsetMinutes: Int = SeasonalDynamicWeatherMapper.DEFAULT_SUNSET_MINUTES
    private var cachedTwilightCheckMs: Long = -1L
    private var cachedLiveTwilight: DawnDuskWeights = DawnDuskWeights(0f, 0f)
    private val adaptiveNightDimmingPass = AdaptiveNightDimmingCanvasPass()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val path = Path()
    private val dstRect = RectF()
    private val srcRect = Rect()

    private val defaultStars: List<Star> = List(75) { i ->
        Star(
            xNorm = ((i * 197) % 1000) / 1000f,
            yNorm = ((i * 89) % 520) / 1000f,
            radius = if (i % 3 == 0) 1.5f else 0.9f,
            alpha = ((0.35f + ((i * 37) % 60) / 100f) * 255f).roundToInt().coerceIn(0, 255),
        )
    }

    private val leafColors = intArrayOf(
        Color.rgb(0xd9, 0x77, 0x06),
        Color.rgb(0xea, 0x58, 0x0c),
        Color.rgb(0xdc, 0x26, 0x26),
        Color.rgb(0xb4, 0x53, 0x09),
        Color.rgb(0xea, 0xb3, 0x08),
        Color.rgb(0x9a, 0x34, 0x12),
    )

    private val hazeGradientColors = IntArray(3)
    private val fogGradientStopsHaze = floatArrayOf(0f, 0.45f, 1f)
    private val fogGradientStopsPuff = floatArrayOf(0.05f, 0.5f, 1f)

    private val fogSpriteCache = HashMap<Boolean, Bitmap>(2)
    private val fogSrcRect = Rect(0, 0, FOG_SPRITE_SIZE_PX, FOG_SPRITE_SIZE_PX)
    private val fogBitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private val shaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isDither = true
    }
    private val shaderMatrix = Matrix()

    private val horizonMaskShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            0xFFFFFFFF.toInt(),
            0xFFFFFFFF.toInt(),
            0xC8FFFFFF.toInt(),
            0x58FFFFFF,
            0x00FFFFFF,
        ),
        floatArrayOf(0f, SKY_HORIZON_FADE_START, 0.42f, 0.48f, SKY_HORIZON_FADE_END),
        Shader.TileMode.CLAMP,
    )
    private val horizonMaskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        isDither = true
    }

    private val sunRayShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xEAFFF7DF.toInt(), 0xAAFFF2C9.toInt(), 0x54FFEAA8, 0x1AFFE494, 0x00FFE494, 0x00FFE494),
        floatArrayOf(0f, 0.22f, 0.45f, 0.66f, 0.84f, 1f),
        Shader.TileMode.CLAMP,
    )

    private val cloudyBodyShaders = arrayOf(
        makeCumulusRadial(0xFFB5C3D2.toInt()),
        makeCumulusRadial(0xFF9EB0C4.toInt()),
        makeCumulusRadial(0xFF889BB1.toInt()),
    )
    private val cloudyHighlightShaders = arrayOf(
        makeCumulusRadial(0xFFE6EEF6.toInt()),
        makeCumulusRadial(0xFFD6E2EE.toInt()),
        makeCumulusRadial(0xFFC2D1E0.toInt()),
    )
    private val cloudyShadowShaders = arrayOf(
        makeSoftRadial(0xFF7B8CA1.toInt()),
        makeSoftRadial(0xFF63768C.toInt()),
        makeSoftRadial(0xFF516379.toInt()),
    )

    private val stormBodyShaders = arrayOf(
        makeCumulusRadial(0xFF283342.toInt()),
        makeCumulusRadial(0xFF1D2633.toInt()),
        makeCumulusRadial(0xFF131A24.toInt()),
    )
    private val stormHighlightShaders = arrayOf(
        makeCumulusRadial(0xFF47576C.toInt()),
        makeCumulusRadial(0xFF39475A.toInt()),
        makeCumulusRadial(0xFF2B3748.toInt()),
    )
    private val stormShadowShaders = arrayOf(
        makeSoftRadial(0xFF121822.toInt()),
        makeSoftRadial(0xFF0C1118.toInt()),
        makeSoftRadial(0xFF080C12.toInt()),
    )

    private val duskCloudTopShader = makeSoftRadial(0xFF2B314B.toInt())
    private val duskCloudUndersideShader = makeSoftRadial(0xFFD2A37A.toInt())

    // Directional warm golden-amber sunrise & sunset shaders (scaled to upper ~54% sky band).
    private val sunriseLinearShader = LinearGradient(
        0f, 0.85f, 1f, 0.08f,
        intArrayOf(0x96FFB75A.toInt(), 0x72FFA348, 0x3CE89450, 0x08D88E54),
        floatArrayOf(0f, 0.34f, 0.68f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val sunriseRadialShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xC4FFD47E.toInt(), 0x80FFAC4D.toInt(), 0x30EC8E44, 0x00DC7E3A),
        floatArrayOf(0f, 0.42f, 0.76f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val sunsetLinearShader = LinearGradient(
        1f, 0.85f, 0f, 0.08f,
        intArrayOf(0x98FF983E.toInt(), 0x74F0843C, 0x3ED2764C, 0x08B86A54),
        floatArrayOf(0f, 0.34f, 0.68f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val sunsetRadialShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xC4FFC268.toInt(), 0x80F48E40.toInt(), 0x30D87246, 0x00BA6246),
        floatArrayOf(0f, 0.42f, 0.76f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val duskHorizonGlowShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xC0FFD282.toInt(), 0x8CF2A458.toInt(), 0x42D4824E, 0x00B87248),
        floatArrayOf(0f, 0.34f, 0.68f, 1f),
        Shader.TileMode.CLAMP,
    )

    private val sheetLightningShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xFFE8F2FF.toInt(), 0xA0ACC8F5.toInt(), 0x307FA5E0, 0x006A8EC8),
        floatArrayOf(0f, 0.34f, 0.70f, 1f),
        Shader.TileMode.CLAMP,
    )

    private val dropletShadowShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x68101C28, 0x3412202E, 0x0012202E),
        floatArrayOf(0f, 0.58f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val dropletBodyShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x4AF2F8FE, 0xA8DCE9F6.toInt(), 0x98B8CEE3.toInt(), 0x00A6BED4),
        floatArrayOf(0f, 0.56f, 0.82f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val dropletCausticShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xCCFFFFFF.toInt(), 0x5CEAF4FF, 0x00DCEBFA),
        floatArrayOf(0f, 0.50f, 1f),
        Shader.TileMode.CLAMP,
    )

    private val sunRaySpecs: List<SunRaySpec> = listOf(
        SunRaySpec(0.86f, 0.24f, 0.088f, 0.72f, 26f, 4.4f, 5.1f, 4.8f, 0.054f, 4.8f, 0.10f, 0.24f, 0.3f),
        SunRaySpec(0.73f, 0.28f, 0.118f, 0.82f, 29f, 5.3f, 6.0f, 5.5f, 0.064f, 5.5f, 0.12f, 0.28f, 1.5f),
        SunRaySpec(0.58f, 0.30f, 0.126f, 0.84f, 31f, 6.1f, 6.8f, 6.2f, 0.068f, 5.8f, 0.10f, 0.25f, 2.8f),
        SunRaySpec(0.44f, 0.27f, 0.102f, 0.76f, 33f, 4.8f, 5.5f, 5.1f, 0.058f, 4.6f, 0.09f, 0.22f, 4.1f),
        SunRaySpec(0.30f, 0.23f, 0.086f, 0.68f, 35f, 5.8f, 6.6f, 6.0f, 0.050f, 4.2f, 0.08f, 0.19f, 5.4f),
        SunRaySpec(0.66f, 0.20f, 0.070f, 0.64f, 27f, 3.9f, 4.5f, 4.2f, 0.060f, 5.0f, 0.07f, 0.19f, 3.6f),
    )

    private val cloudyFormations: List<CloudFormation> = buildProceduralClouds(
        seed = 9103,
        layers = listOf(
            // High stratus/distant cumulus (slowest, upper sky)
            CloudLayerDef(count = 4, yBase = 0.08f, yJitter = 0.024f, wMin = 0.32f, wMax = 0.44f, hMin = 0.048f, hMax = 0.066f, speed = 0.012f, alpha = 0.50f, layerIndex = 0, isStratus = true),
            // Mid billowing cumulus (medium, upper sky)
            CloudLayerDef(count = 4, yBase = 0.19f, yJitter = 0.030f, wMin = 0.26f, wMax = 0.38f, hMin = 0.054f, hMax = 0.076f, speed = 0.024f, alpha = 0.66f, layerIndex = 1, isStratus = false),
            // Foreground lower-sky stratocumulus (fastest, constrained above horizon)
            CloudLayerDef(count = 4, yBase = 0.30f, yJitter = 0.030f, wMin = 0.22f, wMax = 0.33f, hMin = 0.046f, hMax = 0.064f, speed = 0.040f, alpha = 0.58f, layerIndex = 2, isStratus = false),
        ),
    )

    private val stormCanopyFormations: List<CloudFormation> = buildProceduralClouds(
        seed = 9507,
        layers = listOf(
            CloudLayerDef(count = 5, yBase = 0.04f, yJitter = 0.020f, wMin = 0.34f, wMax = 0.48f, hMin = 0.065f, hMax = 0.090f, speed = 0.024f, alpha = 0.86f, layerIndex = 2, isStratus = true),
            CloudLayerDef(count = 5, yBase = 0.13f, yJitter = 0.024f, wMin = 0.30f, wMax = 0.44f, hMin = 0.062f, hMax = 0.086f, speed = 0.036f, alpha = 0.80f, layerIndex = 1, isStratus = false),
            CloudLayerDef(count = 5, yBase = 0.23f, yJitter = 0.024f, wMin = 0.26f, wMax = 0.38f, hMin = 0.050f, hMax = 0.072f, speed = 0.050f, alpha = 0.68f, layerIndex = 0, isStratus = false),
        ),
    )

    private val rainGlassDroplets: List<GlassDropletSpec> = buildGlassDroplets(
        seed = 8309,
        count = 24,
        cycleMin = 9.0f,
        cycleMax = 16.0f,
        radiusMin = 2.2f,
        radiusMax = 4.6f,
        slideMin = 26f,
        slideMax = 68f,
        trailMax = 38f,
        alphaMin = 0.30f,
        alphaMax = 0.48f,
        dripRatio = 0.34f,
        mergeRatio = 0.48f,
    )

    private val stormGlassDroplets: List<GlassDropletSpec> = buildGlassDroplets(
        seed = 8619,
        count = 40,
        cycleMin = 5.4f,
        cycleMax = 10.6f,
        radiusMin = 2.3f,
        radiusMax = 5.1f,
        slideMin = 42f,
        slideMax = 112f,
        trailMax = 60f,
        alphaMin = 0.34f,
        alphaMax = 0.56f,
        dripRatio = 0.52f,
        mergeRatio = 0.58f,
    )

    private var cachedSkyWidth = -1f
    private var cachedSkyHeight = -1f
    private var cachedSkyPreset: String = SeasonalAtmospherePreset.NONE
    private var cachedSkyBaseColor: Int = Color.rgb(0x0f, 0x1b, 0x33)
    private var cachedSkyShader: LinearGradient? = null
    private var cachedMoonShader: RadialGradient? = null

    private var cachedHazeWidth = -1f
    private var cachedHazeHeight = -1f
    private var cachedHazeDensity = -1f
    private var cachedHazeCoverage = -1f
    private var cachedHazeTop = 0f
    private var cachedHazeShader: LinearGradient? = null

    companion object {
        private const val FOG_SPRITE_SIZE_PX = 256
        internal const val SKY_CLOUD_MAX_Y_NORM = 0.48f
        internal const val SKY_HORIZON_FADE_START = 0.34f
        internal const val SKY_HORIZON_FADE_END = 0.54f
        internal const val MAX_DUSK_DAWN_PROGRESSION_ALPHA = 0.58f
        internal const val LOCK_SCREEN_DUSK_DAWN_ALPHA_SCALE = 0.78f
        internal const val DAWN_BEFORE_SUNRISE_MINS = 30f
        internal const val DAWN_AFTER_SUNRISE_MINS = 45f
        internal const val DUSK_BEFORE_SUNSET_MINS = 45f
        internal const val DUSK_AFTER_SUNSET_MINS = 30f
        internal const val OVERCAST_TWILIGHT_AMBER_SCALE = 0.50f
        internal const val PRE_STORM_TWILIGHT_AMBER_SCALE = 0.42f

        internal data class DawnDuskWeights(
            val dawn: Float,
            val dusk: Float,
        ) {
            val total: Float get() = (dawn + dusk).coerceIn(0f, 1f)
        }

        private fun smoothstepCurve(edge0: Float, edge1: Float, x: Float): Float {
            val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }

        internal fun computeDawnDuskWeights(
            currentMinutes: Float,
            sunriseMinutes: Int,
            sunsetMinutes: Int,
        ): DawnDuskWeights {
            val sunrise = sunriseMinutes.toFloat()
            val sunset = sunsetMinutes.toFloat()
            val dayLength = (sunset - sunrise).coerceAtLeast(120f)
            val dawnBefore = DAWN_BEFORE_SUNRISE_MINS
            val dawnAfter = min(DAWN_AFTER_SUNRISE_MINS, dayLength * 0.40f)
            val duskBefore = min(DUSK_BEFORE_SUNSET_MINS, dayLength * 0.40f)
            val duskAfter = DUSK_AFTER_SUNSET_MINS

            return when {
                currentMinutes < sunrise - dawnBefore -> DawnDuskWeights(0f, 0f)
                currentMinutes < sunrise -> DawnDuskWeights(
                    dawn = smoothstepCurve(sunrise - dawnBefore, sunrise, currentMinutes),
                    dusk = 0f,
                )
                currentMinutes < sunrise + dawnAfter -> DawnDuskWeights(
                    dawn = 1f - smoothstepCurve(sunrise, sunrise + dawnAfter, currentMinutes),
                    dusk = 0f,
                )
                currentMinutes < sunset - duskBefore -> DawnDuskWeights(0f, 0f)
                currentMinutes < sunset -> DawnDuskWeights(
                    dawn = 0f,
                    dusk = smoothstepCurve(sunset - duskBefore, sunset, currentMinutes),
                )
                currentMinutes < sunset + duskAfter -> DawnDuskWeights(
                    dawn = 0f,
                    dusk = 1f - smoothstepCurve(sunset, sunset + duskAfter, currentMinutes),
                )
                else -> DawnDuskWeights(0f, 0f)
            }
        }

        internal fun computeDuskDawnProgressionScale(
            rawProgression: Float,
            isLockScreen: Boolean,
        ): Float {
            val capped = rawProgression.coerceIn(0f, 1f).coerceAtMost(MAX_DUSK_DAWN_PROGRESSION_ALPHA)
            return if (isLockScreen) capped * LOCK_SCREEN_DUSK_DAWN_ALPHA_SCALE else capped
        }

        internal fun duskDawnOverlayStops(
            hasCustomPhoto: Boolean,
            duskDawnProgression: Float,
            isLockScreen: Boolean,
        ): IntArray {
            val duskScale = computeDuskDawnProgressionScale(
                rawProgression = duskDawnProgression,
                isLockScreen = isLockScreen,
            )
            fun scaledAlpha(baseAlpha: Int): Int =
                (baseAlpha * duskScale).roundToInt().coerceIn(0, 255)
            return intArrayOf(
                Color.argb(scaledAlpha(if (hasCustomPhoto) 70 else 58), 27, 35, 64),
                Color.argb(scaledAlpha(if (hasCustomPhoto) 62 else 52), 74, 58, 86),
                Color.argb(scaledAlpha(if (hasCustomPhoto) 88 else 76), 214, 138, 72),
                Color.argb(scaledAlpha(if (hasCustomPhoto) 76 else 64), 240, 168, 82),
                Color.argb(0, 226, 152, 74),
            )
        }

        fun computeFogWrapMarginPx(
            radiusX: Float,
            swirlAmpX: Float,
            turbulence: Float,
            scaleFactor: Float,
        ): Float = radiusX + abs(swirlAmpX * turbulence * scaleFactor) + 16f

        internal fun skyPaletteForPreset(preset: String): IntArray = when (preset) {
            SeasonalAtmospherePreset.CLEAR_DAY -> intArrayOf(
                Color.rgb(0x1E, 0x67, 0xC8),
                Color.rgb(0x52, 0xA8, 0xEB),
                Color.rgb(0xB8, 0xE1, 0xFC),
                Color.rgb(0x78, 0xAC, 0xCF),
            )
            SeasonalAtmospherePreset.CLOUDY_OVERCAST -> intArrayOf(
                Color.rgb(0x59, 0x68, 0x7D),
                Color.rgb(0x88, 0x99, 0xAE),
                Color.rgb(0xBD, 0xC8, 0xD6),
                Color.rgb(0x6C, 0x7B, 0x8F),
            )
            SeasonalAtmospherePreset.OVERCAST_PRE_STORM -> intArrayOf(
                Color.rgb(0x16, 0x1B, 0x24),
                Color.rgb(0x27, 0x30, 0x3C),
                Color.rgb(0x64, 0x72, 0x80),
                Color.rgb(0x1E, 0x26, 0x30),
            )
            SeasonalAtmospherePreset.FOG -> intArrayOf(
                Color.rgb(0x6B, 0x78, 0x88),
                Color.rgb(0x9C, 0xA8, 0xB6),
                Color.rgb(0xCD, 0xD6, 0xDF),
                Color.rgb(0x8A, 0x97, 0xA6),
            )
            SeasonalAtmospherePreset.DUSK_DAWN -> intArrayOf(
                Color.rgb(0x16, 0x1E, 0x38),
                Color.rgb(0x40, 0x34, 0x50),
                Color.rgb(0xC2, 0x87, 0x5E),
                Color.rgb(0xD6, 0xA8, 0x7A),
            )
            SeasonalAtmospherePreset.RAIN -> intArrayOf(
                Color.rgb(0x1A, 0x25, 0x35),
                Color.rgb(0x2D, 0x3C, 0x51),
                Color.rgb(0x41, 0x53, 0x6B),
                Color.rgb(0x19, 0x24, 0x33),
            )
            SeasonalAtmospherePreset.THUNDERSTORM -> intArrayOf(
                Color.rgb(0x0B, 0x11, 0x1D),
                Color.rgb(0x18, 0x24, 0x36),
                Color.rgb(0x26, 0x34, 0x4A),
                Color.rgb(0x0C, 0x13, 0x1E),
            )
            SeasonalAtmospherePreset.SNOW -> intArrayOf(
                Color.rgb(0x1F, 0x2F, 0x46),
                Color.rgb(0x47, 0x5D, 0x7A),
                Color.rgb(0x88, 0x9F, 0xBD),
                Color.rgb(0x27, 0x36, 0x4D),
            )
            SeasonalAtmospherePreset.CLEAR_NIGHT -> intArrayOf(
                Color.rgb(0x04, 0x07, 0x11),
                Color.rgb(0x0A, 0x15, 0x2A),
                Color.rgb(0x1A, 0x2C, 0x4B),
                Color.rgb(0x08, 0x0E, 0x1A),
            )
            else -> intArrayOf(
                Color.rgb(0x06, 0x09, 0x13),
                Color.rgb(0x0f, 0x1b, 0x33),
                Color.rgb(0x1c, 0x2d, 0x4a),
                Color.rgb(0x0b, 0x10, 0x1d),
            )
        }
    }

    fun configure(
        config: SeasonalWallpaperConfig,
        width: Int,
        height: Int,
        isLockScreen: Boolean = false,
        duskDawnProgress: Float = 1f,
    ) {
        val sizeChanged = widthPx != width || heightPx != height
        widthPx = width.coerceAtLeast(1)
        heightPx = height.coerceAtLeast(1)
        fitMode = config.fitMode
        dynamicWeatherEnabled = config.dynamicWeatherEnabled
        isLockScreenLayer = isLockScreen
        duskDawnProgression = duskDawnProgress
        cachedTwilightCheckMs = -1L
        atmospherePreset = if (config.dynamicWeatherEnabled) {
            config.atmospherePreset
        } else {
            SeasonalAtmospherePreset.NONE
        }

        syncSlot(0, config.slot1, sizeChanged)
        syncSlot(1, config.slot2, sizeChanged)
    }

    fun resetSimulation(
        config: SeasonalWallpaperConfig,
        width: Int,
        height: Int,
        isLockScreen: Boolean = false,
        duskDawnProgress: Float = 1f,
    ) {
        slots[0] = LayerRuntime()
        slots[1] = LayerRuntime()
        configure(
            config = config,
            width = width,
            height = height,
            isLockScreen = isLockScreen,
            duskDawnProgress = duskDawnProgress,
        )
    }

    fun configureAdaptiveNightDimming(
        enabled: Boolean,
        brightnessScore: Float?,
        sunriseMinutes: Int = SeasonalDynamicWeatherMapper.DEFAULT_SUNRISE_MINUTES,
        sunsetMinutes: Int = SeasonalDynamicWeatherMapper.DEFAULT_SUNSET_MINUTES,
    ) {
        adaptiveNightDimmingEnabled = enabled
        activeMediaBrightnessScore = brightnessScore?.coerceIn(0f, 1f)
        solarSunriseMinutes = sunriseMinutes
        solarSunsetMinutes = sunsetMinutes
        cachedTwilightCheckMs = -1L
    }

    fun release() {
        fogSpriteCache.values.forEach { bmp ->
            if (!bmp.isRecycled) bmp.recycle()
        }
        fogSpriteCache.clear()
        cachedSkyShader = null
        cachedMoonShader = null
        cachedHazeShader = null
        adaptiveNightDimmingPass.release()
    }

    internal fun fogSpriteCacheSize(): Int = fogSpriteCache.size

    internal fun activeAtmospherePreset(): String = atmospherePreset

    private fun getOrCreateFogSprite(warmTint: Boolean): Bitmap {
        val existing = fogSpriteCache[warmTint]
        if (existing != null && !existing.isRecycled) return existing

        val size = FOG_SPRITE_SIZE_PX
        val center = size * 0.5f
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val spriteCanvas = Canvas(bmp)
        val colors = if (warmTint) {
            intArrayOf(
                Color.argb(255, 224, 234, 246),
                Color.argb(107, 204, 218, 236),
                Color.argb(0, 204, 218, 236),
            )
        } else {
            intArrayOf(
                Color.argb(255, 210, 224, 242),
                Color.argb(107, 188, 206, 228),
                Color.argb(0, 188, 206, 228),
            )
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                center,
                center,
                center,
                colors,
                fogGradientStopsPuff,
                Shader.TileMode.CLAMP,
            )
        }
        spriteCanvas.drawCircle(center, center, center, paint)
        fogSpriteCache[warmTint] = bmp
        return bmp
    }

    private fun syncSlot(index: Int, spec: SeasonalSlotConfig, sizeChanged: Boolean) {
        val runtime = slots[index]
        val typeChanged = runtime.type != spec.type
        runtime.type = spec.type
        runtime.params = spec.params

        if (typeChanged) {
            runtime.particles.clear()
            runtime.bolts.clear()
            runtime.fogBanks.clear()
            runtime.flashAlpha = 0f
            runtime.nextBoltTimer = 0.7f + Random.nextFloat() * 1.2f
        }

        if (spec.type == SeasonalWeatherType.NONE || spec.type == SeasonalWeatherType.LIGHTNING) {
            runtime.particles.clear()
            runtime.fogBanks.clear()
            return
        }

        if (spec.type == SeasonalWeatherType.FOG) {
            runtime.particles.clear()
            if (runtime.fogBanks.isEmpty()) {
                createFogBanks(runtime.fogBanks)
            } else if (sizeChanged) {
                val w = widthPx.toFloat()
                val h = heightPx.toFloat()
                runtime.fogBanks.forEachIndexed { idx, bank ->
                    val scale = 0.28f + ((idx * 37) % 34) / 100f
                    bank.radiusX = w * scale
                    bank.radiusY = h * (0.055f + ((idx * 17) % 10) / 300f)
                }
            }
            return
        }

        runtime.fogBanks.clear()
        val targetCount = when (spec.type) {
            SeasonalWeatherType.SNOW -> spec.paramValue("density").roundToInt().coerceIn(10, 500)
            SeasonalWeatherType.RAIN -> spec.paramValue("density").roundToInt().coerceIn(20, 750)
            SeasonalWeatherType.LEAVES -> spec.paramValue("count").roundToInt().coerceIn(10, 220)
            else -> 0
        }

        while (runtime.particles.size < targetCount) {
            runtime.particles.add(createParticle(spec.type, spawnAtTop = false))
        }
        while (runtime.particles.size > targetCount) {
            runtime.particles.removeAt(runtime.particles.lastIndex)
        }
    }

    fun renderFrame(
        canvas: Canvas,
        backgroundBitmap: Bitmap?,
        dtSec: Float,
        elapsedSec: Float,
    ) {
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        if (w <= 1f || h <= 1f) return

        val clampedDt = dtSec.coerceIn(0f, 0.05f)
        val hasCustomPhoto = backgroundBitmap != null && !backgroundBitmap.isRecycled &&
            backgroundBitmap.width > 0 && backgroundBitmap.height > 0
        val hasFogSlot = slots[0].type == SeasonalWeatherType.FOG || slots[1].type == SeasonalWeatherType.FOG
        val hasRainSlot = slots[0].type == SeasonalWeatherType.RAIN || slots[1].type == SeasonalWeatherType.RAIN
        drawBackground(canvas, backgroundBitmap, w, h)
        val adaptiveNightManaged = hasCustomPhoto && adaptiveNightDimmingEnabled && activeMediaBrightnessScore != null
        val adaptiveNightStrength = if (adaptiveNightManaged) {
            AdaptiveNightDimming.computeDimmingStrength(
                brightnessScore = activeMediaBrightnessScore,
                sunriseMinutes = solarSunriseMinutes,
                sunsetMinutes = solarSunsetMinutes,
            )
        } else {
            0f
        }
        if (adaptiveNightStrength > 0.002f) {
            adaptiveNightDimmingPass.draw(canvas, w, h, adaptiveNightStrength)
        }
        drawAtmosphereGradingOverlay(
            canvas = canvas,
            w = w,
            h = h,
            hasCustomPhoto = hasCustomPhoto,
            elapsedSec = elapsedSec,
            hasFogSlot = hasFogSlot,
            adaptiveNightManaged = adaptiveNightManaged,
            adaptiveNightStrength = adaptiveNightStrength,
        )
        updateAndDrawLayer(canvas, slots[0], w, h, clampedDt, elapsedSec)
        updateAndDrawLayer(canvas, slots[1], w, h, clampedDt, elapsedSec)

        // Realistic beading, growing/merging, and occasionally dripping glass water droplets for Rain & Storm.
        val isStormPreset = atmospherePreset == SeasonalAtmospherePreset.THUNDERSTORM
        val isRainPreset = atmospherePreset == SeasonalAtmospherePreset.RAIN
        if (hasRainSlot || isRainPreset || isStormPreset) {
            val scaleFactor = max(0.85f, min(w, h) / 412f)
            drawGlassDroplets(
                canvas = canvas,
                w = w,
                h = h,
                elapsedSec = elapsedSec,
                isStorm = isStormPreset,
                scaleFactor = scaleFactor,
            )
        }
    }

    private fun drawBackground(canvas: Canvas, bgBitmap: Bitmap?, w: Float, h: Float) {
        if (bgBitmap == null || bgBitmap.isRecycled || bgBitmap.width <= 0 || bgBitmap.height <= 0) {
            drawDefaultLockedBackdrop(canvas, w, h)
            return
        }

        fillPaint.shader = null
        fillPaint.color = Color.rgb(0x05, 0x07, 0x0c)
        canvas.drawRect(0f, 0f, w, h, fillPaint)

        val imgW = bgBitmap.width.toFloat()
        val imgH = bgBitmap.height.toFloat()
        val imgRatio = imgW / imgH
        val canvasRatio = w / h

        val drawW: Float
        val drawH: Float
        val offsetX: Float
        val offsetY: Float

        if (fitMode == WallpaperFitMode.COVER) {
            if (imgRatio > canvasRatio) {
                drawH = h
                drawW = h * imgRatio
                offsetX = (w - drawW) * 0.5f
                offsetY = 0f
            } else {
                drawW = w
                drawH = w / imgRatio
                offsetX = 0f
                offsetY = (h - drawH) * 0.5f
            }
        } else {
            if (imgRatio > canvasRatio) {
                drawW = w
                drawH = w / imgRatio
                offsetX = 0f
                offsetY = (h - drawH) * 0.5f
            } else {
                drawH = h
                drawW = h * imgRatio
                offsetX = (w - drawW) * 0.5f
                offsetY = 0f
            }
        }

        srcRect.set(0, 0, bgBitmap.width, bgBitmap.height)
        dstRect.set(offsetX, offsetY, offsetX + drawW, offsetY + drawH)
        canvas.drawBitmap(bgBitmap, srcRect, dstRect, bitmapPaint)
    }

    private fun drawDefaultLockedBackdrop(canvas: Canvas, w: Float, h: Float) {
        if (cachedSkyShader == null || cachedSkyWidth != w || cachedSkyHeight != h || cachedSkyPreset != atmospherePreset) {
            cachedSkyWidth = w
            cachedSkyHeight = h
            cachedSkyPreset = atmospherePreset
            val skyColors = skyPaletteForPreset(atmospherePreset)
            cachedSkyBaseColor = skyColors[1]
            cachedSkyShader = LinearGradient(
                0f,
                0f,
                0f,
                h,
                skyColors,
                floatArrayOf(0f, 0.42f, 0.76f, 1f),
                Shader.TileMode.CLAMP,
            )
            val isDayScene = atmospherePreset == SeasonalAtmospherePreset.CLEAR_DAY ||
                atmospherePreset == SeasonalAtmospherePreset.CLOUDY_OVERCAST
            val moonX = if (isDayScene) w * 0.80f else w * 0.74f
            val moonY = if (isDayScene) h * 0.16f else h * 0.22f
            val glowRadius = (min(w, h) * if (isDayScene) 0.36f else 0.22f).coerceAtLeast(16f)
            val orbColors = if (atmospherePreset == SeasonalAtmospherePreset.CLEAR_DAY) {
                intArrayOf(
                    Color.argb(185, 255, 249, 214),
                    Color.argb(72, 255, 232, 168),
                    Color.argb(0, 82, 168, 235),
                )
            } else {
                intArrayOf(
                    Color.argb(115, 224, 242, 254),
                    Color.argb(31, 148, 197, 255),
                    Color.argb(0, 15, 27, 51),
                )
            }
            cachedMoonShader = RadialGradient(
                moonX,
                moonY,
                glowRadius,
                orbColors,
                floatArrayOf(0f, 0.4f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawColor(cachedSkyBaseColor)
        fillPaint.shader = cachedSkyShader
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        fillPaint.shader = null

        val showNightElements = atmospherePreset == SeasonalAtmospherePreset.NONE ||
            atmospherePreset == SeasonalAtmospherePreset.CLEAR_NIGHT

        if (showNightElements) {
            val densityScale = max(1f, min(w, h) / 420f)
            for (s in defaultStars) {
                fillPaint.color = Color.argb(s.alpha, 226, 238, 255)
                canvas.drawCircle(s.xNorm * w, s.yNorm * h, s.radius * densityScale, fillPaint)
            }
            val moonX = w * 0.74f
            val moonY = h * 0.22f
            fillPaint.shader = cachedMoonShader
            canvas.drawRect(0f, 0f, w, h, fillPaint)
            fillPaint.shader = null

            fillPaint.color = Color.argb(217, 240, 249, 255)
            canvas.drawCircle(moonX, moonY, min(w, h) * 0.032f, fillPaint)
        } else if (atmospherePreset == SeasonalAtmospherePreset.CLEAR_DAY) {
            fillPaint.shader = cachedMoonShader
            canvas.drawRect(0f, 0f, w, h, fillPaint)
            fillPaint.shader = null
        }

        // Distant mountain ridge
        fillPaint.color = when (atmospherePreset) {
            SeasonalAtmospherePreset.CLEAR_DAY -> Color.rgb(0x28, 0x4E, 0x6E)
            SeasonalAtmospherePreset.CLOUDY_OVERCAST -> Color.rgb(0x3D, 0x4B, 0x5C)
            SeasonalAtmospherePreset.RAIN -> Color.rgb(0x16, 0x22, 0x30)
            SeasonalAtmospherePreset.THUNDERSTORM -> Color.rgb(0x0D, 0x14, 0x20)
            SeasonalAtmospherePreset.SNOW -> Color.rgb(0x30, 0x42, 0x5A)
            else -> Color.rgb(0x0d, 0x16, 0x28)
        }
        path.reset()
        path.moveTo(0f, h)
        path.lineTo(0f, h * 0.66f)
        path.lineTo(w * 0.22f, h * 0.54f)
        path.lineTo(w * 0.46f, h * 0.65f)
        path.lineTo(w * 0.72f, h * 0.50f)
        path.lineTo(w, h * 0.62f)
        path.lineTo(w, h)
        path.close()
        canvas.drawPath(path, fillPaint)

        // Foreground alpine ridge
        fillPaint.color = when (atmospherePreset) {
            SeasonalAtmospherePreset.CLEAR_DAY -> Color.rgb(0x17, 0x33, 0x2E)
            SeasonalAtmospherePreset.CLOUDY_OVERCAST -> Color.rgb(0x23, 0x30, 0x3D)
            SeasonalAtmospherePreset.RAIN -> Color.rgb(0x0D, 0x15, 0x20)
            SeasonalAtmospherePreset.THUNDERSTORM -> Color.rgb(0x06, 0x0A, 0x12)
            SeasonalAtmospherePreset.SNOW -> Color.rgb(0x1D, 0x2B, 0x3E)
            else -> Color.rgb(0x07, 0x0b, 0x14)
        }
        path.reset()
        path.moveTo(0f, h)
        path.lineTo(0f, h * 0.76f)
        path.lineTo(w * 0.34f, h * 0.66f)
        path.lineTo(w * 0.65f, h * 0.77f)
        path.lineTo(w * 0.88f, h * 0.69f)
        path.lineTo(w, h * 0.74f)
        path.lineTo(w, h)
        path.close()
        canvas.drawPath(path, fillPaint)
    }

    private fun drawAtmosphereGradingOverlay(
        canvas: Canvas,
        w: Float,
        h: Float,
        hasCustomPhoto: Boolean,
        elapsedSec: Float,
        hasFogSlot: Boolean,
        adaptiveNightManaged: Boolean = false,
        adaptiveNightStrength: Float = 0f,
    ) {
        if (!dynamicWeatherEnabled || atmospherePreset == SeasonalAtmospherePreset.NONE) return
        val liveTwilight = sampleLiveDawnDuskWeights()

        when (atmospherePreset) {
            SeasonalAtmospherePreset.NONE -> return

            SeasonalAtmospherePreset.CLEAR_DAY -> {
                // Animated breathing solar corona + lively, seamlessly feathered volumetric sunbeams.
                val sunOriginX = w * 0.84f
                val sunOriginY = h * 0.07f
                val bloomPulse = 0.5f + 0.5f * sin(elapsedSec * 1.05f)
                val bloomDriftX = sin(elapsedSec * 0.65f) * w * 0.03f
                val bloomRadius = max(w, h) * (0.58f + 0.04f * bloomPulse)
                drawUnitShaderEllipse(
                    canvas = canvas,
                    cx = sunOriginX + bloomDriftX,
                    cy = sunOriginY,
                    rx = bloomRadius,
                    ry = bloomRadius * 0.82f,
                    angleDeg = 0f,
                    shader = sunRayShader,
                    alpha = (if (hasCustomPhoto) 0.40f else 0.44f) + 0.09f * bloomPulse,
                )

                // 6 volumetric sun rays with bidirectional swaying/shimmering drift and extended 0%-feathered edges.
                val photoScale = if (hasCustomPhoto) 0.92f else 1.0f
                for (i in sunRaySpecs.indices) {
                    val ray = sunRaySpecs[i]
                    val primary = 0.5f + 0.5f * sin((2f * PI.toFloat() * elapsedSec / ray.pulseCycleSec) + ray.phase)
                    val shimmer = 0.5f + 0.5f * sin((2f * PI.toFloat() * elapsedSec / (ray.pulseCycleSec * 0.54f)) + ray.phase * 1.8f)
                    val micro = 0.5f + 0.5f * cos((2f * PI.toFloat() * elapsedSec / (ray.pulseCycleSec * 0.35f)) - ray.phase * 1.2f)
                    val wave = primary * 0.62f + shimmer * 0.26f + micro * 0.12f
                    val rayAlpha = (ray.minAlpha + wave * (ray.maxAlpha - ray.minAlpha)) * photoScale

                    val swayPrimary = sin((2f * PI.toFloat() * elapsedSec / ray.swayCycleSec) + ray.phase * 0.85f)
                    val swaySecondary = cos((2f * PI.toFloat() * elapsedSec / (ray.swayCycleSec * 0.62f)) - ray.phase)
                    val swayX = (swayPrimary * 0.72f + swaySecondary * 0.28f) * w * ray.swayAmpNorm
                    val swayY = cos((2f * PI.toFloat() * elapsedSec / (ray.swayCycleSec * 0.84f)) + ray.phase) * h * 0.018f
                    val angleOffset = (
                        sin((2f * PI.toFloat() * elapsedSec / ray.angleCycleSec) + ray.phase * 1.3f) * 0.74f +
                            cos((2f * PI.toFloat() * elapsedSec / (ray.angleCycleSec * 0.58f)) + ray.phase) * 0.26f
                        ) * ray.angleBreathDeg

                    val cx = w * ray.centerXNorm + swayX
                    val cy = h * ray.centerYNorm + swayY
                    val rx = w * ray.halfWidthNorm * (0.85f + 0.30f * wave)
                    val ry = h * ray.halfLengthNorm * (0.94f + 0.12f * primary)

                    drawUnitShaderEllipse(
                        canvas = canvas,
                        cx = cx,
                        cy = cy,
                        rx = rx,
                        ry = ry,
                        angleDeg = ray.angleDeg + angleOffset,
                        shader = sunRayShader,
                        alpha = rayAlpha,
                    )
                }

                // Smooth golden-hour dawn/dusk amber glow constrained to upper sky during sunrise/sunset window edges.
                if (liveTwilight.total > 0.001f) {
                    val twilightScale = computeDuskDawnProgressionScale(
                        rawProgression = liveTwilight.total * MAX_DUSK_DAWN_PROGRESSION_ALPHA,
                        isLockScreen = isLockScreenLayer,
                    )
                    drawDirectionalDawnDuskAmber(
                        canvas = canvas,
                        w = w,
                        h = h,
                        elapsedSec = elapsedSec,
                        dawnWeight = liveTwilight.dawn,
                        duskWeight = liveTwilight.dusk,
                        duskScale = twilightScale,
                        skyStrengthScale = 1f,
                        hasCustomPhoto = hasCustomPhoto,
                    )
                }

                // Subtle sunlit highlight band across lower water/reflection plane
                fillPaint.shader = LinearGradient(
                    0f,
                    h * 0.62f,
                    0f,
                    h,
                    intArrayOf(
                        Color.argb(0, 255, 244, 200),
                        Color.argb(if (hasCustomPhoto) 28 else 24, 255, 236, 179),
                        Color.argb(if (hasCustomPhoto) 14 else 12, 186, 230, 253),
                    ),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, h * 0.62f, w, h, fillPaint)
                fillPaint.shader = null
            }

            SeasonalAtmospherePreset.CLOUDY_OVERCAST -> {
                // Light upper-sky slate tint fading cleanly to 0% opacity by the horizon + 3 parallax cloud layers.
                val fadeBottom = h * SKY_HORIZON_FADE_END
                fillPaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    fadeBottom,
                    intArrayOf(
                        Color.argb(if (hasCustomPhoto) 60 else 36, 130, 146, 166),
                        Color.argb(if (hasCustomPhoto) 30 else 18, 126, 142, 162),
                        Color.argb(if (hasCustomPhoto) 10 else 6, 118, 134, 154),
                        Color.argb(0, 110, 126, 146),
                    ),
                    floatArrayOf(0f, 0.48f, 0.78f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, fadeBottom, fillPaint)
                fillPaint.shader = null

                // Keep a soft warm dawn/dusk amber glow (~50% clear-sky strength) blended behind and across upper-sky clouds.
                val overcastTwilightScale = if (liveTwilight.total > 0.001f) {
                    computeDuskDawnProgressionScale(
                        rawProgression = liveTwilight.total * MAX_DUSK_DAWN_PROGRESSION_ALPHA,
                        isLockScreen = isLockScreenLayer,
                    )
                } else {
                    0f
                }
                if (overcastTwilightScale > 0.001f) {
                    drawDirectionalDawnDuskAmber(
                        canvas = canvas,
                        w = w,
                        h = h,
                        elapsedSec = elapsedSec,
                        dawnWeight = liveTwilight.dawn,
                        duskWeight = liveTwilight.dusk,
                        duskScale = overcastTwilightScale,
                        skyStrengthScale = OVERCAST_TWILIGHT_AMBER_SCALE * 0.65f,
                        hasCustomPhoto = hasCustomPhoto,
                    )
                }

                drawCloudFormationDeck(
                    canvas = canvas,
                    w = w,
                    h = h,
                    elapsedSec = elapsedSec,
                    formations = cloudyFormations,
                    bodyShaders = cloudyBodyShaders,
                    highlightShaders = cloudyHighlightShaders,
                    shadowShaders = cloudyShadowShaders,
                    alphaScale = if (hasCustomPhoto) 0.96f else 0.88f,
                )

                if (overcastTwilightScale > 0.001f) {
                    drawDirectionalDawnDuskAmber(
                        canvas = canvas,
                        w = w,
                        h = h,
                        elapsedSec = elapsedSec,
                        dawnWeight = liveTwilight.dawn,
                        duskWeight = liveTwilight.dusk,
                        duskScale = overcastTwilightScale,
                        skyStrengthScale = OVERCAST_TWILIGHT_AMBER_SCALE * 0.45f,
                        hasCustomPhoto = hasCustomPhoto,
                    )
                }
            }

            SeasonalAtmospherePreset.OVERCAST_PRE_STORM -> {
                // Brooding dark grey canopy confined to the upper sky, fading smoothly to 0% by the horizon.
                val fadeBottom = h * SKY_HORIZON_FADE_END
                fillPaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    fadeBottom,
                    intArrayOf(
                        Color.argb(if (hasCustomPhoto) 186 else 152, 18, 23, 31),
                        Color.argb(if (hasCustomPhoto) 138 else 112, 30, 38, 48),
                        Color.argb(if (hasCustomPhoto) 66 else 52, 44, 54, 66),
                        Color.argb(if (hasCustomPhoto) 18 else 14, 88, 100, 114),
                        Color.argb(0, 28, 36, 46),
                    ),
                    floatArrayOf(0f, 0.40f, 0.68f, 0.88f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, fadeBottom, fillPaint)
                fillPaint.shader = null

                drawCloudFormationDeck(
                    canvas = canvas,
                    w = w,
                    h = h,
                    elapsedSec = elapsedSec,
                    formations = stormCanopyFormations,
                    bodyShaders = stormBodyShaders,
                    highlightShaders = stormHighlightShaders,
                    shadowShaders = stormShadowShaders,
                    alphaScale = if (hasCustomPhoto) 0.80f else 0.72f,
                )

                if (liveTwilight.total > 0.001f) {
                    val preStormTwilightScale = computeDuskDawnProgressionScale(
                        rawProgression = liveTwilight.total * MAX_DUSK_DAWN_PROGRESSION_ALPHA,
                        isLockScreen = isLockScreenLayer,
                    )
                    drawDirectionalDawnDuskAmber(
                        canvas = canvas,
                        w = w,
                        h = h,
                        elapsedSec = elapsedSec,
                        dawnWeight = liveTwilight.dawn,
                        duskWeight = liveTwilight.dusk,
                        duskScale = preStormTwilightScale,
                        skyStrengthScale = PRE_STORM_TWILIGHT_AMBER_SCALE,
                        hasCustomPhoto = hasCustomPhoto,
                    )
                }
            }

            SeasonalAtmospherePreset.FOG -> {
                // Upper-sky atmospheric haze fading smoothly to 0% by the horizon so lower foreground photos stay sharp.
                val fadeBottom = h * SKY_HORIZON_FADE_END
                fillPaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    fadeBottom,
                    intArrayOf(
                        Color.argb(if (hasCustomPhoto) 96 else 72, 205, 214, 224),
                        Color.argb(if (hasCustomPhoto) 68 else 50, 210, 218, 228),
                        Color.argb(if (hasCustomPhoto) 28 else 20, 206, 215, 224),
                        Color.argb(0, 198, 208, 218),
                    ),
                    floatArrayOf(0f, 0.44f, 0.76f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, fadeBottom, fillPaint)
                fillPaint.shader = null

                // If no dedicated FOG weather slot is active, draw slow-drifting upper-sky mist banks with horizon fade-out.
                if (!hasFogSlot) {
                    val warmSprite = getOrCreateFogSprite(warmTint = true)
                    val coolSprite = getOrCreateFogSprite(warmTint = false)
                    val bankCount = 8
                    drawWithHorizonFadeMask(canvas, w, h) {
                        for (i in 0 until bankCount) {
                            val depthFrac = i.toFloat() / (bankCount - 1).toFloat()
                            val rx = w * (0.40f + (i % 3) * 0.09f)
                            val ry = h * (0.055f + depthFrac * 0.032f)
                            val dir = if (i % 4 == 1) -1f else 1f
                            val speed = dir * (0.012f + depthFrac * 0.014f)
                            val uX = wrapUnit(i / bankCount.toFloat() + elapsedSec * speed)
                            val spanX = w + rx * 2.2f
                            val cx = -rx * 1.1f + uX * spanX
                            val rawCy = h * (0.09f + depthFrac * 0.28f) +
                                sin(elapsedSec * (0.55f + i * 0.08f) + i * 1.3f) * h * 0.010f
                            val cy = rawCy.coerceAtMost(h * SKY_CLOUD_MAX_Y_NORM - ry)
                            val wave = 0.5f + 0.5f * sin(elapsedSec * (0.65f + i * 0.09f) + i * 1.7f)
                            val bankAlpha = (0.20f + depthFrac * 0.12f + wave * 0.14f) * (if (hasCustomPhoto) 1f else 0.85f)
                            fogBitmapPaint.alpha = (bankAlpha * 255f).roundToInt().coerceIn(0, 255)
                            dstRect.set(cx - rx, cy - ry, cx + rx, cy + ry)
                            canvas.drawBitmap(
                                if (i % 3 == 0) warmSprite else coolSprite,
                                fogSrcRect,
                                dstRect,
                                fogBitmapPaint,
                            )
                        }
                    }
                }
            }

            SeasonalAtmospherePreset.DUSK_DAWN -> {
                val effectiveProgress = if (liveTwilight.total > 0.001f && duskDawnProgression >= 0.99f) {
                    (liveTwilight.total * MAX_DUSK_DAWN_PROGRESSION_ALPHA).coerceAtLeast(0.22f)
                } else {
                    duskDawnProgression
                }
                val duskScale = computeDuskDawnProgressionScale(
                    rawProgression = effectiveProgress,
                    isLockScreen = isLockScreenLayer,
                )

                // Soft indigo-to-amber sky wash strictly constrained to the upper ~54% sky region with 0% fade at horizon.
                val fadeBottom = h * SKY_HORIZON_FADE_END
                fillPaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    fadeBottom,
                    duskDawnOverlayStops(
                        hasCustomPhoto = hasCustomPhoto,
                        duskDawnProgression = effectiveProgress,
                        isLockScreen = isLockScreenLayer,
                    ),
                    floatArrayOf(0f, 0.26f, 0.56f, 0.78f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, fadeBottom, fillPaint)
                fillPaint.shader = null

                // Directional warm amber/gold sunrise & sunset sky gradient strictly constrained above the horizon.
                val dawnWeight = if (liveTwilight.total > 0.001f) liveTwilight.dawn else 0f
                val duskWeight = if (liveTwilight.total > 0.001f) liveTwilight.dusk else 1f
                drawDirectionalDawnDuskAmber(
                    canvas = canvas,
                    w = w,
                    h = h,
                    elapsedSec = elapsedSec,
                    dawnWeight = dawnWeight,
                    duskWeight = duskWeight,
                    duskScale = duskScale,
                    skyStrengthScale = 1f,
                    hasCustomPhoto = hasCustomPhoto,
                )

                // Soft feathered warm-lit cloud undersides beneath muted dusk clouds, constrained to upper sky with horizon fade.
                val drift = sin(elapsedSec * 0.18f) * w * 0.05f
                val glowBreath = 0.90f + 0.10f * sin(elapsedSec * 0.50f)
                val cloudUndersideAlpha = (if (hasCustomPhoto) 0.24f else 0.22f) * duskScale
                val cloudTopAlpha = (if (hasCustomPhoto) 0.26f else 0.22f) * duskScale
                drawWithHorizonFadeMask(canvas, w, h) {
                    drawUnitShaderEllipse(
                        canvas = canvas,
                        cx = w * 0.50f + drift * 0.5f,
                        cy = h * 0.42f,
                        rx = w * 0.96f,
                        ry = h * 0.17f,
                        angleDeg = 0f,
                        shader = duskHorizonGlowShader,
                        alpha = 0.30f * glowBreath * duskScale,
                    )
                    for (i in 0 until 4) {
                        val cx = w * (0.15f + i * 0.25f) + drift * (if (i % 2 == 0) 1f else -0.7f)
                        val rx = w * 0.32f
                        val ry = h * 0.060f
                        val cy = (h * (0.16f + (i % 2) * 0.12f)).coerceAtMost(h * SKY_CLOUD_MAX_Y_NORM - ry * 1.2f)
                        drawUnitShaderEllipse(
                            canvas = canvas,
                            cx = cx,
                            cy = cy + ry * 0.38f,
                            rx = rx,
                            ry = ry * 0.82f,
                            angleDeg = 0f,
                            shader = duskCloudUndersideShader,
                            alpha = cloudUndersideAlpha,
                        )
                        drawUnitShaderEllipse(
                            canvas = canvas,
                            cx = cx,
                            cy = cy - ry * 0.20f,
                            rx = rx,
                            ry = ry * 0.80f,
                            angleDeg = 0f,
                            shader = duskCloudTopShader,
                            alpha = cloudTopAlpha,
                        )
                    }
                }
            }

            SeasonalAtmospherePreset.RAIN -> {
                // Cool darkened rain-slate upper-sky tint fading cleanly to 0% opacity by the horizon.
                val fadeBottom = h * SKY_HORIZON_FADE_END
                fillPaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    fadeBottom,
                    intArrayOf(
                        Color.argb(if (hasCustomPhoto) 104 else 54, 18, 28, 46),
                        Color.argb(if (hasCustomPhoto) 54 else 28, 28, 42, 64),
                        Color.argb(if (hasCustomPhoto) 16 else 8, 22, 34, 52),
                        Color.argb(0, 14, 24, 40),
                    ),
                    floatArrayOf(0f, 0.48f, 0.82f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, fadeBottom, fillPaint)
                fillPaint.shader = null
            }

            SeasonalAtmospherePreset.THUNDERSTORM -> {
                // Deep dark storm mood confined to upper sky, fading cleanly to 0% by the horizon.
                val fadeBottom = h * SKY_HORIZON_FADE_END
                fillPaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    fadeBottom,
                    intArrayOf(
                        Color.argb(if (hasCustomPhoto) 178 else 124, 8, 12, 22),
                        Color.argb(if (hasCustomPhoto) 104 else 62, 14, 22, 36),
                        Color.argb(if (hasCustomPhoto) 30 else 18, 12, 18, 30),
                        Color.argb(0, 7, 12, 22),
                    ),
                    floatArrayOf(0f, 0.46f, 0.80f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, fadeBottom, fillPaint)
                fillPaint.shader = null

                // Subtle occasional sheet-lightning flash illuminating the upper storm sky.
                val flashAlpha = sampleSubtleStormFlash(elapsedSec)
                if (flashAlpha > 0.005f) {
                    val flashX = w * (0.24f + 0.52f * hash01(floor(elapsedSec / 11f).toInt() * 73 + 19))
                    val flashY = h * 0.12f
                    val glowR = max(w, h) * 0.72f
                    drawWithHorizonFadeMask(canvas, w, h) {
                        drawUnitShaderEllipse(
                            canvas = canvas,
                            cx = flashX,
                            cy = flashY,
                            rx = glowR * 1.10f,
                            ry = min(glowR * 0.46f, h * 0.36f),
                            angleDeg = 0f,
                            shader = sheetLightningShader,
                            alpha = flashAlpha,
                        )
                    }
                }

                // Dark brooding storm cloud canopy packed across the upper sky with soft horizon fade.
                drawCloudFormationDeck(
                    canvas = canvas,
                    w = w,
                    h = h,
                    elapsedSec = elapsedSec,
                    formations = stormCanopyFormations,
                    bodyShaders = stormBodyShaders,
                    highlightShaders = stormHighlightShaders,
                    shadowShaders = stormShadowShaders,
                    alphaScale = if (hasCustomPhoto) 0.98f else 0.92f,
                    lightningBoost = flashAlpha * 1.4f,
                )
            }

            SeasonalAtmospherePreset.SNOW -> {
                // Crisp alpine frost upper-sky tint fading smoothly to 0% by the horizon.
                val fadeBottom = h * SKY_HORIZON_FADE_END
                fillPaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    fadeBottom,
                    intArrayOf(
                        Color.argb(if (hasCustomPhoto) 82 else 40, 180, 208, 238),
                        Color.argb(if (hasCustomPhoto) 44 else 22, 146, 176, 214),
                        Color.argb(if (hasCustomPhoto) 14 else 6, 180, 204, 232),
                        Color.argb(0, 204, 220, 240),
                    ),
                    floatArrayOf(0f, 0.48f, 0.80f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, fadeBottom, fillPaint)
                fillPaint.shader = null
            }

            SeasonalAtmospherePreset.CLEAR_NIGHT -> {
                if (hasCustomPhoto) {
                    if (!adaptiveNightManaged) {
                        // Deep nocturnal indigo/navy color shift turning daylight photography into starry night silhouettes
                        fillPaint.shader = LinearGradient(
                            0f,
                            0f,
                            0f,
                            h,
                            intArrayOf(
                                Color.argb(176, 4, 9, 24),
                                Color.argb(128, 10, 20, 44),
                                Color.argb(156, 4, 8, 18),
                            ),
                            floatArrayOf(0f, 0.52f, 1f),
                            Shader.TileMode.CLAMP,
                        )
                        canvas.drawRect(0f, 0f, w, h, fillPaint)
                        fillPaint.shader = null
                    } else if (adaptiveNightStrength <= 0.002f) {
                        // If CLEAR_NIGHT is previewed during daytime, still scale tint gently by brightness
                        // while leaving dark night photos (< 0.35f) crisp and untouched.
                        val previewFactor = AdaptiveNightDimming.computeBrightnessFactor(activeMediaBrightnessScore)
                        if (previewFactor > 0.002f) {
                            adaptiveNightDimmingPass.draw(canvas, w, h, previewFactor)
                        }
                    }

                    // Twinkling upper-sky starfield
                    val densityScale = max(1f, min(w, h) / 420f)
                    for (i in defaultStars.indices) {
                        val s = defaultStars[i]
                        val twinkle = 0.65f + 0.35f * sin(elapsedSec * 1.4f + i * 0.9f)
                        val alpha = (s.alpha * 0.78f * twinkle).roundToInt().coerceIn(20, 235)
                        fillPaint.color = Color.argb(alpha, 226, 240, 255)
                        canvas.drawCircle(
                            s.xNorm * w,
                            s.yNorm * h * 0.56f,
                            s.radius * densityScale,
                            fillPaint,
                        )
                    }

                    // Soft moon halo + crisp lunar orb
                    val moonX = w * 0.78f
                    val moonY = h * 0.18f
                    fillPaint.shader = RadialGradient(
                        moonX,
                        moonY,
                        min(w, h) * 0.28f,
                        intArrayOf(
                            Color.argb(104, 224, 242, 254),
                            Color.argb(34, 148, 197, 255),
                            Color.argb(0, 10, 18, 36),
                        ),
                        floatArrayOf(0f, 0.38f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                    canvas.drawRect(0f, 0f, w, h, fillPaint)
                    fillPaint.shader = null

                    fillPaint.color = Color.argb(205, 240, 249, 255)
                    canvas.drawCircle(moonX, moonY, min(w, h) * 0.024f, fillPaint)

                    // Subtle silver moonlight shimmer across lower water horizon
                    val shimmerAlpha = (26 + (sin(elapsedSec * 1.2f) * 8f)).roundToInt().coerceIn(14, 42)
                    fillPaint.shader = LinearGradient(
                        moonX,
                        h * 0.62f,
                        moonX,
                        h * 0.96f,
                        intArrayOf(
                            Color.argb(0, 186, 220, 255),
                            Color.argb(shimmerAlpha, 200, 228, 255),
                            Color.argb(0, 14, 28, 56),
                        ),
                        floatArrayOf(0f, 0.45f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                    canvas.drawRect(moonX - w * 0.12f, h * 0.62f, moonX + w * 0.12f, h * 0.96f, fillPaint)
                    fillPaint.shader = null
                } else {
                    // Soft subtle horizon twilight glow on default starry night scene
                    fillPaint.shader = LinearGradient(
                        0f,
                        h * 0.55f,
                        0f,
                        h * 0.85f,
                        intArrayOf(
                            Color.argb(0, 180, 118, 74),
                            Color.argb(38, 186, 122, 76),
                            Color.argb(0, 10, 16, 30),
                        ),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                    canvas.drawRect(0f, h * 0.55f, w, h * 0.85f, fillPaint)
                    fillPaint.shader = null
                }

                // Smooth early-dawn / late-dusk amber fade constrained to upper sky during twilight window edges.
                if (liveTwilight.total > 0.001f) {
                    val twilightScale = computeDuskDawnProgressionScale(
                        rawProgression = liveTwilight.total * MAX_DUSK_DAWN_PROGRESSION_ALPHA,
                        isLockScreen = isLockScreenLayer,
                    )
                    drawDirectionalDawnDuskAmber(
                        canvas = canvas,
                        w = w,
                        h = h,
                        elapsedSec = elapsedSec,
                        dawnWeight = liveTwilight.dawn,
                        duskWeight = liveTwilight.dusk,
                        duskScale = twilightScale,
                        skyStrengthScale = 1f,
                        hasCustomPhoto = hasCustomPhoto,
                    )
                }
            }
        }
    }

    private fun updateAndDrawLayer(
        canvas: Canvas,
        slot: LayerRuntime,
        w: Float,
        h: Float,
        dt: Float,
        elapsedSec: Float,
    ) {
        val type = slot.type
        if (type == SeasonalWeatherType.NONE) return
        val scaleFactor = max(0.85f, min(w, h) / 412f)

        when (type) {
            SeasonalWeatherType.SNOW -> {
                val speedMult = slot.params["speed"] ?: 1.1f
                val sizeMult = (slot.params["size"] ?: 1.1f) * scaleFactor
                val wind = (slot.params["wind"] ?: 0.4f) * 35f * scaleFactor

                fillPaint.shader = null
                for (i in 0 until slot.particles.size) {
                    val f = slot.particles[i]
                    f.y += f.vy * speedMult * scaleFactor * dt
                    f.x += (wind * f.depth + sin(elapsedSec * f.swayFreq + f.phase) * f.swayAmp * scaleFactor) * dt

                    if (f.y > h + 18f * scaleFactor) {
                        f.y = -15f * scaleFactor
                        f.x = Random.nextFloat() * (w + 100f) - 50f
                    }
                    if (f.x > w + 40f * scaleFactor) f.x = -40f * scaleFactor
                    if (f.x < -40f * scaleFactor) f.x = w + 40f * scaleFactor

                    fillPaint.color = Color.argb((f.alpha * 255f).roundToInt().coerceIn(0, 255), 255, 255, 255)
                    canvas.drawCircle(f.x, f.y, f.radius * sizeMult, fillPaint)
                }
            }

            SeasonalWeatherType.RAIN -> {
                val isStorm = atmospherePreset == SeasonalAtmospherePreset.THUNDERSTORM
                val baseSpeed = slot.params["speed"] ?: 1.3f
                val speedMult = if (isStorm) baseSpeed * 1.18f else baseSpeed * 0.72f
                val rawLen = slot.params["length"] ?: 26f
                // Significantly shorter natural streaks for regular rain; dense wind-angled short streaks for storm.
                val streakLen = rawLen * (if (isStorm) 0.50f else 0.42f) * scaleFactor
                val baseWindDeg = slot.params["windAngle"] ?: if (isStorm) -22f else -8f
                val gustDeg = if (isStorm) sin(elapsedSec * 0.78f) * 3.8f + cos(elapsedSec * 1.4f) * 1.6f else sin(elapsedSec * 0.45f) * 1.0f
                val angleRad = ((baseWindDeg + gustDeg) * PI / 180.0).toFloat()
                val sinA = sin(angleRad)
                val cosA = cos(angleRad)

                for (i in 0 until slot.particles.size) {
                    val r = slot.particles[i]
                    val velocity = r.vy * speedMult * scaleFactor
                    r.x += sinA * velocity * dt
                    r.y += cosA * velocity * dt

                    if (r.y > h + streakLen * 2f) {
                        r.y = -streakLen - Random.nextFloat() * 40f
                        r.x = Random.nextFloat() * (w + 200f) - 100f
                    }
                    if (r.x > w + 100f) r.x = -100f
                    if (r.x < -100f) r.x = w + 100f

                    val len = streakLen * (0.72f + 0.50f * r.depth)
                    val dx = sinA * len
                    val dy = cosA * len
                    val midX = r.x - dx * 0.5f
                    val midY = r.y - dy * 0.5f
                    val headAlpha = (r.alpha * 255f).roundToInt().coerceIn(0, 255)
                    val tailAlpha = (r.alpha * 0.36f * 255f).roundToInt().coerceIn(0, 255)
                    val widthPx = r.strokeWidth * scaleFactor

                    // Tapered 2-segment raindrop streak (soft trailing tail + crisper leading head).
                    strokePaint.color = Color.argb(tailAlpha, 196, 224, 255)
                    strokePaint.strokeWidth = widthPx * 0.78f
                    canvas.drawLine(r.x - dx, r.y - dy, midX, midY, strokePaint)

                    strokePaint.color = Color.argb(headAlpha, 212, 232, 255)
                    strokePaint.strokeWidth = widthPx
                    canvas.drawLine(midX, midY, r.x, r.y, strokePaint)

                    // Extra dense background rain sheet during storms.
                    if (isStorm) {
                        val bgX = (r.x + w * 0.37f + i * 19f) % (w + 120f) - 60f
                        val bgY = (r.y + h * 0.43f + i * 29f) % (h + streakLen * 2f) - streakLen
                        val bgLen = len * 0.68f
                        strokePaint.color = Color.argb((headAlpha * 0.44f).roundToInt().coerceIn(0, 255), 184, 210, 240)
                        strokePaint.strokeWidth = widthPx * 0.72f
                        canvas.drawLine(bgX, bgY, bgX - sinA * bgLen, bgY - cosA * bgLen, strokePaint)
                    }
                }
            }

            SeasonalWeatherType.LIGHTNING -> {
                val freq = slot.params["frequency"] ?: 4f
                val brightness = slot.params["brightness"] ?: 1.0f
                val complexity = (slot.params["complexity"] ?: 3f).roundToInt()
                val skyGlow = slot.params["skyGlow"] ?: 0.45f

                slot.nextBoltTimer -= dt
                if (slot.nextBoltTimer <= 0f) {
                    spawnLightningBolt(slot, w, h, complexity)
                    val baseInterval = max(0.45f, (11f - freq) * 0.55f)
                    slot.nextBoltTimer = baseInterval * (0.45f + Random.nextFloat() * 1.1f)
                }

                if (slot.flashAlpha > 0.01f && skyGlow > 0f) {
                    val flashAlphaByte = (slot.flashAlpha * skyGlow * 0.65f * 255f)
                        .roundToInt()
                        .coerceIn(0, 255)
                    fillPaint.shader = RadialGradient(
                        w * 0.5f,
                        h * 0.15f,
                        max(w, h) * 0.85f,
                        Color.argb(flashAlphaByte, 216, 232, 255),
                        Color.argb(0, 147, 197, 253),
                        Shader.TileMode.CLAMP,
                    )
                    canvas.drawRect(0f, 0f, w, h, fillPaint)
                    fillPaint.shader = null
                    slot.flashAlpha *= 0.04f.pow(dt)
                }

                for (b in slot.bolts.lastIndex downTo 0) {
                    val bolt = slot.bolts[b]
                    bolt.life -= dt
                    if (bolt.life <= 0f) {
                        slot.bolts.removeAt(b)
                        continue
                    }

                    val alpha = min(1f, (bolt.life / bolt.maxLife) * 1.4f) * brightness
                    val outerAlpha = (alpha * 0.45f * 255f).roundToInt().coerceIn(0, 255)
                    val coreAlpha = (min(1f, alpha) * 255f).roundToInt().coerceIn(0, 255)

                    for (seg in bolt.segments) {
                        val isMain = seg.depth == 0
                        strokePaint.color = Color.argb(outerAlpha, 125, 211, 252)
                        strokePaint.strokeWidth = (if (isMain) 7f else 3.5f) * scaleFactor
                        canvas.drawLine(seg.x1, seg.y1, seg.x2, seg.y2, strokePaint)

                        strokePaint.color = Color.argb(coreAlpha, 255, 255, 255)
                        strokePaint.strokeWidth = (if (isMain) 2.4f else 1.1f) * scaleFactor
                        canvas.drawLine(seg.x1, seg.y1, seg.x2, seg.y2, strokePaint)
                    }
                }
            }

            SeasonalWeatherType.LEAVES -> {
                val speedMult = slot.params["speed"] ?: 1.0f
                val swayMult = slot.params["sway"] ?: 1.2f
                val sizeMult = (slot.params["size"] ?: 1.1f) * scaleFactor

                fillPaint.shader = null
                for (i in 0 until slot.particles.size) {
                    val lf = slot.particles[i]
                    lf.y += lf.vy * speedMult * scaleFactor * dt
                    lf.x += (lf.vxBase * scaleFactor + sin(elapsedSec * lf.swayFreq * swayMult + lf.phase) * lf.swayAmp * swayMult * scaleFactor) * dt
                    lf.rot += lf.rotSpeed * swayMult * dt
                    lf.flipPhase += lf.flipSpeed * dt

                    if (lf.y > h + 32f * scaleFactor) {
                        lf.y = -25f * scaleFactor
                        lf.x = Random.nextFloat() * (w + 120f) - 60f
                    }
                    if (lf.x > w + 50f * scaleFactor) lf.x = -50f * scaleFactor
                    if (lf.x < -50f * scaleFactor) lf.x = w + 50f * scaleFactor

                    val sz = lf.radius * sizeMult
                    val flipScaleY = 0.35f + 0.65f * abs(cos(lf.flipPhase))

                    canvas.save()
                    canvas.translate(lf.x, lf.y)
                    canvas.rotate((lf.rot * 180f / PI.toFloat()))
                    canvas.scale(1f, flipScaleY)

                    fillPaint.color = lf.colorInt
                    path.reset()
                    path.moveTo(0f, -sz)
                    path.quadTo(sz * 0.95f, -sz * 0.25f, 0f, sz)
                    path.quadTo(-sz * 0.95f, -sz * 0.25f, 0f, -sz)
                    path.close()
                    canvas.drawPath(path, fillPaint)

                    strokePaint.color = Color.argb(90, 60, 20, 5)
                    strokePaint.strokeWidth = 0.8f * scaleFactor
                    canvas.drawLine(0f, -sz * 0.7f, 0f, sz * 0.95f, strokePaint)

                    canvas.restore()
                }
            }

            SeasonalWeatherType.FOG -> {
                val density = slot.params["density"] ?: 0.55f
                val driftSpeed = slot.params["speed"] ?: 0.8f
                val coverage = slot.params["height"] ?: 0.65f
                val turbulence = slot.params["turbulence"] ?: 1.0f

                if (slot.fogBanks.isEmpty()) {
                    createFogBanks(slot.fogBanks)
                }

                // Restrict ambient sky-haze wash to the upper sky with a smooth fade to 0% by the horizon.
                val effectiveSkyCoverage = (coverage * 0.72f).coerceIn(0.28f, SKY_HORIZON_FADE_END)
                val hazeBottom = h * effectiveSkyCoverage
                if (cachedHazeShader == null ||
                    cachedHazeWidth != w ||
                    cachedHazeHeight != h ||
                    cachedHazeDensity != density ||
                    cachedHazeCoverage != coverage
                ) {
                    cachedHazeWidth = w
                    cachedHazeHeight = h
                    cachedHazeDensity = density
                    cachedHazeCoverage = coverage
                    cachedHazeTop = hazeBottom
                    hazeGradientColors[0] = Color.argb(
                        (density * 0.36f * 255f).roundToInt().coerceIn(0, 112),
                        208,
                        220,
                        236,
                    )
                    hazeGradientColors[1] = Color.argb(
                        (density * 0.18f * 255f).roundToInt().coerceIn(0, 64),
                        202,
                        216,
                        234,
                    )
                    hazeGradientColors[2] = Color.argb(0, 203, 218, 236)
                    cachedHazeShader = LinearGradient(
                        0f,
                        0f,
                        0f,
                        hazeBottom.coerceAtLeast(1f),
                        hazeGradientColors,
                        fogGradientStopsHaze,
                        Shader.TileMode.CLAMP,
                    )
                }
                fillPaint.shader = cachedHazeShader
                canvas.drawRect(0f, 0f, w, cachedHazeTop, fillPaint)
                fillPaint.shader = null

                val warmSprite = getOrCreateFogSprite(warmTint = true)
                val coolSprite = getOrCreateFogSprite(warmTint = false)

                val baseDriftPx = 34f * driftSpeed * scaleFactor
                drawWithHorizonFadeMask(canvas, w, h) {
                    for (bank in slot.fogBanks) {
                        bank.x += baseDriftPx * bank.speedFactor * dt
                        val wrapMargin = computeFogWrapMarginPx(
                            radiusX = bank.radiusX,
                            swirlAmpX = bank.swirlAmpX,
                            turbulence = turbulence,
                            scaleFactor = scaleFactor,
                        )
                        if (bank.x > w + wrapMargin) {
                            bank.x -= (w + wrapMargin * 2f)
                        } else if (bank.x < -wrapMargin) {
                            bank.x += (w + wrapMargin * 2f)
                        }

                        val swirlX = sin(elapsedSec * bank.swirlFreq * turbulence + bank.phase) *
                            bank.swirlAmpX * turbulence * scaleFactor
                        val swirlY = cos(elapsedSec * bank.swirlFreq * 0.85f * turbulence + bank.phase) *
                            bank.swirlAmpY * turbulence * scaleFactor

                        // Constrain mist banks to the upper sky so the lower half stays clear and vibrant.
                        val anchorY = h * (bank.yRatio * effectiveSkyCoverage / SKY_HORIZON_FADE_END)
                        val cx = bank.x + swirlX
                        val cy = (anchorY + swirlY).coerceAtMost(h * SKY_CLOUD_MAX_Y_NORM - bank.radiusY)

                        // Soft dual-harmonic opacity waves as mist banks roll horizontally.
                        val primaryWave = 0.5f + 0.5f * sin(elapsedSec * bank.waveFreq + bank.phase)
                        val rippleWave = 0.5f + 0.5f * cos(elapsedSec * bank.waveFreq * 0.58f + cx / max(1f, w) * 3.8f)
                        val opacityMod = 0.58f + 0.42f * (primaryWave * 0.72f + rippleWave * 0.28f)
                        val alphaCenter = min(0.56f, density * bank.alphaWeight * opacityMod)
                        val sprite = if (bank.warmTint) warmSprite else coolSprite

                        fogBitmapPaint.alpha = (alphaCenter * 255f).roundToInt().coerceIn(0, 255)
                        dstRect.set(
                            cx - bank.radiusX,
                            cy - bank.radiusY,
                            cx + bank.radiusX,
                            cy + bank.radiusY,
                        )
                        canvas.drawBitmap(sprite, fogSrcRect, dstRect, fogBitmapPaint)

                        // Secondary trailing rolling mist wisp for organic bank silhouette.
                        val wispX = cx - bank.radiusX * 0.42f
                        val wispY = cy - bank.radiusY * 0.16f
                        val wispRx = bank.radiusX * 0.70f
                        val wispRy = bank.radiusY * 0.72f
                        fogBitmapPaint.alpha = (alphaCenter * 0.62f * 255f).roundToInt().coerceIn(0, 255)
                        dstRect.set(wispX - wispRx, wispY - wispRy, wispX + wispRx, wispY + wispRy)
                        canvas.drawBitmap(sprite, fogSrcRect, dstRect, fogBitmapPaint)
                    }
                }
            }
        }
    }

    private fun createParticle(type: String, spawnAtTop: Boolean): Particle {
        val w = widthPx.toFloat().coerceAtLeast(320f)
        val h = heightPx.toFloat().coerceAtLeast(640f)
        val x = Random.nextFloat() * (w + 160f) - 80f
        val y = if (spawnAtTop) (-20f - Random.nextFloat() * 80f) else (Random.nextFloat() * h)

        return when (type) {
            SeasonalWeatherType.SNOW -> {
                val depth = 0.4f + Random.nextFloat() * 0.8f
                Particle(
                    x = x,
                    y = y,
                    depth = depth,
                    radius = (1.5f + Random.nextFloat() * 2.8f) * depth,
                    vy = (28f + Random.nextFloat() * 48f) * depth,
                    swayAmp = 12f + Random.nextFloat() * 24f,
                    swayFreq = 0.8f + Random.nextFloat() * 1.6f,
                    phase = Random.nextFloat() * (PI * 2f).toFloat(),
                    alpha = 0.45f + depth * 0.45f,
                )
            }
            SeasonalWeatherType.RAIN -> {
                val depth = 0.5f + Random.nextFloat() * 0.7f
                Particle(
                    x = x,
                    y = y,
                    depth = depth,
                    vy = (280f + Random.nextFloat() * 170f) * depth,
                    alpha = 0.24f + depth * 0.40f,
                    strokeWidth = 0.85f + depth * 0.80f,
                )
            }
            SeasonalWeatherType.LEAVES -> {
                val depth = 0.55f + Random.nextFloat() * 0.65f
                Particle(
                    x = x,
                    y = y,
                    depth = depth,
                    radius = (7f + Random.nextFloat() * 8f) * depth,
                    vy = (38f + Random.nextFloat() * 52f) * depth,
                    vxBase = (Random.nextFloat() - 0.5f) * 28f,
                    swayAmp = 28f + Random.nextFloat() * 48f,
                    swayFreq = 1.0f + Random.nextFloat() * 1.4f,
                    phase = Random.nextFloat() * (PI * 2f).toFloat(),
                    rot = Random.nextFloat() * (PI * 2f).toFloat(),
                    rotSpeed = (Random.nextFloat() - 0.5f) * 3.5f,
                    flipPhase = Random.nextFloat() * (PI * 2f).toFloat(),
                    flipSpeed = 2.0f + Random.nextFloat() * 3.0f,
                    colorInt = leafColors[Random.nextInt(leafColors.size)],
                )
            }
            else -> Particle(x = x, y = y, depth = 1f)
        }
    }

    private fun createFogBanks(out: MutableList<FogBank>) {
        val w = widthPx.toFloat().coerceAtLeast(320f)
        val h = heightPx.toFloat().coerceAtLeast(640f)
        val count = 12
        for (i in 0 until count) {
            val layerRatio = i.toFloat() / (count - 1).toFloat()
            val radiusX = w * (0.32f + Random.nextFloat() * 0.26f)
            val radiusY = h * (0.052f + layerRatio * 0.028f + Random.nextFloat() * 0.016f)
            out.add(
                FogBank(
                    x = Random.nextFloat() * (w + radiusX * 2f) - radiusX,
                    yRatio = 0.08f + layerRatio * 0.30f,
                    radiusX = radiusX,
                    radiusY = radiusY,
                    speedFactor = (0.45f + layerRatio * 0.75f) * (if (i % 4 == 1) -0.60f else 1f),
                    phase = Random.nextFloat() * (PI * 2f).toFloat(),
                    swirlFreq = 0.25f + Random.nextFloat() * 0.40f,
                    swirlAmpX = 16f + Random.nextFloat() * 28f,
                    swirlAmpY = 4f + Random.nextFloat() * 8f,
                    waveFreq = 0.48f + Random.nextFloat() * 0.45f,
                    alphaWeight = 0.26f + layerRatio * 0.26f,
                    warmTint = i % 3 == 0,
                ),
            )
        }
    }

    private inline fun drawWithHorizonFadeMask(
        canvas: Canvas,
        w: Float,
        h: Float,
        drawContent: () -> Unit,
    ) {
        val maskBottom = (h * SKY_HORIZON_FADE_END).coerceAtLeast(1f)
        val saveCount = canvas.saveLayer(0f, 0f, w, maskBottom, null)
        try {
            drawContent()
            shaderMatrix.reset()
            shaderMatrix.setScale(1f, h)
            horizonMaskShader.setLocalMatrix(shaderMatrix)
            horizonMaskPaint.shader = horizonMaskShader
            canvas.drawRect(0f, 0f, w, maskBottom, horizonMaskPaint)
        } finally {
            canvas.restoreToCount(saveCount)
        }
    }

    private fun sampleLiveDawnDuskWeights(): DawnDuskWeights {
        val nowMs = System.currentTimeMillis()
        if (cachedTwilightCheckMs < 0L || abs(nowMs - cachedTwilightCheckMs) >= 1000L) {
            cachedTwilightCheckMs = nowMs
            val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
            val currentMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60f +
                cal.get(Calendar.MINUTE) +
                cal.get(Calendar.SECOND) / 60f
            cachedLiveTwilight = computeDawnDuskWeights(
                currentMinutes = currentMinutes,
                sunriseMinutes = solarSunriseMinutes,
                sunsetMinutes = solarSunsetMinutes,
            )
        }
        return cachedLiveTwilight
    }

    private fun drawSkyConstrainedShader(
        canvas: Canvas,
        w: Float,
        skyHeight: Float,
        shader: Shader,
        alpha: Float,
    ) {
        val alphaByte = (alpha * 255f).roundToInt().coerceIn(0, 255)
        if (alphaByte <= 0 || w <= 1f || skyHeight <= 1f) return
        shaderPaint.shader = shader
        shaderPaint.color = Color.WHITE
        shaderPaint.alpha = alphaByte
        shaderMatrix.reset()
        shaderMatrix.setScale(w, skyHeight)
        shader.setLocalMatrix(shaderMatrix)
        canvas.drawRect(0f, 0f, w, skyHeight, shaderPaint)
    }

    private fun drawDirectionalDawnDuskAmber(
        canvas: Canvas,
        w: Float,
        h: Float,
        elapsedSec: Float,
        dawnWeight: Float,
        duskWeight: Float,
        duskScale: Float,
        skyStrengthScale: Float,
        hasCustomPhoto: Boolean,
    ) {
        val totalDir = dawnWeight + duskWeight
        val photoFactor = if (hasCustomPhoto) 1f else 0.90f
        val baseAlpha = (duskScale * skyStrengthScale * photoFactor).coerceIn(0f, 1f)
        if (totalDir <= 0.001f || baseAlpha <= 0.001f) return

        val dawnShare = (dawnWeight / totalDir).coerceIn(0f, 1f)
        val duskShare = (duskWeight / totalDir).coerceIn(0f, 1f)
        val skyHeight = (h * SKY_HORIZON_FADE_END).coerceAtLeast(1f)

        drawWithHorizonFadeMask(canvas, w, h) {
            if (dawnShare > 0.001f) {
                val dawnAlpha = baseAlpha * dawnShare
                val breath = 0.92f + 0.08f * sin((2f * PI.toFloat() * elapsedSec / 13.5f))
                drawSkyConstrainedShader(
                    canvas = canvas,
                    w = w,
                    skyHeight = skyHeight,
                    shader = sunriseLinearShader,
                    alpha = dawnAlpha * breath,
                )
                drawUnitShaderEllipse(
                    canvas = canvas,
                    cx = w * 0.14f,
                    cy = h * 0.36f,
                    rx = w * 0.78f,
                    ry = h * 0.24f,
                    angleDeg = -8f,
                    shader = sunriseRadialShader,
                    alpha = (0.42f + 0.08f * breath) * dawnAlpha,
                )
            }

            if (duskShare > 0.001f) {
                val duskAlpha = baseAlpha * duskShare
                val breath = 0.92f + 0.08f * sin((2f * PI.toFloat() * elapsedSec / 14.2f) + 1.1f)
                drawSkyConstrainedShader(
                    canvas = canvas,
                    w = w,
                    skyHeight = skyHeight,
                    shader = sunsetLinearShader,
                    alpha = duskAlpha * breath,
                )
                drawUnitShaderEllipse(
                    canvas = canvas,
                    cx = w * 0.86f,
                    cy = h * 0.36f,
                    rx = w * 0.78f,
                    ry = h * 0.24f,
                    angleDeg = 8f,
                    shader = sunsetRadialShader,
                    alpha = (0.42f + 0.08f * breath) * duskAlpha,
                )
            }
        }
    }

    private fun drawCloudFormationDeck(
        canvas: Canvas,
        w: Float,
        h: Float,
        elapsedSec: Float,
        formations: List<CloudFormation>,
        bodyShaders: Array<RadialGradient>,
        highlightShaders: Array<RadialGradient>,
        shadowShaders: Array<RadialGradient>,
        alphaScale: Float,
        lightningBoost: Float = 0f,
    ) {
        drawWithHorizonFadeMask(canvas, w, h) {
            for (i in formations.indices) {
                val cloud = formations[i]
                val baseRx = w * cloud.widthNorm
                val baseRy = h * cloud.heightNorm
                val spanX = w + baseRx * 2.5f
                val uX = wrapUnit(cloud.phaseX + cloud.speedX * elapsedSec)
                val cx = -baseRx * 1.25f + uX * spanX
                val bobY = sin((2f * PI.toFloat() * elapsedSec / cloud.bobPeriodSec) + cloud.bobPhase) * h * 0.006f
                val maxCenterY = (h * SKY_CLOUD_MAX_Y_NORM - baseRy * 0.84f).coerceAtLeast(0f)
                val cy = (h * cloud.yNorm + bobY).coerceAtMost(maxCenterY)
                val cloudAlpha = cloud.alpha * alphaScale

                val bodyShader = bodyShaders[cloud.layerIndex.coerceIn(0, bodyShaders.lastIndex)]
                val highlightShader = highlightShaders[cloud.layerIndex.coerceIn(0, highlightShaders.lastIndex)]
                val shadowShader = shadowShaders[cloud.layerIndex.coerceIn(0, shadowShaders.lastIndex)]

                // Cool flat-ish cloud base / shadow underside for sculpted volume.
                drawUnitShaderEllipse(
                    canvas = canvas,
                    cx = cx,
                    cy = cy + baseRy * 0.28f,
                    rx = baseRx * 0.92f,
                    ry = baseRy * 0.56f,
                    angleDeg = 0f,
                    shader = shadowShader,
                    alpha = cloudAlpha * 0.90f,
                )

                for (j in cloud.lobes.indices) {
                    val lobe = cloud.lobes[j]
                    val lx = cx + baseRx * lobe.dxNorm
                    val ly = cy + baseRy * lobe.dyNorm
                    val lrx = baseRx * lobe.rxScale
                    val lry = baseRy * lobe.ryScale
                    drawUnitShaderEllipse(
                        canvas = canvas,
                        cx = lx,
                        cy = ly,
                        rx = lrx,
                        ry = lry,
                        angleDeg = 0f,
                        shader = if (lobe.isHighlight) highlightShader else bodyShader,
                        alpha = (cloudAlpha * lobe.alphaScale).coerceAtMost(0.95f),
                    )
                    if (lightningBoost > 0.01f && lobe.isHighlight) {
                        drawUnitShaderEllipse(
                            canvas = canvas,
                            cx = lx,
                            cy = ly - lry * 0.12f,
                            rx = lrx * 0.95f,
                            ry = lry * 0.85f,
                            angleDeg = 0f,
                            shader = highlightShader,
                            alpha = (lightningBoost * 0.55f).coerceAtMost(0.45f),
                        )
                    }
                }
            }
        }
    }

    private fun drawGlassDroplets(
        canvas: Canvas,
        w: Float,
        h: Float,
        elapsedSec: Float,
        isStorm: Boolean,
        scaleFactor: Float,
    ) {
        val droplets = if (isStorm) stormGlassDroplets else rainGlassDroplets
        val windSlant = if (isStorm) 0.13f else 0.045f
        val dpPx = scaleFactor * 1.15f

        for (i in droplets.indices) {
            val d = droplets[i]
            val rawCycle = d.phaseOffset + elapsedSec / d.cycleSec
            val cycleIdx = floor(rawCycle.toDouble()).toInt()
            val p = rawCycle - cycleIdx

            val fadeAlpha = when {
                p < 0.14f -> smoothstep(0f, 0.14f, p)
                p > 0.86f -> 1f - smoothstep(0.86f, 1f, p)
                else -> 1f
            }
            if (fadeAlpha <= 0.01f) continue

            val seed = i * 7919 + cycleIdx * 104729
            val startX = (0.04f + 0.92f * hash01(seed)) * w
            val startY = (0.05f + 0.84f * hash01(seed + 31)) * h

            // Static beading & gradual growth on glass.
            val growT = smoothstep(0.02f, d.dripStartFrac, p)
            var radiusScale = 0.42f + 0.44f * growT
            val baseRadiusPx = d.radiusDp * dpPx

            // Optional micro-bead coalescence into main droplet.
            if (d.hasMerger) {
                val mergeStart = d.mergeFrac - 0.10f
                val mergeEnd = d.mergeFrac + 0.04f
                if (p < mergeEnd) {
                    val appear = smoothstep(0.06f, 0.20f, p)
                    val pull = smoothstep(mergeStart, mergeEnd, p)
                    val distPx = baseRadiusPx * (2.2f * (1f - pull))
                    val nx = startX + cos(d.mergeAngleRad) * distPx
                    val ny = startY + sin(d.mergeAngleRad) * distPx
                    val nr = baseRadiusPx * (0.36f + 0.22f * smoothstep(0.08f, mergeStart, p)) * (1f - 0.45f * pull)
                    val nAlpha = d.maxAlpha * 0.82f * appear * (1f - pull * 0.75f)
                    if (nAlpha > 0.01f && nr > 0.6f) {
                        drawSingleGlassBead(canvas, nx, ny, nr, nr * 1.05f, nAlpha)
                    }
                }
                radiusScale += 0.28f * smoothstep(d.mergeFrac - 0.03f, d.mergeFrac + 0.05f, p)
            }

            // Static cling first; occasional gravity drip with stick-slip hesitation.
            val slideProgress = if (!d.canDrip || p <= d.dripStartFrac) {
                0f
            } else {
                val rawS = ((p - d.dripStartFrac) / (0.88f - d.dripStartFrac)).coerceIn(0f, 1f)
                val smoothAccel = rawS * rawS * 0.68f + rawS * 0.32f
                val hesitation = sin(rawS * 5f * PI.toFloat() + d.wobblePhase) * 0.022f * rawS * (1f - rawS)
                (smoothAccel + hesitation).coerceIn(0f, 1f)
            }

            val slideY = slideProgress * (d.slideDistanceDp * dpPx)
            val wobbleX = sin(slideProgress * 5f * PI.toFloat() + d.wobblePhase) * baseRadiusPx * 0.42f * slideProgress
            val slideX = slideY * windSlant + wobbleX
            val cx = startX + slideX
            val cy = startY + slideY
            val rPx = baseRadiusPx * radiusScale
            val dropAlpha = d.maxAlpha * fadeAlpha

            // Faint wet trail + tiny residual micro-beads when dripping.
            if (d.canDrip && slideY > rPx * 1.3f) {
                val trailLen = min(slideY, d.trailMaxDp * dpPx)
                val tailY = cy - trailLen
                val tailX = cx - trailLen * windSlant
                strokePaint.color = Color.argb((dropAlpha * 0.26f * 255f).roundToInt().coerceIn(0, 255), 207, 224, 240)
                strokePaint.strokeWidth = max(1f, rPx * 0.42f)
                canvas.drawLine(tailX, tailY, cx, cy - rPx * 0.5f, strokePaint)

                for (k in 1..3) {
                    val frac = k * 0.27f
                    if (trailLen > rPx * (1.8f + k * 0.9f)) {
                        val mx = cx - (trailLen * frac) * windSlant + sin(k * 2.1f + d.wobblePhase) * rPx * 0.18f
                        val my = cy - trailLen * frac
                        val mr = max(0.9f, rPx * (0.28f - k * 0.04f))
                        drawSingleGlassBead(canvas, mx, my, mr, mr * 1.08f, dropAlpha * (0.50f - k * 0.10f))
                    }
                }
            }

            val stretchY = 1.06f + 0.36f * slideProgress
            val stretchX = 1.00f - 0.08f * slideProgress
            drawSingleGlassBead(canvas, cx, cy, rPx * stretchX, rPx * stretchY, dropAlpha)
        }
    }

    private fun drawSingleGlassBead(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        alpha: Float,
    ) {
        if (alpha <= 0.01f || rx <= 0.5f || ry <= 0.5f) return

        drawUnitShaderEllipse(
            canvas = canvas,
            cx = cx + rx * 0.08f,
            cy = cy + ry * 0.24f,
            rx = rx * 1.32f,
            ry = ry * 1.28f,
            angleDeg = 0f,
            shader = dropletShadowShader,
            alpha = alpha * 0.52f,
        )
        drawUnitShaderEllipse(
            canvas = canvas,
            cx = cx,
            cy = cy,
            rx = rx * 1.22f,
            ry = ry * 1.22f,
            angleDeg = 0f,
            shader = dropletBodyShader,
            alpha = alpha,
        )
        drawUnitShaderEllipse(
            canvas = canvas,
            cx = cx,
            cy = cy + ry * 0.34f,
            rx = rx * 0.68f,
            ry = ry * 0.44f,
            angleDeg = 0f,
            shader = dropletCausticShader,
            alpha = alpha * 0.72f,
        )
        fillPaint.shader = null
        fillPaint.color = Color.argb((alpha * 0.78f * 255f).roundToInt().coerceIn(0, 255), 255, 255, 255)
        canvas.drawCircle(cx - rx * 0.30f, cy - ry * 0.32f, max(0.8f, min(rx, ry) * 0.24f), fillPaint)
    }

    private fun drawUnitShaderEllipse(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        angleDeg: Float,
        shader: Shader,
        alpha: Float,
    ) {
        val alphaByte = (alpha * 255f).roundToInt().coerceIn(0, 255)
        if (alphaByte <= 0 || rx <= 0.5f || ry <= 0.5f) return

        shaderPaint.shader = shader
        shaderPaint.color = Color.WHITE
        shaderPaint.alpha = alphaByte

        if (angleDeg == 0f) {
            shaderMatrix.reset()
            shaderMatrix.setScale(rx, ry)
            shaderMatrix.postTranslate(cx, cy)
            shader.setLocalMatrix(shaderMatrix)
            canvas.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, shaderPaint)
        } else {
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(angleDeg)
            shaderMatrix.reset()
            shaderMatrix.setScale(rx, ry)
            shader.setLocalMatrix(shaderMatrix)
            canvas.drawOval(-rx, -ry, rx, ry, shaderPaint)
            canvas.restore()
        }
    }

    private fun sampleSubtleStormFlash(elapsedSec: Float): Float {
        // Deterministic ~11s storm flash windows with subtle double-flicker (first flash ~4s).
        val period = 11.5f
        val shifted = elapsedSec + 7.5f
        val idx = floor((shifted / period).toDouble()).toInt()
        val localT = shifted - idx * period
        val strikeOffset = 0.6f + hash01(idx * 313 + 7) * 2.2f
        val dt = localT - strikeOffset
        if (dt < 0f || dt > 0.74f) return 0f
        val peak = 0.19f + hash01(idx * 521 + 13) * 0.08f
        return when {
            dt < 0.08f -> peak * (dt / 0.08f)
            else -> {
                val u = ((dt - 0.08f) / 0.66f).coerceIn(0f, 1f)
                val decay = (1f - u).pow(2.4f)
                val flicker = if (u in 0.18f..0.42f) {
                    0.35f * sin(((u - 0.18f) / 0.24f) * PI.toFloat()).coerceAtLeast(0f)
                } else {
                    0f
                }
                (peak * (decay + flicker)).coerceIn(0f, 0.27f)
            }
        }
    }

    private data class CloudLayerDef(
        val count: Int,
        val yBase: Float,
        val yJitter: Float,
        val wMin: Float,
        val wMax: Float,
        val hMin: Float,
        val hMax: Float,
        val speed: Float,
        val alpha: Float,
        val layerIndex: Int,
        val isStratus: Boolean,
    )

    private fun buildProceduralClouds(
        seed: Int,
        layers: List<CloudLayerDef>,
    ): List<CloudFormation> = buildList {
        val rng = Random(seed)
        for (layer in layers) {
            val spacing = 1f / layer.count.coerceAtLeast(1)
            repeat(layer.count) { idx ->
                val lobes = if (layer.isStratus) {
                    listOf(
                        CloudLobe(-0.46f, 0.08f, 0.54f, 0.56f, 0.86f),
                        CloudLobe(0.44f, 0.10f, 0.56f, 0.54f, 0.84f),
                        CloudLobe(0.02f, 0.04f, 0.76f, 0.64f, 0.94f),
                        CloudLobe(-0.18f, -0.22f, 0.44f, 0.56f, 0.78f, isHighlight = true),
                        CloudLobe(0.20f, -0.18f, 0.38f, 0.50f, 0.72f, isHighlight = true),
                    )
                } else {
                    val asymmetry = (rng.nextFloat() - 0.5f) * 0.16f
                    listOf(
                        CloudLobe(0.0f, 0.14f, 0.82f, 0.54f, 0.92f),
                        CloudLobe(-0.48f, 0.04f, 0.46f, 0.64f, 0.90f),
                        CloudLobe(0.48f, 0.06f, 0.44f, 0.60f, 0.88f),
                        CloudLobe(-0.20f + asymmetry, -0.26f, 0.42f, 0.68f, 0.92f, isHighlight = true),
                        CloudLobe(0.16f + asymmetry, -0.34f, 0.48f, 0.76f, 0.96f, isHighlight = true),
                        CloudLobe(0.36f, -0.14f, 0.34f, 0.56f, 0.82f, isHighlight = true),
                    )
                }
                add(
                    CloudFormation(
                        phaseX = (idx * spacing + rng.nextFloat() * spacing * 0.42f) % 1f,
                        speedX = layer.speed * (0.90f + rng.nextFloat() * 0.20f),
                        yNorm = layer.yBase + (rng.nextFloat() - 0.5f) * 2f * layer.yJitter,
                        widthNorm = layer.wMin + rng.nextFloat() * (layer.wMax - layer.wMin),
                        heightNorm = layer.hMin + rng.nextFloat() * (layer.hMax - layer.hMin),
                        alpha = layer.alpha * (0.88f + rng.nextFloat() * 0.20f),
                        layerIndex = layer.layerIndex,
                        bobPeriodSec = 9.0f + rng.nextFloat() * 7.0f,
                        bobPhase = rng.nextFloat() * (2f * PI.toFloat()),
                        lobes = lobes,
                    ),
                )
            }
        }
    }

    private fun buildGlassDroplets(
        seed: Int,
        count: Int,
        cycleMin: Float,
        cycleMax: Float,
        radiusMin: Float,
        radiusMax: Float,
        slideMin: Float,
        slideMax: Float,
        trailMax: Float,
        alphaMin: Float,
        alphaMax: Float,
        dripRatio: Float,
        mergeRatio: Float,
    ): List<GlassDropletSpec> = buildList {
        val rng = Random(seed)
        repeat(count) { idx ->
            val canDrip = rng.nextFloat() < dripRatio
            val hasMerger = rng.nextFloat() < mergeRatio
            add(
                GlassDropletSpec(
                    phaseOffset = (idx / count.toFloat()) + rng.nextFloat() * (0.6f / count),
                    cycleSec = cycleMin + rng.nextFloat() * (cycleMax - cycleMin),
                    radiusDp = radiusMin + rng.nextFloat() * (radiusMax - radiusMin),
                    slideDistanceDp = if (canDrip) slideMin + rng.nextFloat() * (slideMax - slideMin) else 0f,
                    trailMaxDp = if (canDrip) trailMax else 0f,
                    maxAlpha = alphaMin + rng.nextFloat() * (alphaMax - alphaMin),
                    wobblePhase = rng.nextFloat() * 6.283f,
                    canDrip = canDrip,
                    dripStartFrac = 0.44f + rng.nextFloat() * 0.22f,
                    hasMerger = hasMerger,
                    mergeFrac = 0.24f + rng.nextFloat() * 0.20f,
                    mergeAngleRad = rng.nextFloat() * 6.283f,
                ),
            )
        }
    }

    private fun makeCumulusRadial(rgb: Int): RadialGradient {
        val base = rgb and 0x00FFFFFF
        return RadialGradient(
            0f, 0f, 1f,
            intArrayOf((0xFF shl 24) or base, (0xEB shl 24) or base, (0x78 shl 24) or base, base),
            floatArrayOf(0f, 0.50f, 0.80f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    private fun makeSoftRadial(rgb: Int): RadialGradient {
        val base = rgb and 0x00FFFFFF
        return RadialGradient(
            0f, 0f, 1f,
            intArrayOf((0xFF shl 24) or base, (0xBA shl 24) or base, (0x4D shl 24) or base, base),
            floatArrayOf(0f, 0.38f, 0.72f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    private fun wrapUnit(v: Float): Float {
        val m = v % 1f
        return if (m < 0f) m + 1f else m
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun hash01(seed: Int): Float {
        var x = seed xor (seed shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        return (x and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
    }

    private fun spawnLightningBolt(slot: LayerRuntime, w: Float, h: Float, complexity: Int) {
        val startX = w * (0.15f + Random.nextFloat() * 0.7f)
        val startY = 0f
        val endY = h * (0.48f + Random.nextFloat() * 0.34f)
        val endX = startX + (Random.nextFloat() - 0.5f) * (w * 0.25f)
        val segments = mutableListOf<BoltSegment>()

        fun buildBranch(x1: Float, y1: Float, x2: Float, y2: Float, displace: Float, depth: Int) {
            if (displace < 4f || depth > 6) {
                segments.add(BoltSegment(x1, y1, x2, y2, depth))
                return
            }
            val midX = (x1 + x2) * 0.5f + (Random.nextFloat() - 0.5f) * displace
            val midY = (y1 + y2) * 0.5f
            buildBranch(x1, y1, midX, midY, displace * 0.52f, depth)
            buildBranch(midX, midY, x2, y2, displace * 0.52f, depth)

            if (depth < complexity && Random.nextFloat() < 0.36f) {
                val forkAngle = (Random.nextFloat() - 0.5f) * 1.25f
                val branchLen = (y2 - y1) * (0.55f + Random.nextFloat() * 0.45f)
                val bx = midX + sin(forkAngle) * branchLen * 0.85f
                val by = midY + cos(forkAngle) * branchLen
                buildBranch(midX, midY, bx, by, displace * 0.45f, depth + 1)
            }
        }

        buildBranch(startX, startY, endX, endY, 110f * max(0.8f, min(w, h) / 412f), 0)
        slot.bolts.add(
            LightningBolt(
                segments = segments,
                life = 0.28f + Random.nextFloat() * 0.16f,
                maxLife = 0.38f,
            ),
        )
        slot.flashAlpha = 0.85f
    }
}
