package com.example.wallpaper

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Shared volumetric upper-sky cloud renderer driving both **Cloudy** (`overcastMix = 0f`) and
 * **Overcast** (`overcastMix = 1f`) across [SeasonalWallpaperEngine] and
 * [com.example.ui.components.DynamicWeatherOverlay].
 *
 * - On Android 13+ (API 33+) with a hardware-accelerated canvas, evaluates a single parameterized
 *   AGSL [RuntimeShader] featuring domain-warped multi-octave billow FBM, directional
 *   self-shadowing, subtle silver-gray highlight edges, organic undulating lower-edge erosion,
 *   and `topLuminance`-adaptive tint & opacity.
 * - On API < 33 or software canvases, falls back cleanly to a sculpted multi-lobe Canvas renderer
 *   calibrated to the same coverage, contrast, and feathering targets without flat washes or
 *   horizontal stripe bands.
 */
object VolumetricCloudShader {

    /** Returns true when Android 13+ AGSL [RuntimeShader] is available on this device. */
    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    /**
     * Single parameterized AGSL program for Cloudy (`overcastMix = 0.0`) and Overcast
     * (`overcastMix = 1.0`). Outputs premultiplied RGBA (`half4(rgb * alpha, alpha)`) directly
     * over the upper wallpaper beneath the top scrim and widgets.
     */
    const val AGSL_SOURCE: String = """
        uniform float2 resolution;
        uniform float time;
        uniform float topLuminance;
        uniform float overcastMix;
        uniform float stormMix;
        uniform float masterAlpha;
        uniform float seedOffset;
        uniform float lightningFlash;
        uniform float2 lightningOrigin;
        uniform float2 secondaryLightningOrigin;
        uniform float twilightIntensity;
        uniform float twilightDuskBias;

        // Trigonometric-free polynomial hash prevents half-precision banding on mobile GPUs.
        float hash12(float2 p) {
            float3 p3 = fract(float3(p.xyx) * 0.1031);
            p3 += dot(p3, p3.yzx + 33.33);
            return fract((p3.x + p3.y) * p3.z);
        }

        // Smooth C2 quintic value noise.
        float vnoise(float2 x) {
            float2 i = floor(x);
            float2 f = fract(x);
            float2 u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
            float a = hash12(i);
            float b = hash12(i + float2(1.0, 0.0));
            float c = hash12(i + float2(0.0, 1.0));
            float d = hash12(i + float2(1.0, 1.0));
            return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
        }

        // Exact 3-4-5 rotation breaks up horizontal/vertical lattice alignment.
        float2 rotOctave(float2 v) {
            return float2(v.x * 0.80 - v.y * 0.60, v.x * 0.60 + v.y * 0.80);
        }

        // 3-octave smooth FBM for macro sky pockets, domain warping, and organic edge undulation.
        float smoothFbm3(float2 p) {
            float sum = 0.0;
            float amp = 0.54;
            for (int i = 0; i < 3; i++) {
                sum += amp * vnoise(p);
                p = rotOctave(p) * 2.04 + float2(17.3, 9.7);
                amp *= 0.50;
            }
            return sum / 0.945;
        }

        // 3-octave billow FBM used for fast directional self-shadowing offset samples.
        float billowFbm3(float2 p) {
            float sum = 0.0;
            float amp = 0.54;
            for (int i = 0; i < 3; i++) {
                float n = vnoise(p);
                float billow = 1.0 - abs(2.0 * n - 1.0);
                float shape = (i == 0) ? mix(n, billow, 0.28) : mix(n, billow, 0.58);
                sum += amp * shape;
                p = rotOctave(p) * 2.05 + float2(13.1, 7.4);
                amp *= 0.50;
            }
            return sum / 0.945;
        }

        // 5-octave multi-scale cumulus/stratocumulus billow FBM with fine wispy detail.
        float billowFbm5(float2 p) {
            float sum = 0.0;
            float amp = 0.48;
            for (int i = 0; i < 5; i++) {
                float n = vnoise(p);
                float billow = 1.0 - abs(2.0 * n - 1.0);
                // Octave 0 preserves broad organic silhouettes; finer octaves sculpt puffy contours.
                float shape = (i == 0) ? mix(n, billow, 0.25) : mix(n, billow * billow * 0.35 + billow * 0.65, 0.60);
                sum += amp * shape;
                p = rotOctave(p) * 2.05 + float2(13.1, 7.4);
                amp *= 0.50;
            }
            return sum / 0.93;
        }

        // W3C SoftLight blend preserves dense cloud contrast while harmonizing warm twilight edge light.
        float3 blendSoftLight(float3 base, float3 blend) {
            float3 low = 2.0 * base * blend + base * base * (1.0 - 2.0 * blend);
            float3 high = 2.0 * base * (1.0 - blend) + sqrt(max(base, float3(0.0001))) * (2.0 * blend - 1.0);
            return mix(low, high, step(0.5, blend));
        }

        // Low-alpha Screen blend adds subtle backlit silver-lining warmth strictly on cloud rims.
        float3 blendScreen(float3 base, float3 blend) {
            return 1.0 - (1.0 - base) * (1.0 - blend);
        }

        half4 main(float2 fragCoord) {
            float2 res = max(resolution, float2(1.0));
            float2 uv = fragCoord / res;
            float y = uv.y;

            float ov = clamp(overcastMix, 0.0, 1.0);
            float alphaMaster = clamp(masterAlpha, 0.0, 1.0);

            // Hard zero-cost early exit well before mid-screen.
            float outerEnd = mix(0.41, 0.485, ov);
            if (y >= outerEnd || alphaMaster <= 0.002) {
                return half4(0.0);
            }

            float aspect = res.x / res.y;
            float2 p = float2((uv.x - 0.5) * aspect, y);

            // Aspect-independent multi-scale cloud space (slightly wider than tall like real clouds).
            float2 baseP = p * float2(4.1, 5.2) + float2(seedOffset * 3.7, seedOffset * 1.9);

            // Gentle, continuous parallax drift + subtle internal billowing evolution.
            // Storm clouds drift +50% faster than standard Overcast without altering Cloudy/Overcast.
            float storm = clamp(stormMix, 0.0, 1.0) * ov;
            float driftFar = time * mix(mix(0.021, 0.030, ov), 0.045, storm);
            float driftMain = time * mix(mix(0.036, 0.051, ov), 0.0765, storm);
            float morph = time * mix(0.00975, 0.014625, storm);

            // Organic domain warp curls straight noise into windswept wisps and rolling storm folds.
            float2 warp = float2(
                smoothFbm3(baseP * 0.82 + float2(-driftFar, 1.4 + morph)),
                smoothFbm3(baseP * 0.82 + float2(-driftFar * 0.74 + 5.3, 3.8 - morph))
            );
            float2 warpedP = baseP + (warp - 0.5) * mix(0.72, 0.90, ov);
            float2 driftingP = warpedP + float2(-driftMain, 0.0);

            // Multi-scale primary sculpted billows, far backing canopy, and macro open-sky pockets.
            float cMain = billowFbm5(driftingP);
            float cFar = smoothFbm3(baseP * 0.66 + float2(-driftFar * 0.88 + 11.7, 2.5));
            float macroOpen = smoothFbm3(baseP * float2(0.44, 0.56) + float2(-driftFar * 0.52 + 7.3, 0.6));
            float fineWisp = vnoise(driftingP * 3.8 + float2(-driftMain * 0.6, 4.1));

            // Undulating lower cloud silhouette prevents any horizontal cutoff or stripe band.
            float edgeWave = smoothFbm3(float2(p.x * 2.8 - driftFar * 0.75 + seedOffset * 1.3, 2.2 + morph * 0.4));
            float yCenter = mix(0.245, 0.355, ov) + (edgeWave - 0.5) * mix(0.135, 0.120, ov);
            float yFeather = mix(0.115, 0.130, ov);
            float vertMask = 1.0 - smoothstep(yCenter - yFeather, yCenter + yFeather * 0.55, y);
            float outerMask = 1.0 - smoothstep(mix(0.275, 0.365, ov), outerEnd, y);
            float env = vertMask * outerMask;

            // Combine scales: Cloudy keeps open sky breaks; Overcast builds a dense rolling canopy.
            float cloudyField = cMain * 0.66 + cFar * 0.17 + macroOpen * 0.25 + (fineWisp - 0.5) * 0.08 - 0.06;
            float overcastField = cMain * 0.60 + cFar * 0.29 + macroOpen * 0.21 + (fineWisp - 0.5) * 0.06 + 0.065;
            float rawField = mix(cloudyField, overcastField, ov);

            // Anchor top edge gently (stronger for Overcast canopy, lighter & more open for Cloudy).
            float topAnchor = (1.0 - smoothstep(0.0, mix(0.13, 0.25, ov), y)) * mix(0.045, 0.165, ov);
            // Erode density downward into frayed wispy tendrils before fading completely.
            float erode = (1.0 - env) * mix(0.36, 0.45, ov);
            float field = rawField + topAnchor - erode;

            float loThresh = mix(0.415, 0.255, ov);
            float hiThresh = mix(0.745, 0.635, ov);
            float density = smoothstep(loThresh, hiThresh, field) * smoothstep(0.0, 0.20, env);

            // Directional self-shadowing: upper/right light gives 3D cumulus crests & silver rifts.
            float2 lightStep = float2(0.052, -0.068);
            float cLight1 = billowFbm3(driftingP + lightStep);
            float cLight2 = billowFbm3(driftingP + lightStep * 2.15);
            float slope = (cMain - cLight1) * 2.75 + (cMain - cLight2) * 1.15;

            // Ambient upper illumination + billow thickness self-occlusion.
            float lit = clamp(0.47 + slope + (0.26 - y) * 0.42, 0.0, 1.0);
            float bellyShadow = smoothstep(0.34, 0.90, density) * (1.0 - smoothstep(0.28, 0.76, lit));
            float rimGleam = smoothstep(0.54, 0.90, lit) * smoothstep(0.06, 0.56, density);
            // Secondary silver-gray edge accent along Overcast rifts between heavy dark cloud masses.
            float riftEdge = smoothstep(0.18, 0.54, density) * (1.0 - smoothstep(0.52, 0.88, density)) * smoothstep(0.36, 0.82, lit);

            // Cached topLuminance (top 40% of wallpaper) scales both palette tint and opacity.
            float skyBright = smoothstep(0.08, 0.70, clamp(topLuminance, 0.0, 1.0));

            // Cloudy palette: moody moonlit cool-slate wisps on dark skies -> crisp airy cumulus on bright skies.
            float3 cShadow = mix(float3(0.115, 0.145, 0.195), float3(0.470, 0.545, 0.635), skyBright);
            float3 cBody   = mix(float3(0.285, 0.340, 0.415), float3(0.735, 0.790, 0.855), skyBright);
            float3 cRim    = mix(float3(0.565, 0.630, 0.705), float3(0.935, 0.960, 0.985), skyBright);

            float3 cloudyRgb = mix(cShadow, cBody, smoothstep(0.14, 0.72, lit));
            cloudyRgb = mix(cloudyRgb, cRim, rimGleam * mix(0.68, 0.82, skyBright));
            cloudyRgb = mix(cloudyRgb, cShadow * 0.88, bellyShadow * 0.34);

            // Overcast palette: brooding charcoal & dark slate-gray billows with subtle silver-gray highlight edges.
            float3 oDeep   = mix(float3(0.055, 0.070, 0.092), float3(0.105, 0.130, 0.165), skyBright);
            float3 oSlate  = mix(float3(0.140, 0.172, 0.212), float3(0.235, 0.278, 0.332), skyBright);
            float3 oMid    = mix(float3(0.245, 0.285, 0.335), float3(0.375, 0.425, 0.485), skyBright);
            float3 oSilver = mix(float3(0.545, 0.595, 0.648), float3(0.695, 0.742, 0.792), skyBright);

            float3 overcastRgb = mix(oDeep, oSlate, smoothstep(0.10, 0.56, lit));
            overcastRgb = mix(overcastRgb, oMid, smoothstep(0.46, 0.86, lit) * 0.78);
            overcastRgb = mix(overcastRgb, oDeep * 0.82, bellyShadow * 0.62);
            overcastRgb = mix(overcastRgb, oSilver, clamp(rimGleam * 0.62 + riftEdge * 0.52, 0.0, 0.78));

            float3 rgb = mix(cloudyRgb, overcastRgb, ov);

            // Backlit dawn/dusk twilight rim & underside tint: applied strictly to cloud edges,
            // rifts, and lower cloud boundaries using SoftLight + low-alpha Screen blending so
            // dense cloud cores retain their natural dark/brooding contrast.
            float twi = clamp(twilightIntensity, 0.0, 1.0);
            if (twi > 0.002 && density > 0.01) {
                float duskBias = clamp(twilightDuskBias, 0.0, 1.0);
                float sunX = mix(0.18, 0.82, duskBias);
                float sunSide = 0.52 + 0.48 * exp(-pow((uv.x - sunX) * 1.15, 2.0));

                // Strong core protection keeps dense cloud interiors dark & brooding.
                float coreProtect = 1.0 - smoothstep(0.40, 0.80, density);
                // Thin outer cloud fringes & rifts where backlit sky light wraps around.
                float edgeBand = smoothstep(0.04, 0.28, density) * coreProtect;
                // Undulating lower cloud boundary facing the low horizon glow.
                float lowerBand = smoothstep(yCenter - yFeather * 0.92, yCenter + yFeather * 0.18, y)
                    * smoothstep(0.05, 0.44, density)
                    * (1.0 - smoothstep(0.56, 0.92, density) * 0.80);
                // Downward-facing underside slope catches warm horizon bounce.
                float cBelow = billowFbm3(driftingP + float2(0.0, 0.085));
                float undersideSlope = clamp((cMain - cBelow) * 2.2, 0.0, 1.0)
                    * smoothstep(0.06, 0.46, density)
                    * coreProtect;

                float rimMask = clamp(
                    (lowerBand * 0.95 + edgeBand * 0.58 + riftEdge * 0.52 * coreProtect + undersideSlope * 0.42) * sunSide,
                    0.0,
                    1.0
                );

                float3 dawnRim = float3(0.99, 0.75, 0.56);
                float3 duskRim = float3(0.97, 0.60, 0.36);
                float3 twilightTint = mix(dawnRim, duskRim, duskBias);

                float softWeight = clamp(rimMask * twi * mix(0.92, 0.82, ov), 0.0, 0.82);
                rgb = mix(rgb, blendSoftLight(rgb, twilightTint), softWeight);

                float screenMask = clamp((lowerBand * 0.72 + edgeBand * 0.40) * sunSide * coreProtect, 0.0, 1.0);
                float screenAlpha = clamp(screenMask * twi * mix(0.34, 0.26, ov), 0.0, 0.30);
                rgb = mix(rgb, blendScreen(rgb, twilightTint * 0.74), screenAlpha);
            }

            // Opacity: bright skies show fuller volume; dark skies stay moody without washing out.
            // Overcast stays unmistakably beefier and heavier than Cloudy at every luminance level.
            float cloudyOpacity = mix(0.68, 0.90, skyBright) * density * 0.85;
            float overcastBacking = 0.24 * env * smoothstep(0.14, 0.74, cFar) * mix(0.84, 0.96, skyBright);
            float overcastOpacity = clamp(mix(0.84, 0.97, skyBright) * density * 0.94 + overcastBacking * (1.0 - density * 0.65), 0.0, 0.95);
            float baseOpacity = mix(cloudyOpacity, overcastOpacity, ov);

            // Internal in-cloud sheet lightning glow (Storm only): blooms from WITHIN the dark
            // cloud canopy, lighting up cloud fissures, thin pockets, and surrounding billow rims
            // with cool white-blue radiance (no jagged bolts).
            float flash = clamp(lightningFlash, 0.0, 1.0) * ov;
            float flashAlphaLift = 0.0;
            if (flash > 0.002) {
                float2 d1 = float2((uv.x - lightningOrigin.x) * aspect * 0.68, (uv.y - lightningOrigin.y) * 1.55);
                float2 d2 = float2((uv.x - secondaryLightningOrigin.x) * aspect * 0.78, (uv.y - secondaryLightningOrigin.y) * 1.75);
                float core1 = exp(-dot(d1, d1) * 11.5);
                float core2 = exp(-dot(d2, d2) * 15.0) * 0.62;
                float wideScatter = exp(-dot(d1, d1) * 2.35) + exp(-dot(d2, d2) * 3.1) * 0.45;

                // Forward-scattered glow peaks in thinner crevices & cloud edges while dense bellies stay sculpted.
                float creviceScatter = smoothstep(0.06, 0.58, density) * (1.18 - 0.54 * smoothstep(0.42, 0.95, density));
                float edgeRimScatter = clamp(rimGleam * 0.85 + riftEdge * 1.15, 0.0, 1.0);
                float internalCore = clamp((core1 + core2) * (0.58 + 0.78 * creviceScatter), 0.0, 1.35) * env;
                float edgeLight = clamp(wideScatter * (0.28 * creviceScatter + 0.62 * edgeRimScatter), 0.0, 1.0) * env;

                float3 sheetCoreColor = float3(0.88, 0.95, 1.0);
                float3 sheetRimColor = float3(0.68, 0.82, 0.98);
                rgb += sheetCoreColor * (internalCore * flash * 0.95);
                rgb += sheetRimColor * (edgeLight * flash * 0.62);
                // Slight localized cloud-bank glow lift in semi-transparent rifts during peak flash.
                flashAlphaLift = (internalCore * 0.26 + wideScatter * env * 0.08) * flash;
            }

            float outAlpha = clamp((baseOpacity + flashAlphaLift) * alphaMaster, 0.0, 0.97);
            return half4(half3(clamp(rgb, 0.0, 1.0) * outAlpha), half(outAlpha));
        }
    """

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun createRuntimeShader(): RuntimeShader = RuntimeShader(AGSL_SOURCE)
}

/**
 * Stateful reusable renderer for Cloudy and Overcast overlays with zero per-frame allocations.
 *
 * Uses [VolumetricCloudShader] (AGSL) on API 33+ hardware canvases and automatically falls back
 * to the sculpted multi-lobe Canvas renderer on API < 33 or software canvases.
 */
class VolumetricCloudRenderer(
    private val cloudySeed: Int = 9103,
    private val overcastSeed: Int = 9507,
) {
    private val cloudySeedOffset = ((cloudySeed % 997) / 997f) * 6.0f + 0.7f
    private val overcastSeedOffset = ((overcastSeed % 997) / 997f) * 6.0f + 2.3f

    private var runtimeShader: RuntimeShader? = null
    private var shaderInitFailed = false

    private val agslPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isDither = true
        color = Color.WHITE
        alpha = 255
    }

    // Fallback Canvas resources (allocated lazily only if AGSL cannot run).
    private val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isDither = true
    }
    private val fallbackMatrix = Matrix()
    private val fallbackMaskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        isDither = true
    }
    private val cloudyMaskShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            0xFFFFFFFF.toInt(),
            0xF5FFFFFF.toInt(),
            0xB0FFFFFF.toInt(),
            0x44FFFFFF,
            0x0EFFFFFF,
            0x00FFFFFF,
        ),
        floatArrayOf(0f, 0.18f, 0.27f, 0.34f, 0.39f, TopLuminanceWeatherRules.CLOUD_FEATHER_FADE_END),
        Shader.TileMode.CLAMP,
    )
    private val fallbackOvercastMaskShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            0xFFFFFFFF.toInt(),
            0xFAFFFFFF.toInt(),
            0xC8FFFFFF.toInt(),
            0x5AFFFFFF,
            0x14FFFFFF,
            0x00FFFFFF,
        ),
        floatArrayOf(0f, 0.25f, 0.35f, 0.42f, 0.46f, TopLuminanceWeatherRules.OVERCAST_CANOPY_FADE_END),
        Shader.TileMode.CLAMP,
    )
    private val fallbackSheetGlowShader = android.graphics.RadialGradient(
        0f, 0f, 1f,
        intArrayOf(
            0xF0E6F3FF.toInt(),
            0xAAADCEFA.toInt(),
            0x407CA6E0,
            0x006088C2,
        ),
        floatArrayOf(0f, 0.30f, 0.65f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val fallbackRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isDither = true
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
    }
    private val fallbackDawnRimShader = android.graphics.RadialGradient(
        0f, 0f, 1f,
        intArrayOf(
            0xEEFFD2A2.toInt(),
            0x96F4AC76.toInt(),
            0x2AD88A62,
            0x00C27A5A,
        ),
        floatArrayOf(0f, 0.38f, 0.72f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val fallbackDuskRimShader = android.graphics.RadialGradient(
        0f, 0f, 1f,
        intArrayOf(
            0xEEFFAE6E.toInt(),
            0x96EA864E.toInt(),
            0x2AC86846,
            0x00A65640,
        ),
        floatArrayOf(0f, 0.38f, 0.72f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val fallbackCloudShaders = arrayOfNulls<AdaptiveCloudShaderSet>(TopLuminanceWeatherRules.TINT_BUCKET_COUNT)
    private val fallbackOvercastShaders = arrayOfNulls<AdaptiveCloudShaderSet>(TopLuminanceWeatherRules.TINT_BUCKET_COUNT)
    private val fallbackCloudFormations: List<OrganicCloudSpec> by lazy(LazyThreadSafetyMode.NONE) {
        TopLuminanceWeatherRules.buildOrganicClouds(seed = cloudySeed, isOvercastCanopy = false)
    }
    private val fallbackOvercastFormations: List<OrganicCloudSpec> by lazy(LazyThreadSafetyMode.NONE) {
        TopLuminanceWeatherRules.buildOrganicClouds(seed = overcastSeed, isOvercastCanopy = true)
    }
    private val fallbackStormFormations: List<OrganicCloudSpec> by lazy(LazyThreadSafetyMode.NONE) {
        TopLuminanceWeatherRules.buildOrganicClouds(
            seed = overcastSeed,
            isOvercastCanopy = true,
            isStorm = true,
        )
    }

    /**
     * Draws the **Cloudy** (defined upper-sky wisps & soft billows, top ~25–30%) overlay.
     */
    fun drawCloudy(
        canvas: Canvas,
        width: Float,
        height: Float,
        elapsedSec: Float,
        weatherProfile: TopLuminanceWeatherProfile,
        masterAlpha: Float = 1f,
        twilightRimIntensity: Float = 0f,
        twilightDuskBias: Float = 0.5f,
    ) {
        drawInternal(
            canvas = canvas,
            width = width,
            height = height,
            elapsedSec = elapsedSec,
            weatherProfile = weatherProfile,
            masterAlpha = masterAlpha,
            isOvercast = false,
            twilightRimIntensity = twilightRimIntensity,
            twilightDuskBias = twilightDuskBias,
        )
    }

    /**
     * Draws the **Overcast** (brooding dark slate-gray & charcoal canopy with silver-gray
     * highlight edges, top ~35–40%, feathering smoothly before mid-screen) overlay.
     *
     * When [lightningFlash] > 0 (Storm mode), illuminates the cloud canopy internally with a
     * cool white-blue in-cloud sheet glow blooming from `(lightningOriginX, lightningOriginY)`
     * and `(secondaryOriginX, secondaryOriginY)`.
     */
    fun drawOvercast(
        canvas: Canvas,
        width: Float,
        height: Float,
        elapsedSec: Float,
        weatherProfile: TopLuminanceWeatherProfile,
        masterAlpha: Float = 1f,
        isStorm: Boolean = false,
        lightningFlash: Float = 0f,
        lightningOriginX: Float = 0.5f,
        lightningOriginY: Float = 0.14f,
        secondaryOriginX: Float = 0.36f,
        secondaryOriginY: Float = 0.18f,
        twilightRimIntensity: Float = 0f,
        twilightDuskBias: Float = 0.5f,
    ) {
        drawInternal(
            canvas = canvas,
            width = width,
            height = height,
            elapsedSec = elapsedSec,
            weatherProfile = weatherProfile,
            masterAlpha = masterAlpha,
            isOvercast = true,
            isStorm = isStorm,
            lightningFlash = lightningFlash,
            lightningOriginX = lightningOriginX,
            lightningOriginY = lightningOriginY,
            secondaryOriginX = secondaryOriginX,
            secondaryOriginY = secondaryOriginY,
            twilightRimIntensity = twilightRimIntensity,
            twilightDuskBias = twilightDuskBias,
        )
    }

    private fun drawInternal(
        canvas: Canvas,
        width: Float,
        height: Float,
        elapsedSec: Float,
        weatherProfile: TopLuminanceWeatherProfile,
        masterAlpha: Float,
        isOvercast: Boolean,
        isStorm: Boolean = false,
        lightningFlash: Float = 0f,
        lightningOriginX: Float = 0.5f,
        lightningOriginY: Float = 0.14f,
        secondaryOriginX: Float = 0.36f,
        secondaryOriginY: Float = 0.18f,
        twilightRimIntensity: Float = 0f,
        twilightDuskBias: Float = 0.5f,
    ) {
        val alpha = masterAlpha.coerceIn(0f, 1f)
        if (alpha <= 0.002f || width <= 1f || height <= 1f) return
        val safeTime = if (elapsedSec.isFinite()) (elapsedSec % 86_400f) else 0f
        val safeFlash = if (isOvercast) lightningFlash.coerceIn(0f, 1f) else 0f
        val safeTwilightRim = twilightRimIntensity.coerceIn(0f, 1f)
        val safeDuskBias = twilightDuskBias.coerceIn(0f, 1f)

        val safeStorm = isOvercast && isStorm

        if (renderAgslIfSupported(
                canvas = canvas,
                width = width,
                height = height,
                elapsedSec = safeTime,
                topLuminance = weatherProfile.topLuminance,
                masterAlpha = alpha,
                isOvercast = isOvercast,
                isStorm = safeStorm,
                lightningFlash = safeFlash,
                lightningOriginX = lightningOriginX.coerceIn(0f, 1f),
                lightningOriginY = lightningOriginY.coerceIn(0f, 1f),
                secondaryOriginX = secondaryOriginX.coerceIn(0f, 1f),
                secondaryOriginY = secondaryOriginY.coerceIn(0f, 1f),
                twilightRimIntensity = safeTwilightRim,
                twilightDuskBias = safeDuskBias,
            )
        ) {
            return
        }

        drawCanvasFallback(
            canvas = canvas,
            width = width,
            height = height,
            elapsedSec = safeTime,
            weatherProfile = weatherProfile,
            masterAlpha = alpha,
            isOvercast = isOvercast,
            isStorm = safeStorm,
            lightningFlash = safeFlash,
            lightningOriginX = lightningOriginX.coerceIn(0f, 1f),
            lightningOriginY = lightningOriginY.coerceIn(0f, 1f),
            secondaryOriginX = secondaryOriginX.coerceIn(0f, 1f),
            secondaryOriginY = secondaryOriginY.coerceIn(0f, 1f),
            twilightRimIntensity = safeTwilightRim,
            twilightDuskBias = safeDuskBias,
        )
    }

    private fun renderAgslIfSupported(
        canvas: Canvas,
        width: Float,
        height: Float,
        elapsedSec: Float,
        topLuminance: Float,
        masterAlpha: Float,
        isOvercast: Boolean,
        isStorm: Boolean,
        lightningFlash: Float,
        lightningOriginX: Float,
        lightningOriginY: Float,
        secondaryOriginX: Float,
        secondaryOriginY: Float,
        twilightRimIntensity: Float,
        twilightDuskBias: Float,
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (!canvas.isHardwareAccelerated || shaderInitFailed) return false

        val shader = runtimeShader ?: runCatching {
            VolumetricCloudShader.createRuntimeShader()
        }.getOrNull().also { created ->
            if (created == null) {
                shaderInitFailed = true
            } else {
                runtimeShader = created
            }
        } ?: return false

        val safeTopLuma = if (topLuminance.isFinite()) {
            topLuminance.coerceIn(0f, 1f)
        } else {
            TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
        }
        val bandHeight = (height * if (isOvercast) 0.50f else 0.43f).coerceAtLeast(1f)

        return runCatching {
            shader.setFloatUniform("resolution", width, height)
            shader.setFloatUniform("time", elapsedSec)
            shader.setFloatUniform("topLuminance", safeTopLuma)
            shader.setFloatUniform("overcastMix", if (isOvercast) 1f else 0f)
            shader.setFloatUniform("stormMix", if (isStorm) 1f else 0f)
            shader.setFloatUniform("masterAlpha", masterAlpha)
            shader.setFloatUniform("seedOffset", if (isOvercast) overcastSeedOffset else cloudySeedOffset)
            shader.setFloatUniform("lightningFlash", lightningFlash)
            shader.setFloatUniform("lightningOrigin", lightningOriginX, lightningOriginY)
            shader.setFloatUniform("secondaryLightningOrigin", secondaryOriginX, secondaryOriginY)
            shader.setFloatUniform("twilightIntensity", twilightRimIntensity)
            shader.setFloatUniform("twilightDuskBias", twilightDuskBias)
            agslPaint.shader = shader
            canvas.drawRect(0f, 0f, width, bandHeight, agslPaint)
            agslPaint.shader = null
            true
        }.getOrElse {
            agslPaint.shader = null
            shaderInitFailed = true
            false
        }
    }

    private fun drawCanvasFallback(
        canvas: Canvas,
        width: Float,
        height: Float,
        elapsedSec: Float,
        weatherProfile: TopLuminanceWeatherProfile,
        masterAlpha: Float,
        isOvercast: Boolean,
        isStorm: Boolean,
        lightningFlash: Float,
        lightningOriginX: Float,
        lightningOriginY: Float,
        secondaryOriginX: Float,
        secondaryOriginY: Float,
        twilightRimIntensity: Float,
        twilightDuskBias: Float,
    ) {
        val formations = when {
            isOvercast && isStorm -> fallbackStormFormations
            isOvercast -> fallbackOvercastFormations
            else -> fallbackCloudFormations
        }
        val shaders = if (isOvercast) {
            getFallbackOvercastShaders(weatherProfile.overcastTintBrightness)
        } else {
            getFallbackCloudShaders(weatherProfile.cloudTintBrightness)
        }
        val densityScale = if (isOvercast) weatherProfile.overcastDensityScale else weatherProfile.cloudDensityScale
        val opacityScale = (if (isOvercast) weatherProfile.overcastOpacityScale else weatherProfile.cloudOpacityScale) * masterAlpha
        if (opacityScale <= 0.004f || densityScale <= 0.01f) return

        val fadeEnd = if (isOvercast) {
            TopLuminanceWeatherRules.OVERCAST_CANOPY_FADE_END
        } else {
            TopLuminanceWeatherRules.CLOUD_FEATHER_FADE_END
        }
        val maskBottom = (height * fadeEnd).coerceAtLeast(1f)
        val maskShader = if (isOvercast) fallbackOvercastMaskShader else cloudyMaskShader
        val maxCenterYNorm = if (isOvercast) 0.37f else 0.27f

        val saveCount = canvas.saveLayer(0f, 0f, width, maskBottom, null)
        try {
            for (i in formations.indices) {
                val cloud = formations[i]
                val densityWeight = TopLuminanceWeatherRules.computeDensityWeight(
                    densityRank = cloud.densityRank,
                    densityScale = densityScale,
                )
                if (densityWeight <= 0.01f) continue

                val baseRx = width * cloud.widthNorm
                val baseRy = height * cloud.heightNorm
                val spanX = width + baseRx * 2.5f
                val uX = wrapUnit((cloud.phaseX + cloud.speedX * elapsedSec).toFloat())
                val cx = -baseRx * 1.25f + uX * spanX
                val bobY = sin((2f * PI.toFloat() * elapsedSec / cloud.bobPeriodSec.toFloat()) + cloud.bobPhase.toFloat()) * height * 0.005f
                val maxCenterY = (height * maxCenterYNorm - baseRy * 0.45f).coerceAtLeast(0f)
                val cy = (height * cloud.yNorm + bobY).coerceAtMost(maxCenterY)
                val cloudAlpha = (cloud.alpha * opacityScale * densityWeight).coerceIn(0f, 0.94f)
                if (cloudAlpha <= 0.004f) continue

                val idx = cloud.layerIndex.coerceIn(0, shaders.bodyShaders.lastIndex)
                val bodyShader = if (cloud.isWisp) shaders.wispShaders[idx] else shaders.bodyShaders[idx]
                val highlightShader = if (cloud.isWisp) shaders.wispShaders[idx] else shaders.highlightShaders[idx]
                val shadowShader = shaders.shadowShaders[idx]

                // Sculpted underside shadow for depth (deeper on Overcast billows).
                if (!cloud.isWisp || isOvercast) {
                    drawFallbackEllipse(
                        canvas = canvas,
                        cx = cx,
                        cy = cy + baseRy * (if (isOvercast) 0.26f else 0.22f),
                        rx = baseRx * (if (isOvercast) 0.96f else 0.84f),
                        ry = baseRy * (if (isOvercast) 0.62f else 0.48f),
                        angleDeg = cloud.angleDeg,
                        shader = shadowShader,
                        alpha = (cloudAlpha * if (isOvercast) 0.72f else 0.46f).coerceAtMost(0.92f),
                    )
                }

                for (j in cloud.lobes.indices) {
                    val lobe = cloud.lobes[j]
                    val lx = cx + baseRx * lobe.dxNorm
                    val ly = cy + baseRy * lobe.dyNorm
                    val lrx = baseRx * lobe.rxScale
                    val lry = baseRy * lobe.ryScale
                    drawFallbackEllipse(
                        canvas = canvas,
                        cx = lx,
                        cy = ly,
                        rx = lrx,
                        ry = lry,
                        angleDeg = cloud.angleDeg + lobe.angleOffsetDeg,
                        shader = if (lobe.isHighlight) highlightShader else bodyShader,
                        alpha = (cloudAlpha * lobe.alphaScale).coerceAtMost(0.92f),
                    )
                }

                // Subtle twilight rim/underside tint masked strictly to lower cloud boundary &
                // thin wisps via SRC_ATOP so dense cloud cores stay brooding and sky gaps stay clear.
                if (twilightRimIntensity > 0.002f) {
                    val rimShader = if (twilightDuskBias >= 0.5f) fallbackDuskRimShader else fallbackDawnRimShader
                    val rimAlphaScale = if (isOvercast) 0.30f else 0.42f
                    drawFallbackEllipse(
                        canvas = canvas,
                        cx = cx,
                        cy = cy + baseRy * (if (isOvercast) 0.36f else 0.32f),
                        rx = baseRx * 0.90f,
                        ry = baseRy * (if (isOvercast) 0.34f else 0.38f),
                        angleDeg = cloud.angleDeg,
                        shader = rimShader,
                        alpha = (cloudAlpha * twilightRimIntensity * rimAlphaScale).coerceAtMost(0.36f),
                        paint = fallbackRimPaint,
                    )
                    if (cloud.isWisp) {
                        drawFallbackEllipse(
                            canvas = canvas,
                            cx = cx,
                            cy = cy + baseRy * 0.14f,
                            rx = baseRx * 0.78f,
                            ry = baseRy * 0.42f,
                            angleDeg = cloud.angleDeg,
                            shader = rimShader,
                            alpha = (cloudAlpha * twilightRimIntensity * 0.26f).coerceAtMost(0.28f),
                            paint = fallbackRimPaint,
                        )
                    }
                }
            }

            // Internal in-cloud sheet glow blooming within the overcast canopy during Storm flashes.
            if (isOvercast && lightningFlash > 0.002f) {
                val primaryAlpha = (lightningFlash * masterAlpha * 0.72f).coerceIn(0f, 0.80f)
                drawFallbackEllipse(
                    canvas = canvas,
                    cx = width * lightningOriginX,
                    cy = height * lightningOriginY,
                    rx = width * 0.56f,
                    ry = height * 0.19f,
                    angleDeg = 0f,
                    shader = fallbackSheetGlowShader,
                    alpha = primaryAlpha,
                )
                drawFallbackEllipse(
                    canvas = canvas,
                    cx = width * secondaryOriginX,
                    cy = height * secondaryOriginY,
                    rx = width * 0.42f,
                    ry = height * 0.14f,
                    angleDeg = 0f,
                    shader = fallbackSheetGlowShader,
                    alpha = (primaryAlpha * 0.58f).coerceIn(0f, 0.60f),
                )
            }

            fallbackMatrix.reset()
            fallbackMatrix.setScale(1f, height)
            maskShader.setLocalMatrix(fallbackMatrix)
            fallbackMaskPaint.shader = maskShader
            canvas.drawRect(0f, 0f, width, maskBottom, fallbackMaskPaint)
        } finally {
            canvas.restoreToCount(saveCount)
        }
    }

    private fun drawFallbackEllipse(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        angleDeg: Float,
        shader: Shader,
        alpha: Float,
        paint: Paint = fallbackPaint,
    ) {
        val alphaByte = (alpha * 255f).roundToInt().coerceIn(0, 255)
        if (alphaByte <= 0 || rx <= 0.5f || ry <= 0.5f) return

        paint.shader = shader
        paint.color = Color.WHITE
        paint.alpha = alphaByte

        if (angleDeg == 0f) {
            fallbackMatrix.reset()
            fallbackMatrix.setScale(rx, ry)
            fallbackMatrix.postTranslate(cx, cy)
            shader.setLocalMatrix(fallbackMatrix)
            canvas.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, paint)
        } else {
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(angleDeg)
            fallbackMatrix.reset()
            fallbackMatrix.setScale(rx, ry)
            shader.setLocalMatrix(fallbackMatrix)
            canvas.drawOval(-rx, -ry, rx, ry, paint)
            canvas.restore()
        }
        paint.shader = null
    }

    private fun getFallbackCloudShaders(tintBrightness: Float): AdaptiveCloudShaderSet {
        val bucket = TopLuminanceWeatherRules.quantizeTintBucket(tintBrightness)
        return fallbackCloudShaders[bucket] ?: TopLuminanceWeatherRules.buildAdaptiveCloudShaders(
            TopLuminanceWeatherRules.bucketToTintFraction(bucket),
        ).also { fallbackCloudShaders[bucket] = it }
    }

    private fun getFallbackOvercastShaders(tintBrightness: Float): AdaptiveCloudShaderSet {
        val bucket = TopLuminanceWeatherRules.quantizeTintBucket(tintBrightness)
        return fallbackOvercastShaders[bucket] ?: TopLuminanceWeatherRules.buildAdaptiveOvercastShaders(
            TopLuminanceWeatherRules.bucketToTintFraction(bucket),
        ).also { fallbackOvercastShaders[bucket] = it }
    }

    fun release() {
        runtimeShader = null
        fallbackCloudShaders.fill(null)
        fallbackOvercastShaders.fill(null)
    }

    private fun wrapUnit(value: Float): Float {
        val mod = value % 1f
        return if (mod < 0f) mod + 1f else mod
    }
}
