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
import com.example.model.TwilightScheduleResolver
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
    private var twilightOffsetMinutes: Int = TwilightScheduleResolver.DEFAULT_OFFSET_MINUTES
    private var cachedTwilightCheckMs: Long = -1L
    private var cachedLiveTwilight: DawnDuskWeights = DawnDuskWeights(0f, 0f)
    private var configuredTopLuminance: Float? = null
    private var cachedTopLuminance: Float = TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
    private var cachedTopLumaBitmapId: Int = 0
    private var cachedTopLumaGenerationId: Int = 0
    private var cachedTopLumaBitmapDims: Long = 0L
    private var cachedTopLumaBackdropPreset: String? = null
    private var cachedCloudTintBucket: Int = -1
    private var cachedCloudShaders: AdaptiveCloudShaderSet? = null
    private var cachedOvercastTintBucket: Int = -1
    private var cachedOvercastShaders: AdaptiveCloudShaderSet? = null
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
    private val cloudFeatherMaskShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            0xFFFFFFFF.toInt(),
            0xFFFFFFFF.toInt(),
            0xB8FFFFFF.toInt(),
            0x4CFFFFFF,
            0x12FFFFFF,
            0x00FFFFFF,
        ),
        floatArrayOf(
            0f,
            TopLuminanceWeatherRules.CLOUD_FEATHER_FADE_START,
            0.36f,
            0.45f,
            0.51f,
            TopLuminanceWeatherRules.CLOUD_FEATHER_FADE_END,
        ),
        Shader.TileMode.CLAMP,
    )
    private val duskBlendMaskShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            0xFFFFFFFF.toInt(),
            0xFFFFFFFF.toInt(),
            0xCCFFFFFF.toInt(),
            0x72FFFFFF,
            0x26FFFFFF,
            0x00FFFFFF,
        ),
        floatArrayOf(
            0f,
            0.24f,
            0.42f,
            0.58f,
            0.70f,
            TopLuminanceWeatherRules.DUSK_VERTICAL_BLEND_END,
        ),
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

    private val duskCloudTopShader = TopLuminanceWeatherRules.makeFeatheredWispRadial(0xFF2B324A.toInt())
    private val duskCloudUndersideShader = TopLuminanceWeatherRules.makeFeatheredWispRadial(0xFFC29572.toInt())

    // Softened, wider directional warm sunrise & sunset shaders (blended smoothly across 0%..78% height).
    private val sunriseLinearShader = LinearGradient(
        0f, 0.72f, 1f, 0.06f,
        intArrayOf(0x64E8A96A, 0x44DC985E, 0x1EC48658, 0x04B07A56),
        floatArrayOf(0f, 0.36f, 0.70f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val sunriseRadialShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x7CF0BF7E, 0x46E09F60, 0x18C88454, 0x00B4764C),
        floatArrayOf(0f, 0.40f, 0.74f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val sunsetLinearShader = LinearGradient(
        1f, 0.72f, 0f, 0.06f,
        intArrayOf(0x66DF9358, 0x46CC8452, 0x1EB47654, 0x049E6A56),
        floatArrayOf(0f, 0.36f, 0.70f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val sunsetRadialShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x7CEBB070, 0x46D68B56, 0x18BC7650, 0x00A4664C),
        floatArrayOf(0f, 0.40f, 0.74f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val duskHorizonGlowShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x76EAB87A, 0x44D6945E, 0x18BC7E54, 0x00A46E4E),
        floatArrayOf(0f, 0.36f, 0.70f, 1f),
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

    private val organicCloudFormations: List<OrganicCloudSpec> =
        TopLuminanceWeatherRules.buildOrganicClouds(seed = 9103, isOvercastCanopy = false)

    private val overcastCanopyFormations: List<OrganicCloudSpec> =
        TopLuminanceWeatherRules.buildOrganicClouds(seed = 9507, isOvercastCanopy = true)

    private val duskWispFormations: List<OrganicCloudSpec> =
        TopLuminanceWeatherRules.buildOrganicDuskWisps(seed = 9829)

    private val nativeGlassPaneRainPass = NativeGlassPaneRainPass()
    private val glassPaneRainFallback = GlassPaneRainFallback()
    private var externalRainShaderActive = false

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
    private var cachedHazeFogScale = -1f
    private var cachedHazeTop = 0f
    private var cachedHazeShader: LinearGradient? = null

    companion object {
        private const val FOG_SPRITE_SIZE_PX = 256
        internal const val SKY_CLOUD_MAX_Y_NORM = 0.48f
        internal const val SKY_HORIZON_FADE_START = 0.34f
        internal const val SKY_HORIZON_FADE_END = 0.54f
        internal const val MAX_DUSK_DAWN_PROGRESSION_ALPHA = 0.48f
        internal const val LOCK_SCREEN_DUSK_DAWN_ALPHA_SCALE = 0.78f
        internal const val DAWN_BEFORE_SUNRISE_MINS = TwilightScheduleResolver.BASE_DAWN_BEFORE_SUNRISE_MINS
        internal const val DAWN_AFTER_SUNRISE_MINS = TwilightScheduleResolver.BASE_DAWN_AFTER_SUNRISE_MINS
        internal const val DUSK_BEFORE_SUNSET_MINS = TwilightScheduleResolver.BASE_DUSK_BEFORE_SUNSET_MINS
        internal const val DUSK_AFTER_SUNSET_MINS = TwilightScheduleResolver.BASE_DUSK_AFTER_SUNSET_MINS
        internal const val OVERCAST_TWILIGHT_AMBER_SCALE = 0.42f
        internal const val PRE_STORM_TWILIGHT_AMBER_SCALE = 0.34f

        internal data class DawnDuskWeights(
            val dawn: Float,
            val dusk: Float,
        ) {
            val total: Float get() = (dawn + dusk).coerceIn(0f, 1f)
        }

        internal fun computeDawnDuskWeights(
            currentMinutes: Float,
            sunriseMinutes: Int,
            sunsetMinutes: Int,
            offsetMinutes: Int = TwilightScheduleResolver.DEFAULT_OFFSET_MINUTES,
        ): DawnDuskWeights {
            val weights = TwilightScheduleResolver.computeWeights(
                currentMinutes = currentMinutes,
                sunriseMinutes = sunriseMinutes,
                sunsetMinutes = sunsetMinutes,
                offsetMinutes = offsetMinutes,
            )
            return DawnDuskWeights(dawn = weights.dawn, dusk = weights.dusk)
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
            topLuminanceScale: Float = 1f,
        ): IntArray {
            val duskScale = computeDuskDawnProgressionScale(
                rawProgression = duskDawnProgression,
                isLockScreen = isLockScreen,
            ) * topLuminanceScale.coerceIn(0.35f, 1f)
            fun scaledAlpha(baseAlpha: Int): Int =
                (baseAlpha * duskScale).roundToInt().coerceIn(0, 255)
            return intArrayOf(
                Color.argb(scaledAlpha(if (hasCustomPhoto) 54 else 46), 27, 36, 66),
                Color.argb(scaledAlpha(if (hasCustomPhoto) 48 else 40), 62, 55, 84),
                Color.argb(scaledAlpha(if (hasCustomPhoto) 56 else 48), 178, 124, 90),
                Color.argb(scaledAlpha(if (hasCustomPhoto) 44 else 38), 196, 144, 102),
                Color.argb(scaledAlpha(if (hasCustomPhoto) 22 else 18), 184, 136, 98),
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
        twilightOffsetMinutes: Int = TwilightScheduleResolver.DEFAULT_OFFSET_MINUTES,
    ) {
        val safeOffset = TwilightScheduleResolver.sanitizeOffsetMinutes(twilightOffsetMinutes)
        val timingChanged = solarSunriseMinutes != sunriseMinutes ||
            solarSunsetMinutes != sunsetMinutes ||
            this.twilightOffsetMinutes != safeOffset
        adaptiveNightDimmingEnabled = enabled
        activeMediaBrightnessScore = brightnessScore?.coerceIn(0f, 1f)
        solarSunriseMinutes = sunriseMinutes
        solarSunsetMinutes = sunsetMinutes
        this.twilightOffsetMinutes = safeOffset
        if (timingChanged) {
            cachedTwilightCheckMs = -1L
        }
    }

    /**
     * Supplies a pre-computed top-40% wallpaper luminance (`0.0f..1.0f`) whenever the active
     * wallpaper changes. Passing `null` falls back to automatic cached sampling in [renderFrame].
     */
    fun configureTopLuminance(topLuminance: Float?) {
        val sanitized = topLuminance?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
        configuredTopLuminance = sanitized
        if (sanitized != null) {
            cachedTopLuminance = sanitized
        } else {
            cachedTopLumaBitmapId = 0
            cachedTopLumaGenerationId = 0
            cachedTopLumaBitmapDims = 0L
            cachedTopLumaBackdropPreset = null
        }
    }

    /**
     * Signals that an outer Compose [Modifier.glassPaneRainEffect] layer is already driving the
     * AGSL glass-pane rain [android.graphics.RenderEffect], preventing duplicate passes.
     */
    fun configureExternalRainShaderActive(active: Boolean) {
        externalRainShaderActive = active
    }

    fun release() {
        fogSpriteCache.values.forEach { bmp ->
            if (!bmp.isRecycled) bmp.recycle()
        }
        fogSpriteCache.clear()
        cachedSkyShader = null
        cachedMoonShader = null
        cachedHazeShader = null
        cachedCloudShaders = null
        cachedOvercastShaders = null
        cachedCloudTintBucket = -1
        cachedOvercastTintBucket = -1
        adaptiveNightDimmingPass.release()
        nativeGlassPaneRainPass.release()
    }

    internal fun fogSpriteCacheSize(): Int = fogSpriteCache.size

    internal fun activeAtmospherePreset(): String = atmospherePreset

    internal fun activeTopLuminance(): Float = cachedTopLuminance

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
        val isStormPreset = atmospherePreset == SeasonalAtmospherePreset.THUNDERSTORM
        val isRainState = !isStormPreset && (hasRainSlot || atmospherePreset == SeasonalAtmospherePreset.RAIN)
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
        val effectiveTopLuminance = resolveEffectiveTopLuminance(
            backgroundBitmap = backgroundBitmap,
            adaptiveNightStrength = adaptiveNightStrength,
        )
        val effectiveOverallBrightness = TopLuminanceWeatherRules.applyAdaptiveNightDimming(
            rawTopLuminance = activeMediaBrightnessScore ?: effectiveTopLuminance,
            adaptiveNightStrength = adaptiveNightStrength,
        )
        val weatherProfile = TopLuminanceWeatherRules.evaluate(effectiveTopLuminance)

        val drawWallpaperScene: (Canvas) -> Unit = { target ->
            drawBackground(target, backgroundBitmap, w, h)
            if (adaptiveNightStrength > 0.002f) {
                adaptiveNightDimmingPass.draw(target, w, h, adaptiveNightStrength)
            }
            drawAtmosphereGradingOverlay(
                canvas = target,
                w = w,
                h = h,
                hasCustomPhoto = hasCustomPhoto,
                elapsedSec = elapsedSec,
                hasFogSlot = hasFogSlot,
                weatherProfile = weatherProfile,
                adaptiveNightManaged = adaptiveNightManaged,
                adaptiveNightStrength = adaptiveNightStrength,
            )
            updateAndDrawLayer(target, slots[0], w, h, clampedDt, elapsedSec, weatherProfile)
            updateAndDrawLayer(target, slots[1], w, h, clampedDt, elapsedSec, weatherProfile)
        }

        if (isRainState && !externalRainShaderActive) {
            val renderedWithAgsl = nativeGlassPaneRainPass.renderIfSupported(
                targetCanvas = canvas,
                widthPx = widthPx,
                heightPx = heightPx,
                elapsedSec = elapsedSec,
                intensity = 1f,
                topLuminance = effectiveTopLuminance,
                overallBrightness = effectiveOverallBrightness,
                drawBackdrop = drawWallpaperScene,
            )
            if (!renderedWithAgsl) {
                drawWallpaperScene(canvas)
                glassPaneRainFallback.drawOnNativeCanvas(
                    canvas = canvas,
                    width = w,
                    height = h,
                    elapsedSec = elapsedSec,
                    alpha = 1f,
                    topLuminance = effectiveTopLuminance,
                    overallBrightness = effectiveOverallBrightness,
                )
            }
        } else {
            drawWallpaperScene(canvas)
            // Storm retains its intense glass droplets; standard Rain is driven solely by the AGSL shader.
            if (isStormPreset) {
                val scaleFactor = max(0.85f, min(w, h) / 412f)
                drawStormGlassDroplets(
                    canvas = canvas,
                    w = w,
                    h = h,
                    elapsedSec = elapsedSec,
                    scaleFactor = scaleFactor,
                )
            }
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
        val backdropPreset = resolveEffectiveBackdropPreset(sampleLiveDawnDuskWeights())
        if (cachedSkyShader == null || cachedSkyWidth != w || cachedSkyHeight != h || cachedSkyPreset != backdropPreset) {
            cachedSkyWidth = w
            cachedSkyHeight = h
            cachedSkyPreset = backdropPreset
            val skyColors = skyPaletteForPreset(backdropPreset)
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
            val isDayScene = backdropPreset == SeasonalAtmospherePreset.CLEAR_DAY ||
                backdropPreset == SeasonalAtmospherePreset.CLOUDY_OVERCAST
            val moonX = if (isDayScene) w * 0.80f else w * 0.74f
            val moonY = if (isDayScene) h * 0.16f else h * 0.22f
            val glowRadius = (min(w, h) * if (isDayScene) 0.36f else 0.22f).coerceAtLeast(16f)
            val orbColors = if (backdropPreset == SeasonalAtmospherePreset.CLEAR_DAY) {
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

        val showNightElements = backdropPreset == SeasonalAtmospherePreset.NONE ||
            backdropPreset == SeasonalAtmospherePreset.CLEAR_NIGHT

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
        } else if (backdropPreset == SeasonalAtmospherePreset.CLEAR_DAY) {
            fillPaint.shader = cachedMoonShader
            canvas.drawRect(0f, 0f, w, h, fillPaint)
            fillPaint.shader = null
        }

        // Distant mountain ridge
        fillPaint.color = when (backdropPreset) {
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
        fillPaint.color = when (backdropPreset) {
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
        weatherProfile: TopLuminanceWeatherProfile,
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
                        duskScale = twilightScale * weatherProfile.duskOpacityScale,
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
                // Top-luminance adaptive upper-sky veil + organic varied-scale drifting cloud wisps/puffs.
                val fadeBottom = h * TopLuminanceWeatherRules.CLOUD_FEATHER_FADE_END
                val washRgbTop = TopLuminanceWeatherRules.lerpRgb(0xFF1D2736.toInt(), 0xFF8CA0B8.toInt(), weatherProfile.cloudTintBrightness)
                val washRgbMid = TopLuminanceWeatherRules.lerpRgb(0xFF1A2331.toInt(), 0xFF8296AE.toInt(), weatherProfile.cloudTintBrightness)
                val washRgbLow = TopLuminanceWeatherRules.lerpRgb(0xFF161F2B.toInt(), 0xFF768AA2.toInt(), weatherProfile.cloudTintBrightness)
                val washScale = weatherProfile.cloudWashOpacityScale
                fillPaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    fadeBottom,
                    intArrayOf(
                        Color.argb(((if (hasCustomPhoto) 46 else 30) * washScale).roundToInt().coerceIn(0, 255), Color.red(washRgbTop), Color.green(washRgbTop), Color.blue(washRgbTop)),
                        Color.argb(((if (hasCustomPhoto) 24 else 16) * washScale).roundToInt().coerceIn(0, 255), Color.red(washRgbMid), Color.green(washRgbMid), Color.blue(washRgbMid)),
                        Color.argb(((if (hasCustomPhoto) 8 else 5) * washScale).roundToInt().coerceIn(0, 255), Color.red(washRgbLow), Color.green(washRgbLow), Color.blue(washRgbLow)),
                        Color.argb(0, Color.red(washRgbLow), Color.green(washRgbLow), Color.blue(washRgbLow)),
                    ),
                    floatArrayOf(0f, 0.44f, 0.76f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, fadeBottom, fillPaint)
                fillPaint.shader = null

                // Soft warm dawn/dusk amber glow blended gently behind upper-sky clouds.
                val overcastTwilightScale = if (liveTwilight.total > 0.001f) {
                    computeDuskDawnProgressionScale(
                        rawProgression = liveTwilight.total * MAX_DUSK_DAWN_PROGRESSION_ALPHA,
                        isLockScreen = isLockScreenLayer,
                    ) * weatherProfile.duskOpacityScale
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
                        skyStrengthScale = OVERCAST_TWILIGHT_AMBER_SCALE * 0.60f,
                        hasCustomPhoto = hasCustomPhoto,
                    )
                }

                drawOrganicCloudDeck(
                    canvas = canvas,
                    w = w,
                    h = h,
                    elapsedSec = elapsedSec,
                    formations = organicCloudFormations,
                    shaders = getOrBuildCloudShaders(weatherProfile.cloudTintBrightness),
                    densityScale = weatherProfile.cloudDensityScale,
                    alphaScale = (if (hasCustomPhoto) 0.90f else 0.82f) * weatherProfile.cloudOpacityScale,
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
                        skyStrengthScale = OVERCAST_TWILIGHT_AMBER_SCALE * 0.38f,
                        hasCustomPhoto = hasCustomPhoto,
                    )
                }
            }

            SeasonalAtmospherePreset.OVERCAST_PRE_STORM -> {
                // Top-luminance adaptive overcast canopy with softer, deeper bottom gradient feather
                // so dark wallpapers are never smothered by a solid top-half blanket.
                val fadeBottom = h * TopLuminanceWeatherRules.OVERCAST_CANOPY_FADE_END
                val oScale = weatherProfile.overcastOpacityScale
                val oTint = weatherProfile.overcastTintBrightness
                val topRgb = TopLuminanceWeatherRules.lerpRgb(0xFF0E131B.toInt(), 0xFF1C2430.toInt(), oTint)
                val upperRgb = TopLuminanceWeatherRules.lerpRgb(0xFF141B25.toInt(), 0xFF283342.toInt(), oTint)
                val midRgb = TopLuminanceWeatherRules.lerpRgb(0xFF1B2330.toInt(), 0xFF394657.toInt(), oTint)
                val lowRgb = TopLuminanceWeatherRules.lerpRgb(0xFF222C3A.toInt(), 0xFF536375.toInt(), oTint)
                val basePeak = if (hasCustomPhoto) 136f else 112f
                fillPaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    fadeBottom,
                    intArrayOf(
                        Color.argb((basePeak * oScale).roundToInt().coerceIn(0, 255), Color.red(topRgb), Color.green(topRgb), Color.blue(topRgb)),
                        Color.argb((basePeak * 0.70f * oScale).roundToInt().coerceIn(0, 255), Color.red(upperRgb), Color.green(upperRgb), Color.blue(upperRgb)),
                        Color.argb((basePeak * 0.38f * oScale).roundToInt().coerceIn(0, 255), Color.red(midRgb), Color.green(midRgb), Color.blue(midRgb)),
                        Color.argb((basePeak * 0.15f * oScale).roundToInt().coerceIn(0, 255), Color.red(lowRgb), Color.green(lowRgb), Color.blue(lowRgb)),
                        Color.argb((basePeak * 0.04f * oScale).roundToInt().coerceIn(0, 255), Color.red(lowRgb), Color.green(lowRgb), Color.blue(lowRgb)),
                        Color.argb(0, Color.red(lowRgb), Color.green(lowRgb), Color.blue(lowRgb)),
                    ),
                    floatArrayOf(0f, 0.22f, 0.44f, 0.66f, 0.85f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, fadeBottom, fillPaint)
                fillPaint.shader = null

                drawOrganicCloudDeck(
                    canvas = canvas,
                    w = w,
                    h = h,
                    elapsedSec = elapsedSec,
                    formations = overcastCanopyFormations,
                    shaders = getOrBuildOvercastShaders(oTint),
                    densityScale = weatherProfile.overcastDensityScale,
                    alphaScale = (if (hasCustomPhoto) 0.78f else 0.70f) * oScale,
                )

                if (liveTwilight.total > 0.001f) {
                    val preStormTwilightScale = computeDuskDawnProgressionScale(
                        rawProgression = liveTwilight.total * MAX_DUSK_DAWN_PROGRESSION_ALPHA,
                        isLockScreen = isLockScreenLayer,
                    ) * weatherProfile.duskOpacityScale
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
                // Keep existing misty look with only a very slight topLuminance opacity reduction on dark wallpapers.
                val fadeBottom = h * SKY_HORIZON_FADE_END
                val fogAlphaScale = weatherProfile.fogOpacityScale
                val fogRgbTop = TopLuminanceWeatherRules.scaleRgb(Color.rgb(205, 214, 224), weatherProfile.fogTintBrightness)
                val fogRgbMid = TopLuminanceWeatherRules.scaleRgb(Color.rgb(210, 218, 228), weatherProfile.fogTintBrightness)
                val fogRgbLow = TopLuminanceWeatherRules.scaleRgb(Color.rgb(206, 215, 224), weatherProfile.fogTintBrightness)
                fillPaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    fadeBottom,
                    intArrayOf(
                        Color.argb(((if (hasCustomPhoto) 96 else 72) * fogAlphaScale).roundToInt().coerceIn(0, 255), Color.red(fogRgbTop), Color.green(fogRgbTop), Color.blue(fogRgbTop)),
                        Color.argb(((if (hasCustomPhoto) 68 else 50) * fogAlphaScale).roundToInt().coerceIn(0, 255), Color.red(fogRgbMid), Color.green(fogRgbMid), Color.blue(fogRgbMid)),
                        Color.argb(((if (hasCustomPhoto) 28 else 20) * fogAlphaScale).roundToInt().coerceIn(0, 255), Color.red(fogRgbLow), Color.green(fogRgbLow), Color.blue(fogRgbLow)),
                        Color.argb(0, Color.red(fogRgbLow), Color.green(fogRgbLow), Color.blue(fogRgbLow)),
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
                            val bankAlpha = (0.20f + depthFrac * 0.12f + wave * 0.14f) *
                                (if (hasCustomPhoto) 1f else 0.85f) *
                                fogAlphaScale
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
                // Single clock-driven twilight authority: never snap to dusk outside the live window.
                if (liveTwilight.total <= 0.001f) return
                val effectiveProgress = (liveTwilight.total * MAX_DUSK_DAWN_PROGRESSION_ALPHA) *
                    duskDawnProgression.coerceIn(0f, 1f)
                val duskScale = computeDuskDawnProgressionScale(
                    rawProgression = effectiveProgress,
                    isLockScreen = isLockScreenLayer,
                ) * weatherProfile.duskOpacityScale
                if (duskScale <= 0.001f) return

                // Reduced peak amber intensity + wide vertical gradient blend (0%..78% height) with zero mid-screen band.
                val fadeBottom = h * TopLuminanceWeatherRules.DUSK_VERTICAL_BLEND_END
                val baseStops = duskDawnOverlayStops(
                    hasCustomPhoto = hasCustomPhoto,
                    duskDawnProgression = effectiveProgress,
                    isLockScreen = isLockScreenLayer,
                    topLuminanceScale = weatherProfile.duskOpacityScale,
                )
                val fullStops = intArrayOf(
                    baseStops[0],
                    baseStops[1],
                    baseStops[2],
                    baseStops[3],
                    baseStops[4],
                    Color.argb(0, 170, 126, 92),
                )
                fillPaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    fadeBottom,
                    fullStops,
                    floatArrayOf(0f, 0.22f, 0.44f, 0.64f, 0.84f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, fadeBottom, fillPaint)
                fillPaint.shader = null

                // Widened directional warm sunrise/sunset gradient blended smoothly across the upper-to-mid sky.
                drawDirectionalDawnDuskAmber(
                    canvas = canvas,
                    w = w,
                    h = h,
                    elapsedSec = elapsedSec,
                    dawnWeight = liveTwilight.dawn,
                    duskWeight = liveTwilight.dusk,
                    duskScale = duskScale,
                    skyStrengthScale = 0.86f,
                    hasCustomPhoto = hasCustomPhoto,
                )

                // Soft, wide-feathered horizon warmth + delicate organic twilight wisps (no harsh mid-screen band).
                val drift = sin(elapsedSec * 0.16f) * w * 0.04f
                val glowBreath = 0.92f + 0.08f * sin(elapsedSec * 0.46f)
                drawWithDuskBlendMask(canvas, w, h) {
                    drawUnitShaderEllipse(
                        canvas = canvas,
                        cx = w * 0.50f + drift * 0.5f,
                        cy = h * 0.34f,
                        rx = w * 1.04f,
                        ry = h * 0.28f,
                        angleDeg = 0f,
                        shader = duskHorizonGlowShader,
                        alpha = 0.16f * glowBreath * duskScale,
                    )
                    val wispAlphaScale = (if (hasCustomPhoto) 0.32f else 0.28f) * duskScale * weatherProfile.cloudOpacityScale
                    for (i in duskWispFormations.indices) {
                        val wisp = duskWispFormations[i]
                        val densityWeight = TopLuminanceWeatherRules.computeDensityWeight(
                            densityRank = wisp.densityRank,
                            densityScale = weatherProfile.cloudDensityScale,
                        )
                        if (densityWeight <= 0.01f) continue
                        val baseRx = w * wisp.widthNorm
                        val baseRy = h * wisp.heightNorm
                        val spanX = w + baseRx * 2.4f
                        val uX = wrapUnit((wisp.phaseX + wisp.speedX * elapsedSec).toFloat())
                        val cx = -baseRx * 1.2f + uX * spanX
                        val bobY = sin((2f * PI.toFloat() * elapsedSec / wisp.bobPeriodSec.toFloat()) + wisp.bobPhase.toFloat()) * h * 0.005f
                        val cy = h * wisp.yNorm + bobY
                        val alpha = wisp.alpha * wispAlphaScale * densityWeight
                        for (j in wisp.lobes.indices) {
                            val lobe = wisp.lobes[j]
                            val lx = cx + baseRx * lobe.dxNorm
                            val ly = cy + baseRy * lobe.dyNorm
                            val lrx = baseRx * lobe.rxScale
                            val lry = baseRy * lobe.ryScale
                            drawUnitShaderEllipse(
                                canvas = canvas,
                                cx = lx,
                                cy = ly + lry * 0.26f,
                                rx = lrx,
                                ry = lry * 0.78f,
                                angleDeg = wisp.angleDeg,
                                shader = duskCloudUndersideShader,
                                alpha = alpha * lobe.alphaScale * 0.72f,
                            )
                            drawUnitShaderEllipse(
                                canvas = canvas,
                                cx = lx,
                                cy = ly - lry * 0.14f,
                                rx = lrx,
                                ry = lry * 0.80f,
                                angleDeg = wisp.angleDeg,
                                shader = duskCloudTopShader,
                                alpha = alpha * lobe.alphaScale * 0.85f,
                            )
                        }
                    }
                }
            }

            SeasonalAtmospherePreset.RAIN -> {
                // Cool darkened rain-slate upper-sky tint scaled subtly by topLuminance.
                val fadeBottom = h * SKY_HORIZON_FADE_END
                val s = weatherProfile.generalSkyTintScale
                fillPaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    fadeBottom,
                    intArrayOf(
                        Color.argb(((if (hasCustomPhoto) 104 else 54) * s).roundToInt().coerceIn(0, 255), 18, 28, 46),
                        Color.argb(((if (hasCustomPhoto) 54 else 28) * s).roundToInt().coerceIn(0, 255), 28, 42, 64),
                        Color.argb(((if (hasCustomPhoto) 16 else 8) * s).roundToInt().coerceIn(0, 255), 22, 34, 52),
                        Color.argb(0, 14, 24, 40),
                    ),
                    floatArrayOf(0f, 0.48f, 0.82f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, fadeBottom, fillPaint)
                fillPaint.shader = null
            }

            SeasonalAtmospherePreset.THUNDERSTORM -> {
                // Deep dark storm mood confined to upper sky, scaled gently by topLuminance with soft feather.
                val fadeBottom = h * TopLuminanceWeatherRules.OVERCAST_CANOPY_FADE_END
                val s = weatherProfile.generalSkyTintScale
                fillPaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    fadeBottom,
                    intArrayOf(
                        Color.argb(((if (hasCustomPhoto) 162 else 118) * s).roundToInt().coerceIn(0, 255), 8, 12, 22),
                        Color.argb(((if (hasCustomPhoto) 94 else 58) * s).roundToInt().coerceIn(0, 255), 14, 22, 36),
                        Color.argb(((if (hasCustomPhoto) 28 else 16) * s).roundToInt().coerceIn(0, 255), 12, 18, 30),
                        Color.argb(0, 7, 12, 22),
                    ),
                    floatArrayOf(0f, 0.42f, 0.76f, 1f),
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

                // Organic brooding storm cloud canopy across the upper sky with soft feather.
                drawOrganicCloudDeck(
                    canvas = canvas,
                    w = w,
                    h = h,
                    elapsedSec = elapsedSec,
                    formations = overcastCanopyFormations,
                    shaders = getOrBuildOvercastShaders(weatherProfile.overcastTintBrightness * 0.65f),
                    densityScale = max(0.65f, weatherProfile.overcastDensityScale),
                    alphaScale = (if (hasCustomPhoto) 0.92f else 0.86f) * max(0.52f, weatherProfile.overcastOpacityScale),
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
                        duskScale = twilightScale * weatherProfile.duskOpacityScale,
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
        weatherProfile: TopLuminanceWeatherProfile,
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
                // Standard Rain is driven exclusively by the AGSL glass-pane rain shader (no legacy flat streaks).
                if (!isStorm) return
                val baseSpeed = slot.params["speed"] ?: 1.3f
                val speedMult = baseSpeed * 1.18f
                val rawLen = slot.params["length"] ?: 26f
                // Dense wind-angled short streaks for storm.
                val streakLen = rawLen * 0.50f * scaleFactor
                val baseWindDeg = slot.params["windAngle"] ?: -22f
                val gustDeg = sin(elapsedSec * 0.78f) * 3.8f + cos(elapsedSec * 1.4f) * 1.6f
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

                // Restrict ambient sky-haze wash to the upper sky with a smooth fade to 0% by the horizon,
                // keeping Fog's misty look with only a very slight topLuminance reduction on dark wallpapers.
                val fogAlphaScale = weatherProfile.fogOpacityScale
                val effectiveSkyCoverage = (coverage * 0.72f).coerceIn(0.28f, SKY_HORIZON_FADE_END)
                val hazeBottom = h * effectiveSkyCoverage
                if (cachedHazeShader == null ||
                    cachedHazeWidth != w ||
                    cachedHazeHeight != h ||
                    cachedHazeDensity != density ||
                    cachedHazeCoverage != coverage ||
                    abs(cachedHazeFogScale - fogAlphaScale) > 0.01f
                ) {
                    cachedHazeWidth = w
                    cachedHazeHeight = h
                    cachedHazeDensity = density
                    cachedHazeCoverage = coverage
                    cachedHazeFogScale = fogAlphaScale
                    cachedHazeTop = hazeBottom
                    val topTint = TopLuminanceWeatherRules.scaleRgb(Color.rgb(208, 220, 236), weatherProfile.fogTintBrightness)
                    val midTint = TopLuminanceWeatherRules.scaleRgb(Color.rgb(202, 216, 234), weatherProfile.fogTintBrightness)
                    hazeGradientColors[0] = Color.argb(
                        (density * 0.36f * fogAlphaScale * 255f).roundToInt().coerceIn(0, 112),
                        Color.red(topTint),
                        Color.green(topTint),
                        Color.blue(topTint),
                    )
                    hazeGradientColors[1] = Color.argb(
                        (density * 0.18f * fogAlphaScale * 255f).roundToInt().coerceIn(0, 64),
                        Color.red(midTint),
                        Color.green(midTint),
                        Color.blue(midTint),
                    )
                    hazeGradientColors[2] = Color.argb(0, Color.red(midTint), Color.green(midTint), Color.blue(midTint))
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
                        val alphaCenter = min(0.56f, density * bank.alphaWeight * opacityMod) * fogAlphaScale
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

    private fun resolveEffectiveTopLuminance(
        backgroundBitmap: Bitmap?,
        adaptiveNightStrength: Float,
    ): Float {
        val hasCustomPhoto = backgroundBitmap != null &&
            !backgroundBitmap.isRecycled &&
            backgroundBitmap.width > 0 &&
            backgroundBitmap.height > 0

        if (hasCustomPhoto) {
            val bmp = backgroundBitmap!!
            val bmpId = System.identityHashCode(bmp)
            val genId = bmp.generationId
            val dims = (bmp.width.toLong() shl 32) or (bmp.height.toLong() and 0xFFFFFFFFL)
            val configured = configuredTopLuminance
            if (configured != null) {
                cachedTopLuminance = configured
                cachedTopLumaBitmapId = bmpId
                cachedTopLumaGenerationId = genId
                cachedTopLumaBitmapDims = dims
                cachedTopLumaBackdropPreset = null
            } else if (bmpId != cachedTopLumaBitmapId ||
                genId != cachedTopLumaGenerationId ||
                dims != cachedTopLumaBitmapDims ||
                cachedTopLumaBackdropPreset != null
            ) {
                cachedTopLuminance = WallpaperBrightnessScorer.computeTopRegionLuminance(bmp)
                cachedTopLumaBitmapId = bmpId
                cachedTopLumaGenerationId = genId
                cachedTopLumaBitmapDims = dims
                cachedTopLumaBackdropPreset = null
            }
        } else {
            val backdropPreset = resolveEffectiveBackdropPreset(sampleLiveDawnDuskWeights())
            if (cachedTopLumaBackdropPreset != backdropPreset || cachedTopLumaBitmapId != 0) {
                cachedTopLuminance = WallpaperBrightnessScorer.computePaletteTopLuminance(
                    skyPaletteForPreset(backdropPreset),
                )
                cachedTopLumaBackdropPreset = backdropPreset
                cachedTopLumaBitmapId = 0
                cachedTopLumaGenerationId = 0
                cachedTopLumaBitmapDims = 0L
            }
        }

        return TopLuminanceWeatherRules.applyAdaptiveNightDimming(
            rawTopLuminance = cachedTopLuminance,
            adaptiveNightStrength = adaptiveNightStrength,
        )
    }

    private fun getOrBuildCloudShaders(tintBrightness: Float): AdaptiveCloudShaderSet {
        val bucket = TopLuminanceWeatherRules.quantizeTintBucket(tintBrightness)
        val existing = cachedCloudShaders
        if (existing != null && cachedCloudTintBucket == bucket) return existing
        val built = TopLuminanceWeatherRules.buildAdaptiveCloudShaders(
            TopLuminanceWeatherRules.bucketToTintFraction(bucket),
        )
        cachedCloudTintBucket = bucket
        cachedCloudShaders = built
        return built
    }

    private fun getOrBuildOvercastShaders(tintBrightness: Float): AdaptiveCloudShaderSet {
        val bucket = TopLuminanceWeatherRules.quantizeTintBucket(tintBrightness)
        val existing = cachedOvercastShaders
        if (existing != null && cachedOvercastTintBucket == bucket) return existing
        val built = TopLuminanceWeatherRules.buildAdaptiveOvercastShaders(
            TopLuminanceWeatherRules.bucketToTintFraction(bucket),
        )
        cachedOvercastTintBucket = bucket
        cachedOvercastShaders = built
        return built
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

    private inline fun drawWithCloudFeatherMask(
        canvas: Canvas,
        w: Float,
        h: Float,
        drawContent: () -> Unit,
    ) {
        val maskBottom = (h * TopLuminanceWeatherRules.CLOUD_FEATHER_FADE_END).coerceAtLeast(1f)
        val saveCount = canvas.saveLayer(0f, 0f, w, maskBottom, null)
        try {
            drawContent()
            shaderMatrix.reset()
            shaderMatrix.setScale(1f, h)
            cloudFeatherMaskShader.setLocalMatrix(shaderMatrix)
            horizonMaskPaint.shader = cloudFeatherMaskShader
            canvas.drawRect(0f, 0f, w, maskBottom, horizonMaskPaint)
        } finally {
            canvas.restoreToCount(saveCount)
        }
    }

    private inline fun drawWithDuskBlendMask(
        canvas: Canvas,
        w: Float,
        h: Float,
        drawContent: () -> Unit,
    ) {
        val maskBottom = (h * TopLuminanceWeatherRules.DUSK_VERTICAL_BLEND_END).coerceAtLeast(1f)
        val saveCount = canvas.saveLayer(0f, 0f, w, maskBottom, null)
        try {
            drawContent()
            shaderMatrix.reset()
            shaderMatrix.setScale(1f, h)
            duskBlendMaskShader.setLocalMatrix(shaderMatrix)
            horizonMaskPaint.shader = duskBlendMaskShader
            canvas.drawRect(0f, 0f, w, maskBottom, horizonMaskPaint)
        } finally {
            canvas.restoreToCount(saveCount)
        }
    }

    private fun resolveEffectiveBackdropPreset(liveTwilight: DawnDuskWeights): String {
        if (atmospherePreset == SeasonalAtmospherePreset.DUSK_DAWN && liveTwilight.total <= 0.001f) {
            val currentMinutes = TwilightScheduleResolver.currentClockMinutes()
            return if (currentMinutes >= solarSunriseMinutes && currentMinutes < solarSunsetMinutes) {
                SeasonalAtmospherePreset.CLEAR_DAY
            } else {
                SeasonalAtmospherePreset.CLEAR_NIGHT
            }
        }
        return atmospherePreset
    }

    private fun sampleLiveDawnDuskWeights(): DawnDuskWeights {
        val nowMs = System.currentTimeMillis()
        if (cachedTwilightCheckMs < 0L || abs(nowMs - cachedTwilightCheckMs) >= 1000L) {
            cachedTwilightCheckMs = nowMs
            val currentMinutes = TwilightScheduleResolver.currentClockMinutes(nowMs)
            cachedLiveTwilight = computeDawnDuskWeights(
                currentMinutes = currentMinutes,
                sunriseMinutes = solarSunriseMinutes,
                sunsetMinutes = solarSunsetMinutes,
                offsetMinutes = twilightOffsetMinutes,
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
        val skyHeight = (h * TopLuminanceWeatherRules.DUSK_VERTICAL_BLEND_END).coerceAtLeast(1f)

        drawWithDuskBlendMask(canvas, w, h) {
            if (dawnShare > 0.001f) {
                val dawnAlpha = baseAlpha * dawnShare
                val breath = 0.93f + 0.07f * sin((2f * PI.toFloat() * elapsedSec / 13.5f))
                drawSkyConstrainedShader(
                    canvas = canvas,
                    w = w,
                    skyHeight = skyHeight,
                    shader = sunriseLinearShader,
                    alpha = dawnAlpha * breath,
                )
                drawUnitShaderEllipse(
                    canvas = canvas,
                    cx = w * 0.16f,
                    cy = h * 0.34f,
                    rx = w * 0.86f,
                    ry = h * 0.30f,
                    angleDeg = -6f,
                    shader = sunriseRadialShader,
                    alpha = (0.26f + 0.06f * breath) * dawnAlpha,
                )
            }

            if (duskShare > 0.001f) {
                val duskAlpha = baseAlpha * duskShare
                val breath = 0.93f + 0.07f * sin((2f * PI.toFloat() * elapsedSec / 14.2f) + 1.1f)
                drawSkyConstrainedShader(
                    canvas = canvas,
                    w = w,
                    skyHeight = skyHeight,
                    shader = sunsetLinearShader,
                    alpha = duskAlpha * breath,
                )
                drawUnitShaderEllipse(
                    canvas = canvas,
                    cx = w * 0.84f,
                    cy = h * 0.34f,
                    rx = w * 0.86f,
                    ry = h * 0.30f,
                    angleDeg = 6f,
                    shader = sunsetRadialShader,
                    alpha = (0.26f + 0.06f * breath) * duskAlpha,
                )
            }
        }
    }

    private fun drawOrganicCloudDeck(
        canvas: Canvas,
        w: Float,
        h: Float,
        elapsedSec: Float,
        formations: List<OrganicCloudSpec>,
        shaders: AdaptiveCloudShaderSet,
        densityScale: Float,
        alphaScale: Float,
        lightningBoost: Float = 0f,
    ) {
        if (alphaScale <= 0.005f || densityScale <= 0.01f) return
        drawWithCloudFeatherMask(canvas, w, h) {
            for (i in formations.indices) {
                val cloud = formations[i]
                val densityWeight = TopLuminanceWeatherRules.computeDensityWeight(
                    densityRank = cloud.densityRank,
                    densityScale = densityScale,
                )
                if (densityWeight <= 0.01f) continue

                val baseRx = w * cloud.widthNorm
                val baseRy = h * cloud.heightNorm
                val spanX = w + baseRx * 2.6f
                val uX = wrapUnit((cloud.phaseX + cloud.speedX * elapsedSec).toFloat())
                val cx = -baseRx * 1.3f + uX * spanX
                val bobY = sin((2f * PI.toFloat() * elapsedSec / cloud.bobPeriodSec.toFloat()) + cloud.bobPhase.toFloat()) * h * 0.006f
                val maxCenterY = (h * SKY_CLOUD_MAX_Y_NORM - baseRy * 0.72f).coerceAtLeast(0f)
                val cy = (h * cloud.yNorm + bobY).coerceAtMost(maxCenterY)
                val cloudAlpha = (cloud.alpha * alphaScale * densityWeight).coerceIn(0f, 0.92f)
                if (cloudAlpha <= 0.004f) continue

                val idx = cloud.layerIndex.coerceIn(0, shaders.bodyShaders.lastIndex)
                val bodyShader = if (cloud.isWisp) shaders.wispShaders[idx] else shaders.bodyShaders[idx]
                val highlightShader = if (cloud.isWisp) shaders.wispShaders[idx] else shaders.highlightShaders[idx]
                val shadowShader = shaders.shadowShaders[idx]

                // Gentle feathered underside shadow for puffs only (wisps stay airy and translucent).
                if (!cloud.isWisp) {
                    drawUnitShaderEllipse(
                        canvas = canvas,
                        cx = cx,
                        cy = cy + baseRy * 0.24f,
                        rx = baseRx * 0.86f,
                        ry = baseRy * 0.50f,
                        angleDeg = cloud.angleDeg,
                        shader = shadowShader,
                        alpha = cloudAlpha * 0.42f,
                    )
                }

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
                        angleDeg = cloud.angleDeg + lobe.angleOffsetDeg,
                        shader = if (lobe.isHighlight) highlightShader else bodyShader,
                        alpha = (cloudAlpha * lobe.alphaScale).coerceAtMost(0.88f),
                    )
                    if (lightningBoost > 0.01f && lobe.isHighlight) {
                        drawUnitShaderEllipse(
                            canvas = canvas,
                            cx = lx,
                            cy = ly - lry * 0.12f,
                            rx = lrx * 0.95f,
                            ry = lry * 0.85f,
                            angleDeg = cloud.angleDeg + lobe.angleOffsetDeg,
                            shader = highlightShader,
                            alpha = (lightningBoost * 0.52f).coerceAtMost(0.42f),
                        )
                    }
                }
            }
        }
    }

    private fun drawStormGlassDroplets(
        canvas: Canvas,
        w: Float,
        h: Float,
        elapsedSec: Float,
        scaleFactor: Float,
    ) {
        val droplets = stormGlassDroplets
        val windSlant = 0.13f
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
