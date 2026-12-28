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
 * Shared volumetric upper-sky cloud renderer driving **Cloudy** (`overcastMix = 0f, stormMix = 0f`),
 * **Overcast** (`overcastMix = 1f, stormMix = 0f`), and **Storm** (`overcastMix = 1f, stormMix = 1f`)
 * in [com.example.ui.components.DynamicWeatherOverlay] and [RainStormBehindGlassCanvas].
 *
 * - On Android 13+ (API 33+) with a hardware-accelerated canvas, evaluates a single parameterized
 *   AGSL [RuntimeShader] featuring dual-layer out-of-phase billow/deck FBM, per-state minimum
 *   coverage floors, directional self-shadowing, organic undulating lower-edge erosion, internal
 *   Storm lightning underside illumination, and a smooth `uSkyLuminance`-adaptive contrast curve
 *   across `0.35..0.65`.
 * - On API < 33 or software canvases, falls back cleanly to a sculpted multi-lobe Canvas renderer
 *   calibrated to the same `uSkyLuminance` contrast curve, coverage, and feathering targets.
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
        uniform float uSkyLuminance;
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
            float storm = clamp(stormMix, 0.0, 1.0) * ov;
            float alphaMaster = clamp(masterAlpha, 0.0, 1.0);

            // Vertical coverage per state:
            // - Cloudy (ov=0): distinct separated wisps across the top half (y up to 0.50).
            // - Overcast (ov=1, storm=0): broader, softer mist veil across the top third (y up to 0.41).
            // - Storm (ov=1, storm=1): heavier billowing storm canopy (y up to 0.485).
            float outerStart = mix(mix(0.32, 0.26, ov), 0.35, storm);
            float outerEnd = mix(mix(0.50, 0.41, ov), 0.485, storm);
            if (y >= outerEnd || alphaMaster <= 0.002) {
                return half4(0.0);
            }

            float aspect = res.x / res.y;
            float2 p = float2((uv.x - 0.5) * aspect, y);

            // Aspect-independent multi-scale cloud space (wider wisps on Cloudy, broader veil on Overcast).
            float2 baseScale = mix(mix(float2(4.3, 5.4), float2(3.15, 4.35), ov), float2(3.85, 4.95), storm);
            float2 baseP = p * baseScale + float2(seedOffset * 3.7, seedOffset * 1.9);

            // Gentle, continuous parallax drift + subtle internal billowing evolution.
            // Background deck drifts ~2.6x slower than foreground billows so layers stay out of phase.
            // Storm clouds drift +50% faster than standard Overcast without altering Cloudy/Overcast.
            float driftDeck = time * mix(mix(0.014, 0.019, ov), 0.028, storm);
            float driftFar = time * mix(mix(0.021, 0.030, ov), 0.045, storm);
            float driftMain = time * mix(mix(0.036, 0.051, ov), 0.0765, storm);
            float morph = time * mix(0.00975, 0.014625, storm);

            // Organic domain warp curls straight noise into windswept wisps and rolling storm folds.
            float2 warp = float2(
                smoothFbm3(baseP * 0.82 + float2(-driftFar, 1.4 + morph)),
                smoothFbm3(baseP * 0.82 + float2(-driftFar * 0.74 + 5.3, 3.8 - morph))
            );
            float2 warpedP = baseP + (warp - 0.5) * mix(mix(0.76, 0.88, ov), 0.94, storm);
            float2 driftingP = warpedP + float2(-driftMain, 0.0);

            // Foreground sculpted billows + lightweight out-of-phase 3-octave background cloud deck
            // (replaces the old low-frequency macroOpen/cFar pair to eliminate sky-wide dead zones
            // while lowering total octave cost per pixel).
            float cMain = billowFbm5(driftingP);
            float2 deckScale = mix(mix(float2(1.02, 1.16), float2(0.95, 1.15), ov), float2(0.92, 1.12), storm);
            float2 deckWarp = (warp - 0.5) * mix(mix(0.28, 0.34, ov), 0.38, storm);
            float2 deckP = baseP * deckScale + deckWarp + float2(-driftDeck + 23.7 + seedOffset * 1.9, 11.4 + morph * 0.45);
            float cDeck = smoothFbm3(deckP);
            float fineWisp = vnoise(driftingP * 3.8 + float2(-driftMain * 0.6, 4.1));

            // Undulating lower cloud silhouette prevents any horizontal cutoff or stripe band.
            float edgeWave = smoothFbm3(float2(p.x * 2.8 - driftFar * 0.75 + seedOffset * 1.3, 2.2 + morph * 0.4));
            float yCenter = mix(mix(0.275, 0.240, ov), 0.325, storm) + (edgeWave - 0.5) * mix(mix(0.165, 0.105, ov), 0.125, storm);
            float yFeather = mix(mix(0.145, 0.155, ov), 0.135, storm);
            float vertMask = 1.0 - smoothstep(yCenter - yFeather, yCenter + yFeather * 0.55, y);
            float outerMask = 1.0 - smoothstep(outerStart, outerEnd, y);
            float env = vertMask * outerMask;

            // Foreground billow field:
            // - Cloudy carves distinct drifting clouds with open-sky breathing room.
            // - Overcast rolls fuller soft billows above the continuous mist veil.
            // - Storm maintains deep brooding billowing contrast above rain and lightning.
            float cloudyFgField = cMain * 0.82 + cDeck * 0.14 + (fineWisp - 0.5) * 0.10 - 0.035;
            float overcastFgField = cMain * 0.72 + cDeck * 0.28 + (fineWisp - 0.5) * 0.06 + 0.045;
            float stormFgField = cMain * 0.78 + cDeck * 0.22 + (fineWisp - 0.5) * 0.08 + 0.030;
            float rawFgField = mix(mix(cloudyFgField, overcastFgField, ov), stormFgField, storm);

            // Light top anchor keeps Overcast cohesive across the top third while Cloudy stays wispy.
            float topAnchor = (1.0 - smoothstep(0.0, mix(mix(0.11, 0.24, ov), 0.26, storm), y)) * mix(mix(0.01, 0.135, ov), 0.095, storm);
            // Erode density downward into frayed wispy tendrils before fading completely.
            float erode = (1.0 - env) * mix(mix(0.36, 0.32, ov), 0.40, storm);
            float fgField = rawFgField + topAnchor - erode;

            float loThresh = mix(mix(0.375, 0.255, ov), 0.280, storm);
            float hiThresh = mix(mix(0.750, 0.740, ov), 0.720, storm);
            float fgDensity = smoothstep(loThresh, hiThresh, fgField);

            // Out-of-phase background deck density fills gaps in the foreground billows.
            float deckErode = (1.0 - env) * mix(mix(0.32, 0.26, ov), 0.30, storm);
            float deckField = cDeck + topAnchor * 0.65 - deckErode;
            float deckLo = mix(mix(0.39, 0.26, ov), 0.24, storm);
            float deckHi = mix(mix(0.78, 0.72, ov), 0.68, storm);
            float deckWeight = mix(mix(0.68, 0.78, ov), 0.86, storm);
            float deckDensity = smoothstep(deckLo, deckHi, deckField) * deckWeight;

            // Union blend stacks translucent layers organically without harsh clipping.
            float combinedDensity = 1.0 - (1.0 - fgDensity) * (1.0 - deckDensity);

            // Per-state minimum coverage floor applied BEFORE vertical fade so lower sky stays crisp:
            // - Cloudy: 0.0 (relies on dual out-of-phase layers to avoid blanketing 100% of the sky).
            // - Overcast: ~0.20–0.24 continuous semi-translucent base veil modulated subtly by cDeck.
            // - Storm: ~0.38–0.46 heavier continuous brooding deck.
            float baseFloor = mix(mix(0.0, 0.22, ov), 0.42, storm);
            float stateFloor = baseFloor * mix(0.90, 1.10, cDeck);
            float envMask = smoothstep(0.0, 0.32, env);
            float density = max(combinedDensity, stateFloor) * envMask;
            float billowDensity = combinedDensity * envMask;

            // Smooth adaptive contrast curve driven by cached uSkyLuminance:
            // - Dark wallpapers (< 0.35): lightMix = 0.0 (moonlit silver-white crests, luminous edges,
            //   semi-translucent interiors so the wallpaper underneath breathes).
            // - Light wallpapers (> 0.65): lightMix = 1.0 (darker slate/charcoal undersides with
            //   soft white tops for daylight contrast).
            // - Mid-range (0.35..0.65): smooth Hermite blend via smoothstep.
            float skyLuma = clamp(uSkyLuminance, 0.0, 1.0);
            float lightMix = smoothstep(0.35, 0.65, skyLuma);
            float darkMix = 1.0 - lightMix;

            // Directional self-shadowing: upper/right light gives 3D crests & rifts.
            float2 lightStep = float2(0.052, -0.068);
            float cLight1 = billowFbm3(driftingP + lightStep);
            float cLight2 = billowFbm3(driftingP + lightStep * 2.15);
            float slope = (cMain - cLight1) * 2.75 + (cMain - cLight2) * 1.15;

            float lit = clamp(0.47 + slope + (0.28 - y) * 0.42 + (cDeck - 0.5) * 0.14 * max(ov, storm), 0.0, 1.0);
            float bellyShadow = smoothstep(0.18, 0.86, density) * (1.0 - smoothstep(0.24, 0.74, lit));
            // Drive edge rims/contours from billowDensity so base floors stay soft under rolling crests.
            float rimGleam = smoothstep(0.50, 0.88, lit) * smoothstep(0.05, 0.56, billowDensity);
            float riftEdge = smoothstep(0.14, 0.50, billowDensity) * (1.0 - smoothstep(0.50, 0.86, billowDensity)) * smoothstep(0.32, 0.82, lit);
            // Edge contour band lets dark-sky clouds read sharply while keeping dense cores translucent.
            float edgeContour = smoothstep(0.06, 0.32, billowDensity) * (1.0 - smoothstep(0.44, 0.88, billowDensity));

            // Cloudy palette:
            // Dark sky -> moonlit silver-white crests with cool slate translucent body.
            // Light sky -> darker slate/charcoal undersides with soft white tops.
            float3 cShadow = mix(float3(0.320, 0.380, 0.480), float3(0.240, 0.285, 0.355), lightMix);
            float3 cBody   = mix(float3(0.560, 0.630, 0.735), float3(0.620, 0.675, 0.745), lightMix);
            float3 cRim    = mix(float3(0.890, 0.930, 0.985), float3(0.955, 0.975, 0.995), lightMix);

            float3 cloudyRgb = mix(cShadow, cBody, smoothstep(0.14, 0.70, lit));
            cloudyRgb = mix(cloudyRgb, cRim, clamp(rimGleam * mix(0.88, 0.80, lightMix) + edgeContour * darkMix * 0.32, 0.0, 0.94));
            cloudyRgb = mix(cloudyRgb, cShadow * mix(0.90, 0.76, lightMix), bellyShadow * mix(0.22, 0.56, lightMix));

            // Overcast palette:
            // Dark sky -> broader luminous silver-gray mist veil clearly distinct from Clear.
            // Light sky -> slate/charcoal mist undersides with soft white-silver upper sheen.
            float3 oDeep   = mix(float3(0.300, 0.345, 0.415), float3(0.205, 0.245, 0.305), lightMix);
            float3 oSlate  = mix(float3(0.465, 0.515, 0.590), float3(0.345, 0.395, 0.465), lightMix);
            float3 oMid    = mix(float3(0.625, 0.675, 0.745), float3(0.540, 0.590, 0.655), lightMix);
            float3 oSilver = mix(float3(0.855, 0.895, 0.945), float3(0.880, 0.910, 0.945), lightMix);

            float3 overcastRgb = mix(oDeep, oSlate, smoothstep(0.10, 0.54, lit));
            overcastRgb = mix(overcastRgb, oMid, smoothstep(0.44, 0.86, lit) * 0.82);
            overcastRgb = mix(overcastRgb, oDeep * mix(0.92, 0.78, lightMix), bellyShadow * mix(0.20, 0.48, lightMix));
            overcastRgb = mix(overcastRgb, oSilver, clamp(rimGleam * 0.66 + riftEdge * 0.48 + edgeContour * darkMix * 0.24, 0.0, 0.84));

            // Storm palette:
            // Dark sky -> moodier steel-slate interiors with luminous moonlit silver-white rims.
            // Light sky -> deep charcoal undersides with crisp soft-white billow tops.
            float3 sDeep   = mix(float3(0.205, 0.250, 0.330), float3(0.155, 0.190, 0.250), lightMix);
            float3 sSlate  = mix(float3(0.385, 0.440, 0.540), float3(0.275, 0.325, 0.400), lightMix);
            float3 sMid    = mix(float3(0.545, 0.605, 0.705), float3(0.465, 0.520, 0.600), lightMix);
            float3 sSilver = mix(float3(0.865, 0.910, 0.975), float3(0.840, 0.880, 0.925), lightMix);

            float3 stormRgb = mix(sDeep, sSlate, smoothstep(0.10, 0.54, lit));
            stormRgb = mix(stormRgb, sMid, smoothstep(0.44, 0.86, lit) * 0.80);
            stormRgb = mix(stormRgb, sDeep * mix(0.88, 0.74, lightMix), bellyShadow * mix(0.26, 0.54, lightMix));
            stormRgb = mix(stormRgb, sSilver, clamp(rimGleam * 0.76 + riftEdge * 0.58 + edgeContour * darkMix * 0.34, 0.0, 0.88));

            float3 rgb = mix(mix(cloudyRgb, overcastRgb, ov), stormRgb, storm);

            // Sample downward slope once when twilight rim or Storm lightning underside glow is active.
            float twi = clamp(twilightIntensity, 0.0, 1.0);
            float flash = clamp(lightningFlash, 0.0, 1.0) * ov;
            float needsBelow = ((twi > 0.002 && density > 0.01) || flash > 0.002) ? 1.0 : 0.0;
            float cBelow = cMain;
            if (needsBelow > 0.5) {
                cBelow = billowFbm3(driftingP + float2(0.0, 0.085));
            }
            float undersideSlope = clamp((cMain - cBelow) * 2.4, 0.0, 1.0) * smoothstep(0.06, 0.56, density);
            float lowerBand = smoothstep(yCenter - yFeather * 0.92, yCenter + yFeather * 0.22, y)
                * smoothstep(0.05, 0.46, density)
                * (1.0 - smoothstep(0.58, 0.94, density) * 0.78);

            // Backlit dawn/dusk twilight rim & underside tint: applied strictly to cloud edges,
            // rifts, and lower cloud boundaries using SoftLight + low-alpha Screen blending.
            if (twi > 0.002 && density > 0.01) {
                float duskBias = clamp(twilightDuskBias, 0.0, 1.0);
                float sunX = mix(0.18, 0.82, duskBias);
                float sunSide = 0.52 + 0.48 * exp(-pow((uv.x - sunX) * 1.15, 2.0));

                float coreProtect = 1.0 - smoothstep(0.40, 0.80, density);
                float edgeBand = smoothstep(0.04, 0.28, billowDensity) * coreProtect;

                float rimMask = clamp(
                    (lowerBand * 0.95 + edgeBand * 0.58 + riftEdge * 0.52 * coreProtect + undersideSlope * 0.42 * coreProtect) * sunSide,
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

            // Adaptive opacity:
            // - Dark skies boost edge/crest contrast while softening thick cloud interiors so the
            //   wallpaper underneath continues to breathe.
            // - Light skies keep balanced daylight density so dark undersides read cleanly.
            float interiorBreath = mix(1.0 - 0.32 * smoothstep(0.50, 0.94, density), 1.0, lightMix);
            float darkEdgeLift = (edgeContour * 0.22 + rimGleam * 0.16) * darkMix;

            float cloudyOpacity = clamp(
                mix(0.48, 0.56, lightMix) * density * interiorBreath + darkEdgeLift * 0.85,
                0.0,
                mix(0.58, 0.56, lightMix)
            );

            // Overcast and Storm derive their continuous presence directly from the floored dual-layer
            // density field (no stacked single-layer veil/backing patches).
            float overcastOpacity = clamp(
                mix(0.58, 0.50, lightMix) * density * interiorBreath + darkEdgeLift * 0.42,
                0.0,
                mix(0.54, 0.52, lightMix)
            );

            float stormOpacity = clamp(
                mix(0.56, 0.58, lightMix) * density * mix(1.0 - 0.24 * smoothstep(0.56, 0.95, density), 1.0, lightMix)
                    + darkEdgeLift * 0.72,
                0.0,
                mix(0.64, 0.60, lightMix)
            );

            // Let backlit dawn/dusk glow breathe slightly through thin cloud gaps while preserving dense crests.
            float twilightGapTranslucency = 1.0 - (1.0 - smoothstep(0.18, 0.68, density)) * twi * 0.28;
            float baseOpacity = mix(mix(cloudyOpacity, overcastOpacity, ov), stormOpacity, storm) * twilightGapTranslucency;

            // Internal in-cloud sheet lightning glow (Storm only): blooms from WITHIN the cloud
            // canopy and strongly illuminates downward-facing cloud undersides, crevices, and rim
            // edges with cool white-blue radiance during lightning flashes.
            float flashAlphaLift = 0.0;
            if (flash > 0.002) {
                float2 d1 = float2((uv.x - lightningOrigin.x) * aspect * 0.68, (uv.y - lightningOrigin.y) * 1.48);
                float2 d2 = float2((uv.x - secondaryLightningOrigin.x) * aspect * 0.78, (uv.y - secondaryLightningOrigin.y) * 1.68);
                float core1 = exp(-dot(d1, d1) * 10.5);
                float core2 = exp(-dot(d2, d2) * 14.0) * 0.64;
                float wideScatter = exp(-dot(d1, d1) * 2.15) + exp(-dot(d2, d2) * 2.9) * 0.48;

                float creviceScatter = smoothstep(0.06, 0.58, density) * (1.20 - 0.52 * smoothstep(0.42, 0.95, density));
                float undersideGlow = clamp(undersideSlope * 0.85 + lowerBand * 0.75, 0.0, 1.15);
                float edgeRimScatter = clamp(rimGleam * 0.80 + riftEdge * 1.15 + undersideGlow * 0.65, 0.0, 1.25);

                float internalCore = clamp((core1 + core2) * (0.60 + 0.78 * creviceScatter + 0.42 * undersideGlow), 0.0, 1.45) * env;
                float edgeLight = clamp(wideScatter * (0.30 * creviceScatter + 0.68 * edgeRimScatter), 0.0, 1.15) * env;

                float3 sheetCoreColor = float3(0.90, 0.96, 1.0);
                float3 sheetRimColor = float3(0.68, 0.84, 1.0);
                rgb += sheetCoreColor * (internalCore * flash * mix(1.05, 0.85, lightMix));
                rgb += sheetRimColor * (edgeLight * flash * mix(0.76, 0.54, lightMix));
                flashAlphaLift = (internalCore * mix(0.32, 0.24, lightMix) + wideScatter * env * undersideGlow * 0.12) * flash;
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
            0xE0FFFFFF.toInt(),
            0xA8FFFFFF.toInt(),
            0x52FFFFFF,
            0x14FFFFFF,
            0x00FFFFFF,
        ),
        floatArrayOf(0f, 0.20f, 0.31f, 0.40f, 0.46f, 0.50f),
        Shader.TileMode.CLAMP,
    )
    private val fallbackOvercastMaskShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            0xFFFFFFFF.toInt(),
            0xDCFFFFFF.toInt(),
            0x90FFFFFF.toInt(),
            0x36FFFFFF,
            0x0AFFFFFF,
            0x00FFFFFF,
        ),
        floatArrayOf(0f, 0.17f, 0.26f, 0.33f, 0.38f, 0.41f),
        Shader.TileMode.CLAMP,
    )
    private val fallbackStormMaskShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            0xFFFFFFFF.toInt(),
            0xDEFFFFFF.toInt(),
            0x9EFFFFFF.toInt(),
            0x42FFFFFF,
            0x0EFFFFFF,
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
    private val fallbackStormShaders = arrayOfNulls<AdaptiveCloudShaderSet>(TopLuminanceWeatherRules.TINT_BUCKET_COUNT)
    private val fallbackMistVeilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isDither = true
    }
    private val fallbackDarkMistVeilShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            0x38909EB0,
            0x2E8090A4,
            0x186E7D92,
            0x00607084,
        ),
        floatArrayOf(0f, 0.16f, 0.30f, 0.41f),
        Shader.TileMode.CLAMP,
    )
    private val fallbackLightMistVeilShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            0x36526072,
            0x2A606E80,
            0x14707E90,
            0x007E8C9E,
        ),
        floatArrayOf(0f, 0.16f, 0.30f, 0.41f),
        Shader.TileMode.CLAMP,
    )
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
     * Draws the **Cloudy** (distinct, separated drifting wisps across the top half) overlay.
     */
    fun drawCloudy(
        canvas: Canvas,
        width: Float,
        height: Float,
        elapsedSec: Float,
        weatherProfile: TopLuminanceWeatherProfile,
        masterAlpha: Float = 1f,
        skyLuminance: Float = weatherProfile.topLuminance,
        twilightRimIntensity: Float = 0f,
        twilightDuskBias: Float = 0.5f,
    ) {
        drawInternal(
            canvas = canvas,
            width = width,
            height = height,
            elapsedSec = elapsedSec,
            skyLuminance = skyLuminance,
            masterAlpha = masterAlpha,
            isOvercast = false,
            twilightRimIntensity = twilightRimIntensity,
            twilightDuskBias = twilightDuskBias,
        )
    }

    /**
     * Draws the **Overcast** (broader, softer luminous silver-gray mist veil across the top third)
     * or **Storm** (billowing storm canopy with internal lightning underside illumination) overlay.
     *
     * When [lightningFlash] > 0 (Storm mode), illuminates the cloud undersides and crevices
     * internally with a cool white-blue sheet glow blooming from `(lightningOriginX, lightningOriginY)`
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
        skyLuminance: Float = weatherProfile.topLuminance,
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
            skyLuminance = skyLuminance,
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
        skyLuminance: Float,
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
        val safeSkyLuma = if (skyLuminance.isFinite()) {
            skyLuminance.coerceIn(0f, 1f)
        } else {
            TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
        }
        val safeFlash = if (isOvercast) lightningFlash.coerceIn(0f, 1f) else 0f
        val safeTwilightRim = twilightRimIntensity.coerceIn(0f, 1f)
        val safeDuskBias = twilightDuskBias.coerceIn(0f, 1f)

        val safeStorm = isOvercast && isStorm

        if (renderAgslIfSupported(
                canvas = canvas,
                width = width,
                height = height,
                elapsedSec = safeTime,
                skyLuminance = safeSkyLuma,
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
            skyLuminance = safeSkyLuma,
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
        skyLuminance: Float,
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

        val bandHeight = (height * when {
            isStorm -> 0.50f
            isOvercast -> 0.43f
            else -> 0.52f
        }).coerceAtLeast(1f)

        return runCatching {
            shader.setFloatUniform("resolution", width, height)
            shader.setFloatUniform("time", elapsedSec)
            shader.setFloatUniform("uSkyLuminance", skyLuminance)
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
        skyLuminance: Float,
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
        val lightMix = smoothstepFallback(0.35f, 0.65f, skyLuminance)
        val formations = when {
            isOvercast && isStorm -> fallbackStormFormations
            isOvercast -> fallbackOvercastFormations
            else -> fallbackCloudFormations
        }
        val shaders = when {
            isOvercast && isStorm -> getFallbackStormShaders(lightMix)
            isOvercast -> getFallbackOvercastShaders(lightMix)
            else -> getFallbackCloudShaders(lightMix)
        }
        val opacityScale = masterAlpha
        if (opacityScale <= 0.004f) return

        val fadeEnd = when {
            isStorm -> TopLuminanceWeatherRules.OVERCAST_CANOPY_FADE_END
            isOvercast -> 0.41f
            else -> 0.50f
        }
        val maskBottom = (height * fadeEnd).coerceAtLeast(1f)
        val maskShader = when {
            isStorm -> fallbackStormMaskShader
            isOvercast -> fallbackOvercastMaskShader
            else -> cloudyMaskShader
        }
        val maxCenterYNorm = when {
            isStorm -> 0.37f
            isOvercast -> 0.27f
            else -> 0.36f
        }

        val saveCount = canvas.saveLayer(0f, 0f, width, maskBottom, null)
        try {
            // For plain Overcast, lay down a soft luminous top-third mist veil behind wisps.
            if (isOvercast && !isStorm) {
                val veilAlpha = ((0.72f + 0.18f * (1f - lightMix)) * masterAlpha).coerceIn(0f, 1f)
                val veilAlphaByte = (veilAlpha * 255f).roundToInt().coerceIn(0, 255)
                if (veilAlphaByte > 0) {
                    val veilShader = if (lightMix < 0.5f) fallbackDarkMistVeilShader else fallbackLightMistVeilShader
                    fallbackMatrix.reset()
                    fallbackMatrix.setScale(1f, height)
                    veilShader.setLocalMatrix(fallbackMatrix)
                    fallbackMistVeilPaint.shader = veilShader
                    fallbackMistVeilPaint.alpha = veilAlphaByte
                    canvas.drawRect(0f, 0f, width, maskBottom, fallbackMistVeilPaint)
                    fallbackMistVeilPaint.shader = null
                }
            }

            for (i in formations.indices) {
                val cloud = formations[i]
                val baseRx = width * cloud.widthNorm
                val baseRy = height * cloud.heightNorm
                val spanX = width + baseRx * 2.5f
                val uX = wrapUnit((cloud.phaseX + cloud.speedX * elapsedSec).toFloat())
                val cx = -baseRx * 1.25f + uX * spanX
                val bobY = sin((2f * PI.toFloat() * elapsedSec / cloud.bobPeriodSec.toFloat()) + cloud.bobPhase.toFloat()) * height * 0.005f
                val maxCenterY = (height * maxCenterYNorm - baseRy * 0.45f).coerceAtLeast(0f)
                val yScale = if (!isOvercast) 1.22f else 1f
                val cy = (height * cloud.yNorm * yScale + bobY).coerceAtMost(maxCenterY)
                val adaptiveGain = when {
                    isStorm -> 1.02f + 0.10f * (1f - lightMix)
                    isOvercast -> 0.88f + 0.10f * (1f - lightMix)
                    else -> 0.96f + 0.14f * (1f - lightMix)
                }
                val cloudAlpha = (cloud.alpha * opacityScale * adaptiveGain).coerceIn(0f, 0.58f)
                if (cloudAlpha <= 0.004f) continue

                val idx = cloud.layerIndex.coerceIn(0, shaders.bodyShaders.lastIndex)
                val bodyShader = if (cloud.isWisp) shaders.wispShaders[idx] else shaders.bodyShaders[idx]
                val highlightShader = if (cloud.isWisp) shaders.wispShaders[idx] else shaders.highlightShaders[idx]
                val shadowShader = shaders.shadowShaders[idx]

                // Sculpted underside shadow (stronger on light daylight skies for charcoal depth).
                val shadowStrength = (0.34f + 0.42f * lightMix) * if (isOvercast) 1.08f else 0.82f
                if (!cloud.isWisp || isOvercast) {
                    drawFallbackEllipse(
                        canvas = canvas,
                        cx = cx,
                        cy = cy + baseRy * (if (isOvercast) 0.26f else 0.22f),
                        rx = baseRx * (if (isOvercast) 0.96f else 0.84f),
                        ry = baseRy * (if (isOvercast) 0.62f else 0.48f),
                        angleDeg = cloud.angleDeg,
                        shader = shadowShader,
                        alpha = (cloudAlpha * shadowStrength).coerceAtMost(0.54f),
                    )
                }

                for (j in cloud.lobes.indices) {
                    val lobe = cloud.lobes[j]
                    val lx = cx + baseRx * lobe.dxNorm
                    val ly = cy + baseRy * lobe.dyNorm
                    val lrx = baseRx * lobe.rxScale
                    val lry = baseRy * lobe.ryScale
                    // Slightly translucent thick interiors on dark skies; bright crests remain crisp.
                    val lobeAlphaScale = if (lobe.isHighlight) {
                        lobe.alphaScale * (1.0f + 0.18f * (1f - lightMix))
                    } else {
                        lobe.alphaScale * (0.76f + 0.24f * lightMix)
                    }
                    drawFallbackEllipse(
                        canvas = canvas,
                        cx = lx,
                        cy = ly,
                        rx = lrx,
                        ry = lry,
                        angleDeg = cloud.angleDeg + lobe.angleOffsetDeg,
                        shader = if (lobe.isHighlight) highlightShader else bodyShader,
                        alpha = (cloudAlpha * lobeAlphaScale).coerceAtMost(0.56f),
                    )
                }

                // Subtle twilight rim/underside tint masked strictly to lower cloud boundary &
                // thin wisps via SRC_ATOP so dense cloud cores stay sculpted and sky gaps stay clear.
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

            // Internal in-cloud sheet glow blooming from within cloud undersides during Storm flashes.
            if (isOvercast && lightningFlash > 0.002f) {
                val primaryAlpha = (lightningFlash * masterAlpha * (0.82f - 0.14f * lightMix)).coerceIn(0f, 0.88f)
                drawFallbackEllipse(
                    canvas = canvas,
                    cx = width * lightningOriginX,
                    cy = height * (lightningOriginY + 0.04f).coerceAtMost(0.36f),
                    rx = width * 0.58f,
                    ry = height * 0.20f,
                    angleDeg = 0f,
                    shader = fallbackSheetGlowShader,
                    alpha = primaryAlpha,
                    paint = fallbackRimPaint,
                )
                drawFallbackEllipse(
                    canvas = canvas,
                    cx = width * secondaryOriginX,
                    cy = height * (secondaryOriginY + 0.03f).coerceAtMost(0.36f),
                    rx = width * 0.44f,
                    ry = height * 0.15f,
                    angleDeg = 0f,
                    shader = fallbackSheetGlowShader,
                    alpha = (primaryAlpha * 0.62f).coerceIn(0f, 0.64f),
                    paint = fallbackRimPaint,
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

    private fun getFallbackCloudShaders(lightMix: Float): AdaptiveCloudShaderSet {
        val bucket = TopLuminanceWeatherRules.quantizeTintBucket(lightMix)
        return fallbackCloudShaders[bucket] ?: buildAdaptiveFallbackCloudShaders(
            TopLuminanceWeatherRules.bucketToTintFraction(bucket),
        ).also { fallbackCloudShaders[bucket] = it }
    }

    private fun getFallbackOvercastShaders(lightMix: Float): AdaptiveCloudShaderSet {
        val bucket = TopLuminanceWeatherRules.quantizeTintBucket(lightMix)
        return fallbackOvercastShaders[bucket] ?: buildAdaptiveFallbackOvercastShaders(
            TopLuminanceWeatherRules.bucketToTintFraction(bucket),
        ).also { fallbackOvercastShaders[bucket] = it }
    }

    private fun getFallbackStormShaders(lightMix: Float): AdaptiveCloudShaderSet {
        val bucket = TopLuminanceWeatherRules.quantizeTintBucket(lightMix)
        return fallbackStormShaders[bucket] ?: buildAdaptiveFallbackStormShaders(
            TopLuminanceWeatherRules.bucketToTintFraction(bucket),
        ).also { fallbackStormShaders[bucket] = it }
    }

    private fun buildAdaptiveFallbackCloudShaders(t: Float): AdaptiveCloudShaderSet {
        val r = TopLuminanceWeatherRules
        return AdaptiveCloudShaderSet(
            bodyShaders = arrayOf(
                r.makeFeatheredPuffRadial(r.lerpRgb(0xFF8FA1BA.toInt(), 0xFF9EACC0.toInt(), t)),
                r.makeFeatheredPuffRadial(r.lerpRgb(0xFF7B8DA6.toInt(), 0xFF8C9AB0.toInt(), t)),
                r.makeFeatheredPuffRadial(r.lerpRgb(0xFF687A93.toInt(), 0xFF79889E.toInt(), t)),
            ),
            highlightShaders = arrayOf(
                r.makeFeatheredPuffRadial(r.lerpRgb(0xFFE3EDFB.toInt(), 0xFFF4F8FE.toInt(), t)),
                r.makeFeatheredPuffRadial(r.lerpRgb(0xFFCDE0F4.toInt(), 0xFFE6EEF7.toInt(), t)),
                r.makeFeatheredPuffRadial(r.lerpRgb(0xFFB5C7DF.toInt(), 0xFFD5E1EE.toInt(), t)),
            ),
            shadowShaders = arrayOf(
                r.makeFeatheredShadowRadial(r.lerpRgb(0xFF52617A.toInt(), 0xFF3D495A.toInt(), t)),
                r.makeFeatheredShadowRadial(r.lerpRgb(0xFF45536B.toInt(), 0xFF323C4C.toInt(), t)),
                r.makeFeatheredShadowRadial(r.lerpRgb(0xFF39465B.toInt(), 0xFF28303E.toInt(), t)),
            ),
            wispShaders = arrayOf(
                r.makeFeatheredWispRadial(r.lerpRgb(0xFFD2DEF0.toInt(), 0xFFE8EFF8.toInt(), t)),
                r.makeFeatheredWispRadial(r.lerpRgb(0xFFBACAE0.toInt(), 0xFFD5E0EC.toInt(), t)),
                r.makeFeatheredWispRadial(r.lerpRgb(0xFFA2B5CD.toInt(), 0xFFC0CEDE.toInt(), t)),
            ),
        )
    }

    private fun buildAdaptiveFallbackOvercastShaders(t: Float): AdaptiveCloudShaderSet {
        val r = TopLuminanceWeatherRules
        return AdaptiveCloudShaderSet(
            bodyShaders = arrayOf(
                r.makeFeatheredPuffRadial(r.lerpRgb(0xFF8491A3.toInt(), 0xFF6B7788.toInt(), t)),
                r.makeFeatheredPuffRadial(r.lerpRgb(0xFF727F91.toInt(), 0xFF5B6677.toInt(), t)),
                r.makeFeatheredPuffRadial(r.lerpRgb(0xFF606D7E.toInt(), 0xFF4B5565.toInt(), t)),
            ),
            highlightShaders = arrayOf(
                r.makeFeatheredPuffRadial(r.lerpRgb(0xFFDAE4F1.toInt(), 0xFFE0E8F1.toInt(), t)),
                r.makeFeatheredPuffRadial(r.lerpRgb(0xFFC2CEDD.toInt(), 0xFFC8D2DE.toInt(), t)),
                r.makeFeatheredPuffRadial(r.lerpRgb(0xFFA9B6C6.toInt(), 0xFFB0BBC8.toInt(), t)),
            ),
            shadowShaders = arrayOf(
                r.makeFeatheredShadowRadial(r.lerpRgb(0xFF4D586A.toInt(), 0xFF343E4E.toInt(), t)),
                r.makeFeatheredShadowRadial(r.lerpRgb(0xFF414B5C.toInt(), 0xFF2B3341.toInt(), t)),
                r.makeFeatheredShadowRadial(r.lerpRgb(0xFF363F4E.toInt(), 0xFF232A36.toInt(), t)),
            ),
            wispShaders = arrayOf(
                r.makeFeatheredWispRadial(r.lerpRgb(0xFFA8B5C6.toInt(), 0xFF8A97A8.toInt(), t)),
                r.makeFeatheredWispRadial(r.lerpRgb(0xFF919FB1.toInt(), 0xFF758294.toInt(), t)),
                r.makeFeatheredWispRadial(r.lerpRgb(0xFF7B889A.toInt(), 0xFF616D7F.toInt(), t)),
            ),
        )
    }

    private fun buildAdaptiveFallbackStormShaders(t: Float): AdaptiveCloudShaderSet {
        val r = TopLuminanceWeatherRules
        return AdaptiveCloudShaderSet(
            bodyShaders = arrayOf(
                r.makeFeatheredPuffRadial(r.lerpRgb(0xFF62708A.toInt(), 0xFF465366.toInt(), t)),
                r.makeFeatheredPuffRadial(r.lerpRgb(0xFF525F77.toInt(), 0xFF3A4556.toInt(), t)),
                r.makeFeatheredPuffRadial(r.lerpRgb(0xFF434E64.toInt(), 0xFF2E3847.toInt(), t)),
            ),
            highlightShaders = arrayOf(
                r.makeFeatheredPuffRadial(r.lerpRgb(0xFFDCE8F9.toInt(), 0xFFD6E0EC.toInt(), t)),
                r.makeFeatheredPuffRadial(r.lerpRgb(0xFFC1D0E4.toInt(), 0xFFBCC8D6.toInt(), t)),
                r.makeFeatheredPuffRadial(r.lerpRgb(0xFFA4B6CE.toInt(), 0xFFA2B0C0.toInt(), t)),
            ),
            shadowShaders = arrayOf(
                r.makeFeatheredShadowRadial(r.lerpRgb(0xFF344054.toInt(), 0xFF273040.toInt(), t)),
                r.makeFeatheredShadowRadial(r.lerpRgb(0xFF2B3547.toInt(), 0xFF202835.toInt(), t)),
                r.makeFeatheredShadowRadial(r.lerpRgb(0xFF232B3A.toInt(), 0xFF19202B.toInt(), t)),
            ),
            wispShaders = arrayOf(
                r.makeFeatheredWispRadial(r.lerpRgb(0xFF8C9EB8.toInt(), 0xFF6C7A8E.toInt(), t)),
                r.makeFeatheredWispRadial(r.lerpRgb(0xFF7688A1.toInt(), 0xFF596679.toInt(), t)),
                r.makeFeatheredWispRadial(r.lerpRgb(0xFF61728B.toInt(), 0xFF475364.toInt(), t)),
            ),
        )
    }

    fun release() {
        runtimeShader = null
        fallbackCloudShaders.fill(null)
        fallbackOvercastShaders.fill(null)
        fallbackStormShaders.fill(null)
    }

    private fun smoothstepFallback(edge0: Float, edge1: Float, value: Float): Float {
        val x = ((value - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    private fun wrapUnit(value: Float): Float {
        val mod = value % 1f
        return if (mod < 0f) mod + 1f else mod
    }
}
