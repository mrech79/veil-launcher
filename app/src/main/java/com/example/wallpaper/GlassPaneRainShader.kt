package com.example.wallpaper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.os.PowerManager
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.model.SeasonalDynamicWeatherMapper
import com.example.model.TwilightScheduleResolver
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Android 13+ (API 33+) AGSL [RuntimeShader] glass-pane rain & storm droplet effect applied via
 * [RenderEffect.createRuntimeShaderEffect] strictly to the wallpaper background layer.
 *
 * Single parameterized shader program driving both Rain (`storminess = 0.0`) and Storm
 * (`storminess = 1.0`) with zero shader duplication:
 * - Optically refracts the underlying wallpaper + clouds + falling rain streaks (zero flat gray
 *   circles or opaque bubbles).
 * - Realistic 3D glass lighting: bright curved specular meniscus along the bottom rim, subtle dark
 *   inner shadow along the top rim, delicate Fresnel edge sheen, and crisp upper-left glint.
 * - Layer 1: Varied static/micro condensation beads resting across the screen glass.
 * - Layer 2: Prominent 3D teardrop-shaped drops sliding slowly downward along glass-anchored
 *   organic wavy paths, leaving a faint fading refractive wet trail behind them.
 * - Storm mode increases droplet density & slide speed and briefly brightens droplet rim highlights
 *   in lockstep with internal in-cloud sheet lightning (`lightningFlash`, `lightningOrigin`).
 */
object GlassPaneRainShader {

    /** Returns true when Android 13+ AGSL [RuntimeShader] + [RenderEffect] is supported. */
    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    /**
     * Single parameterized AGSL shader source driving both Rain (`storminess = 0`) and
     * Storm (`storminess = 1`) over [content] (wallpaper + storm clouds/flash + falling rain).
     */
    const val AGSL_SOURCE: String = """
        uniform shader content;
        uniform float2 resolution;
        uniform float time;
        uniform float intensity;
        uniform float topLuminance;
        uniform float overallBrightness;
        uniform float storminess;
        uniform float lightningFlash;
        uniform float2 lightningOrigin;

        // Trigonometric-free polynomial hashes avoid half-precision banding across mobile GPUs.
        float hash12(float2 p) {
            float3 p3 = fract(float3(p.xyx) * 0.1031);
            p3 += dot(p3, p3.yzx + 33.33);
            return fract((p3.x + p3.y) * p3.z);
        }

        float2 hash22(float2 p) {
            float3 p3 = fract(float3(p.xyx) * float3(0.1031, 0.1030, 0.0973));
            p3 += dot(p3, p3.yzx + 33.33);
            return fract((p3.xx + p3.yz) * p3.zy);
        }

        // Layer 1: Static & micro water beads resting across the glass pane.
        // Returns float3(normalX, normalY, mask).
        float3 evalStaticBeads(
            float2 uv,
            float gridScale,
            float t,
            float seedOffset,
            float occupancy,
            float minRadius,
            float maxRadius
        ) {
            float2 g = uv * gridScale;
            float2 cell = floor(g);
            float2 local = fract(g) - 0.5;

            float2 rnd = hash22(cell + float2(seedOffset, seedOffset * 1.73));
            float pick = hash12(cell * 1.37 + float2(seedOffset * 2.13, 7.31));
            if (pick > occupancy) {
                return float3(0.0);
            }

            // Gentle, very slow condensation breathing so resting beads feel organic.
            float cycle = fract(t * (0.012 + rnd.x * 0.010) + pick * 11.7);
            float breath = 0.78 + 0.22 * sin(cycle * 6.2831853);

            float2 center = (rnd - 0.5) * 0.48;
            float2 d = local - center;
            // Subtle gravity sag on plump resting drops.
            d.y *= 0.92;
            d.x *= 1.0 + clamp(d.y * 0.42, -0.09, 0.11);

            float sizeRand = fract(rnd.x * 7.13 + rnd.y * 3.71);
            float r = mix(minRadius, maxRadius, sizeRand) * (0.88 + 0.12 * breath);
            float dist = length(d);
            float edge = max(0.014, r * 0.16);
            float mask = smoothstep(r, r - edge, dist);
            if (mask <= 0.001) {
                return float3(0.0);
            }

            float2 n = (d / max(r, 0.001)) * mask;
            return float3(n.x, n.y, mask);
        }

        // Glass-anchored organic sinuous path for a sliding teardrop (strictly pinned to the glass,
        // never wiggling sideways as time advances so the wet wake stays stationary on the pane).
        float wobblePathX(float localY, float2 cellSeed, float storm) {
            float baseX = (cellSeed.x - 0.5) * mix(0.30, 0.26, storm);
            float phaseY = localY + 0.5;
            float ampScale = mix(1.0, 1.18, storm);
            float w1 = sin(phaseY * 6.45 + cellSeed.y * 6.2831853) * (0.145 * ampScale);
            float w2 = sin(phaseY * 14.2 + cellSeed.x * 11.31) * (0.048 * ampScale);
            float w3 = cos(phaseY * 3.3 + (cellSeed.x + cellSeed.y) * 5.7) * (0.055 * ampScale);
            return clamp(baseX + w1 + w2 + w3, -0.43, 0.43);
        }

        // Layer 2: Prominent 3D sliding teardrops with organic wavy paths, faint fading wet trails,
        // and tiny residual micro-beads clinging along the wake.
        // Returns float4(normalX, normalY, dropMask, trailMask).
        float4 evalSlidingLayer(
            float2 uv,
            float2 gridSize,
            float2 phaseShift,
            float t,
            float seedOffset,
            float speedScale,
            float baseRadius,
            float occupancy,
            float storm
        ) {
            float2 st = uv * gridSize + phaseShift;
            float2 cell = floor(st);
            float2 local = fract(st) - 0.5;

            float2 cellSeed = hash22(cell + float2(seedOffset, seedOffset * 1.91));
            float activeRand = hash12(cell * 1.71 + float2(seedOffset * 3.17, 4.93));
            if (activeRand > occupancy) {
                return float4(0.0);
            }

            // Natural slow downward slide in Rain, noticeably faster during Storm.
            float speed = (0.044 + cellSeed.y * 0.032) * speedScale;
            float p = fract(t * speed + cellSeed.x * 9.73 + cellSeed.y * 4.17);
            float appear = smoothstep(0.0, 0.08, p) * (1.0 - smoothstep(0.85, 1.0, p));
            if (appear <= 0.001) {
                return float4(0.0);
            }

            // Organic stick-slip hesitation + smooth gravity glide downward.
            float rawSlide = smoothstep(0.04, 0.93, p);
            float hesitationAmp = mix(0.032, 0.040, storm);
            float hesitation = sin(rawSlide * 18.849555 + cellSeed.y * 6.2831853)
                * hesitationAmp * rawSlide * (1.0 - rawSlide);
            float slip = clamp(rawSlide + hesitation, 0.0, 1.0);
            float dropY = mix(-0.42, 0.42, slip);
            float dropX = wobblePathX(dropY, cellSeed, storm);

            // Aspect-true glass units so teardrops keep crisp organic 3D proportions.
            float2 deltaIso = float2((local.x - dropX) / gridSize.x, (local.y - dropY) / gridSize.y);
            float dropR = baseRadius * (0.84 + 0.34 * fract(cellSeed.x * 5.17 + cellSeed.y * 2.93));

            // Sculptural 3D teardrop silhouette: slender tapered upper neck, heavy bulbous lower belly.
            float yRel = clamp(deltaIso.y / max(dropR, 0.001), -1.7, 1.5);
            float widthTaper = mix(0.62, 1.12, smoothstep(-1.25, 0.58, yRel));
            float elongation = mix(0.72, 0.67, storm);
            float2 shaped = float2(deltaIso.x / widthTaper, deltaIso.y * elongation);
            float distDrop = length(shaped);
            float dropMask = smoothstep(dropR, dropR * 0.82, distDrop) * appear;
            float2 dropNormal = (shaped / max(dropR, 0.001)) * dropMask;

            // Faint fading wet trail following the exact glass-anchored wavy track behind the drop.
            float distAbove = dropY - local.y;
            float trailMask = 0.0;
            float2 trailNormal = float2(0.0);
            float residualMask = 0.0;
            float2 residualNormal = float2(0.0);

            if (distAbove > 0.0) {
                float trackX = wobblePathX(local.y, cellSeed, storm);
                float dxTrackIso = (local.x - trackX) / gridSize.x;

                float startFade = smoothstep(-0.44, -0.35, local.y);
                float headJoin = smoothstep(0.0, 0.018, distAbove);
                float decayRate = mix(2.75, 2.05, storm);
                float trailLimit = mix(0.76, 0.86, storm);
                float trailDecay = exp(-distAbove * decayRate) * smoothstep(trailLimit, 0.0, distAbove);
                // Smoothly tapers from the teardrop neck into a thin glistening wet ribbon.
                float trailHalfW = dropR * (mix(0.22, 0.25, storm) + 0.30 * exp(-distAbove * 5.8));
                float rawTrail = smoothstep(trailHalfW, trailHalfW * 0.16, abs(dxTrackIso));

                trailMask = rawTrail * startFade * headJoin * trailDecay * appear;
                trailNormal = float2(dxTrackIso / max(trailHalfW, 0.001), 0.12) * trailMask * 0.38;

                // Occasional tiny residual micro-beads clinging along the wet wake.
                float slotCoord = (local.y + 0.5) * 10.5;
                float slotId = floor(slotCoord);
                float slotRnd = hash12(float2(slotId + cell.x * 13.7, cell.y * 7.3 + seedOffset));
                float beadChance = mix(0.48, 0.64, storm);
                if (slotRnd < beadChance && distAbove > (dropR * gridSize.y * 1.55)) {
                    float beadY = (slotId + 0.5 + (slotRnd - 0.26) * 0.42) / 10.5 - 0.5;
                    float beadX = wobblePathX(beadY, cellSeed, storm);
                    float2 bDelta = float2((local.x - beadX) / gridSize.x, (local.y - beadY) / gridSize.y);
                    float bR = dropR * (0.20 + 0.14 * fract(slotRnd * 9.31));
                    float bDist = length(float2(bDelta.x, bDelta.y * 0.90));
                    float bMask = smoothstep(bR, bR * 0.72, bDist) * startFade * trailDecay * appear;
                    residualMask = bMask;
                    residualNormal = (bDelta / max(bR, 0.001)) * bMask * 0.82;
                }
            }

            float combinedDropMask = max(dropMask, residualMask);
            float2 combinedNormal = mix(trailNormal, residualNormal, smoothstep(0.02, 0.30, residualMask));
            combinedNormal = mix(combinedNormal, dropNormal, smoothstep(0.02, 0.35, dropMask));
            float cleanTrail = trailMask * (1.0 - combinedDropMask);

            return float4(combinedNormal.x, combinedNormal.y, combinedDropMask, cleanTrail);
        }

        // Subtle cool stormy atmospheric grade during Storm that breathes during in-cloud flashes.
        float3 applyStormAmbientTint(float3 rgb, float baseAlpha, float yNorm, float topLuma, float stormWeight) {
            if (stormWeight <= 0.001) return rgb;
            float lumaScale = mix(0.24, 1.0, smoothstep(0.06, 0.82, clamp(topLuma, 0.0, 1.0)));
            float skyProfile = mix(0.88, 0.52, smoothstep(0.08, 0.86, yNorm));
            float grade = clamp(stormWeight * lumaScale * skyProfile, 0.0, 1.0);
            float3 stormMult = mix(float3(1.0), float3(0.68, 0.76, 0.86), grade * 0.48);
            float3 cooled = rgb * stormMult;
            float3 stormVeil = float3(0.020, 0.036, 0.064) * baseAlpha * grade * 0.28;
            return clamp(cooled + stormVeil, 0.0, baseAlpha);
        }

        half4 main(float2 fragCoord) {
            half4 baseSample = content.eval(fragCoord);
            float effIntensity = clamp(intensity, 0.0, 1.0);
            if (effIntensity <= 0.001 || resolution.x <= 1.0 || resolution.y <= 1.0) {
                return baseSample;
            }

            float storm = clamp(storminess, 0.0, 1.0);
            float flash = clamp(lightningFlash, 0.0, 1.0);
            float minDim = max(min(resolution.x, resolution.y), 1.0);
            float2 uv = fragCoord / minDim;
            float2 fragNorm = fragCoord / max(resolution, float2(1.0));
            float yNorm = clamp(fragNorm.y, 0.0, 1.0);
            float baseAlpha = float(baseSample.a);
            float stormWeight = storm * effIntensity;

            float effectiveStormTint = stormWeight * (1.0 - flash * 0.45);
            float3 gradedBaseRgb = applyStormAmbientTint(
                float3(baseSample.rgb),
                baseAlpha,
                yNorm,
                topLuminance,
                effectiveStormTint
            );

            // 1. Static & micro resting water beads across the screen glass (denser in Storm).
            float3 accentBeads = evalStaticBeads(
                uv + float2(0.19, 0.43),
                mix(5.2, 6.0, storm),
                time,
                7.1,
                mix(0.18, 0.28, storm),
                0.15,
                0.24
            );
            float3 smallBeads = evalStaticBeads(
                uv,
                mix(12.2, 14.8, storm),
                time,
                17.3,
                mix(0.46, 0.70, storm),
                mix(0.10, 0.115, storm),
                mix(0.21, 0.245, storm)
            );
            float3 microBeads = evalStaticBeads(
                uv + float2(0.37, 0.19),
                mix(24.0, 29.0, storm),
                time,
                61.9,
                mix(0.44, 0.70, storm),
                mix(0.08, 0.095, storm),
                mix(0.17, 0.20, storm)
            );

            float staticMask = max(accentBeads.z, max(smallBeads.z * 0.94, microBeads.z * 0.84));
            float2 staticNormal = mix(microBeads.xy * 0.65, smallBeads.xy, smoothstep(0.05, 0.38, smallBeads.z));
            staticNormal = mix(staticNormal, accentBeads.xy, smoothstep(0.05, 0.35, accentBeads.z));

            // 2. Prominent 3D sliding teardrops + faint fading wavy wet trails.
            float stormSpeedBoost = mix(1.0, 1.78, storm);
            float4 slideHero = evalSlidingLayer(
                uv,
                float2(mix(3.9, 4.9, storm), mix(0.82, 0.96, storm)),
                float2(0.13, 0.07),
                time,
                103.5,
                0.86 * stormSpeedBoost,
                mix(0.0285, 0.0295, storm),
                mix(0.66, 0.90, storm),
                storm
            );
            float4 slideMed = evalSlidingLayer(
                uv,
                float2(mix(6.8, 8.6, storm), mix(1.24, 1.48, storm)),
                float2(0.58, 0.41),
                time,
                211.7,
                1.10 * stormSpeedBoost,
                mix(0.0185, 0.0195, storm),
                mix(0.54, 0.82, storm),
                storm
            );

            float slidingDropMask = max(slideHero.z, slideMed.z);
            float2 slidingNormal = mix(slideMed.xy, slideHero.xy, smoothstep(0.05, 0.45, slideHero.z));
            float trailMask = max(slideHero.w, slideMed.w * 0.86);

            // Additional faster sliding rivulets in Storm (same shader, parameterized by storminess).
            if (storm > 0.05) {
                float4 slideStormFine = evalSlidingLayer(
                    uv,
                    float2(10.6, 1.78),
                    float2(0.31, 0.79),
                    time,
                    337.1,
                    1.38 * stormSpeedBoost,
                    0.0135,
                    0.76 * storm,
                    storm
                );
                float fineDrop = slideStormFine.z * storm;
                slidingNormal = mix(
                    slidingNormal,
                    slideStormFine.xy,
                    smoothstep(0.04, 0.40, fineDrop) * (1.0 - slidingDropMask * 0.7)
                );
                slidingDropMask = max(slidingDropMask, fineDrop);
                trailMask = max(trailMask, slideStormFine.w * 0.76 * storm);
            }

            // Sliding drops absorb/clear static beads directly along their track.
            float clearFactor = clamp(slidingDropMask + trailMask * 0.74, 0.0, 1.0);
            float effectiveStatic = staticMask * (1.0 - clearFactor);

            float dropMask = max(slidingDropMask, effectiveStatic);
            float2 normal2D = mix(staticNormal, slidingNormal, smoothstep(0.02, 0.35, slidingDropMask));
            if (dropMask <= 0.001 && trailMask > 0.001) {
                normal2D = mix(slideMed.xy, slideHero.xy, smoothstep(0.05, 0.45, slideHero.w));
            }

            float wetCoverage = clamp(max(dropMask, trailMask * 0.72) * effIntensity, 0.0, 1.0);
            if (wetCoverage <= 0.001) {
                return half4(half3(gradedBaseRgb), baseSample.a);
            }

            // 3. True 3D optical lens refraction of underlying wallpaper + clouds + falling rain.
            float refractScalePx = minDim * mix(0.052, 0.058, storm) * effIntensity;
            float2 sampleCoord = fragCoord - normal2D * refractScalePx;
            sampleCoord = clamp(sampleCoord, float2(0.5), resolution - float2(0.5));
            half4 refracted = content.eval(sampleCoord);

            // Subtle chromatic micro-dispersion on prominent drops for authentic glass optics.
            float2 caOffset = normal2D * (minDim * 0.0026 * effIntensity * max(slidingDropMask, accentBeads.z));
            half blueShift = content.eval(clamp(sampleCoord - caOffset, float2(0.5), resolution - float2(0.5))).b;
            float3 rawDropRgb = float3(
                float(refracted.r),
                float(refracted.g),
                mix(float(refracted.b), float(blueShift), 0.38)
            );
            float3 dropRgb = applyStormAmbientTint(rawDropRgb, baseAlpha, yNorm, topLuminance, effectiveStormTint);

            // 4. Realistic 3D glass lighting:
            //    - Subtle dark inner shadow along the TOP rim
            //    - Bright curved specular meniscus along the BOTTOM rim
            //    - Delicate Fresnel glass edge & crisp pinpoint sky reflection
            float localLuma = dot(gradedBaseRgb, float3(0.2126, 0.7152, 0.0722));
            float globalLuma = mix(clamp(topLuminance, 0.0, 1.0), clamp(overallBrightness, 0.0, 1.0), smoothstep(0.16, 0.64, yNorm));
            float envLuma = mix(globalLuma, localLuma, 0.45);

            float nLenSq = clamp(dot(normal2D, normal2D), 0.0, 0.985);
            float rNorm = sqrt(nLenSq);
            float3 normal3D = normalize(float3(normal2D.x, normal2D.y, sqrt(max(0.015, 1.0 - nLenSq))));

            // Overhead-left sky key light for realistic glass dome sheen.
            float3 lightDir = normalize(float3(-0.36, -0.62, 0.70));
            float3 viewDir = float3(0.0, 0.0, 1.0);
            float3 halfVec = normalize(lightDir + viewDir);

            // Subtle dark inner shadow hugging the TOP rim (normal2D.y < 0 near outer rim).
            float topInnerShadow = smoothstep(-0.08, -0.86, normal2D.y) * smoothstep(0.26, 0.92, rNorm);
            float outerEdgeDef = smoothstep(0.76, 0.98, rNorm) * (0.45 + 0.55 * smoothstep(0.15, -0.75, normal2D.y));

            // Bright curved specular meniscus hugging the BOTTOM rim (normal2D.y > 0 near outer rim).
            float bottomMeniscus = smoothstep(0.18, 0.92, normal2D.y)
                * smoothstep(0.46, 0.86, rNorm)
                * (1.0 - smoothstep(0.92, 1.0, rNorm));
            float lowerCaustic = smoothstep(0.10, 0.80, normal2D.y)
                * smoothstep(0.16, 0.72, rNorm)
                * (1.0 - smoothstep(0.76, 0.98, rNorm));

            float specPinpoint = pow(max(dot(normal3D, halfVec), 0.0), 54.0);
            float fresnel = pow(1.0 - max(normal3D.z, 0.0), 2.8);

            // Scale lighting gracefully for dark night scenes vs bright daytime skies.
            float meniscusStrength = mix(0.42, 0.84, smoothstep(0.04, 0.76, envLuma));
            float causticStrength = mix(0.10, 0.24, smoothstep(0.06, 0.78, envLuma));
            float specStrength = mix(0.28, 0.62, smoothstep(0.06, 0.78, envLuma));
            float rimStrength = mix(0.11, 0.24, smoothstep(0.06, 0.75, envLuma));
            float topShadowStrength = mix(0.32, 0.46, smoothstep(0.06, 0.75, envLuma));

            float3 glassTint = mix(float3(0.80, 0.89, 0.99), float3(0.98, 0.99, 1.0), smoothstep(0.10, 0.68, envLuma));

            // Apply subtle dark inner shadow along the top rim for immediate 3D dome volume.
            dropRgb *= (1.0 - clamp(topInnerShadow * topShadowStrength + outerEdgeDef * 0.16, 0.0, 0.58) * dropMask);
            // Apply soft internal lower-belly caustic + crisp bright curved bottom meniscus.
            dropRgb += glassTint * (lowerCaustic * causticStrength * dropMask);
            dropRgb += glassTint * (bottomMeniscus * meniscusStrength * dropMask);
            // Apply pinpoint upper specular glint + delicate Fresnel rim.
            dropRgb += glassTint * (specPinpoint * specStrength * dropMask);
            dropRgb += glassTint * (fresnel * rimStrength * dropMask);

            // Faint glistening wet trail edges behind sliding teardrops (refracted + subtle specular edges).
            float trailEdge = smoothstep(0.25, 0.90, abs(normal2D.x) * 2.4) * trailMask * (1.0 - dropMask);
            float trailSheen = (0.032 + 0.052 * smoothstep(0.08, 0.75, envLuma)) * trailMask * (1.0 - dropMask);
            dropRgb += glassTint * (trailSheen + trailEdge * (0.075 + 0.065 * smoothstep(0.08, 0.75, envLuma)));

            // 5. Synchronized in-cloud sheet flash: briefly brighten droplet bottom meniscus & glass rims.
            if (flash > 0.002) {
                float2 toFlash = lightningOrigin - fragNorm;
                float flashDist = length(toFlash);
                float proximity = mix(0.42, 1.0, exp(-flashDist * 1.25));
                float2 flashDir2D = toFlash / max(flashDist, 0.001);
                float nMag = max(rNorm, 0.001);
                float edgeAlign = 0.48 + 0.52 * max(dot(normal2D / nMag, flashDir2D), 0.0);
                float flashRim = pow(1.0 - max(normal3D.z, 0.0), 2.1) * edgeAlign;
                float3 flashTint = float3(0.84, 0.93, 1.0);

                float flashAmp = flash * proximity * effIntensity;
                dropRgb += flashTint * ((bottomMeniscus * 0.62 + flashRim * 0.58 + specPinpoint * 0.35) * flashAmp * dropMask);
                dropRgb += flashTint * (trailMask * (1.0 - dropMask) * 0.14 * flashAmp);
            }

            float3 finalRgb = mix(gradedBaseRgb, clamp(dropRgb, 0.0, baseAlpha), wetCoverage);
            return half4(half3(finalRgb), baseSample.a);
        }
    """

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun createRuntimeShader(): RuntimeShader = RuntimeShader(AGSL_SOURCE)
}

/**
 * Shared, draw-phase-only animation clock & renderer state synchronizing the behind-glass
 * falling rain streaks, Storm Overcast clouds + in-cloud sheet lightning, and the AGSL glass-pane
 * droplet shader from ONE single pause-safe frame loop without per-frame Compose recompositions.
 */
class GlassPaneWeatherClockState internal constructor() {
    val elapsedSecState = mutableFloatStateOf(0f)
    val frameTickState = mutableIntStateOf(0)
    val cloudFlashState = mutableFloatStateOf(0f)
    val dropletFlashState = mutableFloatStateOf(0f)
    val lightningOriginXState = mutableFloatStateOf(0.52f)
    val lightningOriginYState = mutableFloatStateOf(0.14f)
    val secondaryOriginXState = mutableFloatStateOf(0.36f)
    val secondaryOriginYState = mutableFloatStateOf(0.18f)
    val lightningEngine = StormLightningEngine()
    val fallingRainRenderer = FallingRainLayerRenderer(seed = 7319)
    val volumetricCloudRenderer = VolumetricCloudRenderer(cloudySeed = 9103, overcastSeed = 9507)
    val twilightRenderer = TwilightAtmosphereRenderer()
}

/**
 * Battery-safe animation clock for shared Rain & Storm wallpaper effects.
 *
 * Automatically pauses ALL rain, droplet, and in-cloud lightning tickers whenever:
 * - [isPlaying] is `false` (e.g., app drawer or wallpaper sheets open, or weather inactive),
 * - the host [Lifecycle] drops below [Lifecycle.State.STARTED] (home screen not actively visible), or
 * - the device screen turns off (`ACTION_SCREEN_OFF` / `!PowerManager.isInteractive`).
 */
@Composable
fun rememberGlassPaneWeatherClock(
    isPlaying: Boolean,
    stormIntensity: Float,
    topLuminance: Float,
    nightAttenuation: StormNightAttenuation = StormNightAttenuation.FULL,
): GlassPaneWeatherClockState {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state = remember { GlassPaneWeatherClockState() }

    val latestStormIntensity by rememberUpdatedState(stormIntensity.coerceIn(0f, 1f))
    val latestTopLuminance by rememberUpdatedState(
        if (topLuminance.isFinite()) topLuminance.coerceIn(0f, 1f) else TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE,
    )
    val latestNightAttenuation by rememberUpdatedState(nightAttenuation)

    val isForegroundInteractive by com.example.ui.rememberIsForegroundInteractive()

    DisposableEffect(state) {
        onDispose {
            state.volumetricCloudRenderer.release()
        }
    }

    LaunchedEffect(stormIntensity <= 0.001f) {
        if (stormIntensity <= 0.001f) {
            state.lightningEngine.clearActiveStrike()
            state.cloudFlashState.floatValue = 0f
            state.dropletFlashState.floatValue = 0f
            state.frameTickState.intValue += 1
        }
    }

    LaunchedEffect(lifecycleOwner, isPlaying, isForegroundInteractive) {
        if (!isPlaying || !isForegroundInteractive) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val dtSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                        state.elapsedSecState.floatValue += dtSec
                        val currentStorm = latestStormIntensity
                        if (currentStorm > 0.001f) {
                            val sample = state.lightningEngine.step(
                                dtSec = dtSec,
                                topLuminance = latestTopLuminance,
                                nightAttenuation = latestNightAttenuation,
                                masterAlpha = currentStorm,
                            )
                            state.cloudFlashState.floatValue = sample.cloudFlashIntensity
                            state.dropletFlashState.floatValue = sample.dropletFlashIntensity
                            state.lightningOriginXState.floatValue = sample.originXNorm
                            state.lightningOriginYState.floatValue = sample.originYNorm
                            state.secondaryOriginXState.floatValue = sample.secondaryOriginXNorm
                            state.secondaryOriginYState.floatValue = sample.secondaryOriginYNorm
                        } else if (state.dropletFlashState.floatValue > 0f || state.cloudFlashState.floatValue > 0f) {
                            state.lightningEngine.clearActiveStrike()
                            state.cloudFlashState.floatValue = 0f
                            state.dropletFlashState.floatValue = 0f
                        }
                        state.frameTickState.intValue += 1
                    }
                    lastNanos = frameNanos
                }
            }
        }
    }

    return state
}

/**
 * Convenience clock returning only elapsed seconds when lightning is not needed.
 */
@Composable
fun rememberGlassPaneRainTime(isPlaying: Boolean): State<Float> {
    val clock = rememberGlassPaneWeatherClock(
        isPlaying = isPlaying,
        stormIntensity = 0f,
        topLuminance = TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE,
    )
    return clock.elapsedSecState
}

/**
 * Renders the behind-glass **Rain** and **Storm** atmospheric layers strictly inside the wallpaper
 * backdrop container BEFORE [Modifier.glassPaneRainEffect] refracts the glass-pane droplets:
 * 1. **Storm Clouds & In-Cloud Sheet Lightning** (when [stormIntensity] > 0): soft localized
 *    upper-sky sheet glow + brooding Overcast dark slate/charcoal upper cloud canopy (top ~35–40%)
 *    illuminated internally by cool white-blue sheet flashes (zero jagged bolts).
 * 2. **Shared Background Falling Rain Layer** (when [rainIntensity] > 0): crisp translucent
 *    silver-white streaks angled ~12–15° top-right to bottom-left, moderate density in Rain and
 *    denser/faster in Storm.
 */
@Composable
fun RainStormBehindGlassCanvas(
    clockState: GlassPaneWeatherClockState,
    rainIntensity: Float,
    stormIntensity: Float,
    topLuminance: Float,
    overallBrightness: Float,
    modifier: Modifier = Modifier,
    sunriseMinutes: Int = SeasonalDynamicWeatherMapper.DEFAULT_SUNRISE_MINUTES,
    sunsetMinutes: Int = SeasonalDynamicWeatherMapper.DEFAULT_SUNSET_MINUTES,
    twilightOffsetMinutes: Int = TwilightScheduleResolver.DEFAULT_OFFSET_MINUTES,
    isLockScreen: Boolean = false,
) {
    val clampedRain = rainIntensity.coerceIn(0f, 1f)
    val clampedStorm = stormIntensity.coerceIn(0f, 1f)
    if (clampedRain <= 0.001f && clampedStorm <= 0.001f) return

    val safeTopLuma = if (topLuminance.isFinite()) {
        topLuminance.coerceIn(0f, 1f)
    } else {
        TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
    }
    val safeOverall = if (overallBrightness.isFinite()) {
        overallBrightness.coerceIn(0f, 1f)
    } else {
        safeTopLuma
    }
    val weatherProfile = remember(safeTopLuma) {
        TopLuminanceWeatherRules.evaluate(safeTopLuma)
    }

    Canvas(modifier = modifier) {
        // Read frame tick strictly in the draw phase so updates never trigger recomposition.
        clockState.frameTickState.intValue
        if (size.width <= 1f || size.height <= 1f) return@Canvas
        val elapsedSec = clockState.elapsedSecState.floatValue
        val storminess = if (clampedRain > 0.001f) {
            (clampedStorm / clampedRain).coerceIn(0f, 1f)
        } else {
            clampedStorm
        }
        val cloudFlash = clockState.cloudFlashState.floatValue
        val dropletFlash = clockState.dropletFlashState.floatValue
        val (dawnWeight, duskWeight) = clockState.twilightRenderer.sampleLiveWeights(
            sunriseMinutes = sunriseMinutes,
            sunsetMinutes = sunsetMinutes,
            offsetMinutes = twilightOffsetMinutes,
        )
        val twilightState = TwilightAtmosphereRules.resolveState(
            dawnWeight = dawnWeight,
            duskWeight = duskWeight,
            weatherAttenuation = TwilightAtmosphereRules.ATTENUATION_RAIN_STORM,
            weatherProfile = weatherProfile,
            masterAlpha = max(clampedRain, clampedStorm),
            isLockScreen = isLockScreen,
        )

        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas

            // 0. Base-sky backlit dawn/dusk horizon gradient strictly behind storm clouds & rain.
            if (twilightState.isActive) {
                clockState.twilightRenderer.drawSkyHorizonBackdrop(
                    canvas = native,
                    width = size.width,
                    height = size.height,
                    elapsedSec = elapsedSec,
                    state = twilightState,
                )
            }

            // 1. Storm clouds (reusing Overcast dark slate/charcoal upper canopy) + in-cloud sheet flash.
            if (clampedStorm > 0.001f) {
                clockState.lightningEngine.drawBehindGlass(
                    canvas = native,
                    width = size.width,
                    height = size.height,
                )
                clockState.volumetricCloudRenderer.drawOvercast(
                    canvas = native,
                    width = size.width,
                    height = size.height,
                    elapsedSec = elapsedSec,
                    weatherProfile = weatherProfile,
                    masterAlpha = clampedStorm,
                    isStorm = true,
                    lightningFlash = cloudFlash,
                    lightningOriginX = clockState.lightningOriginXState.floatValue,
                    lightningOriginY = clockState.lightningOriginYState.floatValue,
                    secondaryOriginX = clockState.secondaryOriginXState.floatValue,
                    secondaryOriginY = clockState.secondaryOriginYState.floatValue,
                    twilightRimIntensity = twilightState.cloudRimAlpha,
                    twilightDuskBias = twilightState.duskBias,
                )
            }

            // 2. Shared background falling rain streaks (refracted naturally by the glass droplets).
            if (clampedRain > 0.001f) {
                clockState.fallingRainRenderer.draw(
                    canvas = native,
                    width = size.width,
                    height = size.height,
                    elapsedSec = elapsedSec,
                    masterAlpha = clampedRain,
                    storminess = storminess,
                    topLuminance = safeTopLuma,
                    overallBrightness = safeOverall,
                    lightningFlash = dropletFlash,
                )
            }
        }
    }
}

/**
 * Applies the Android 13+ AGSL [RuntimeShader] glass-pane rain / storm [RenderEffect] strictly
 * to the wallpaper background layer this modifier is attached to, driven by a shared
 * [GlassPaneWeatherClockState] so behind-glass rain, storm clouds, sheet flashes, and raindrop
 * illumination stay in lockstep.
 */
fun Modifier.glassPaneRainEffect(
    clockState: GlassPaneWeatherClockState,
    intensity: Float,
    topLuminance: Float,
    overallBrightness: Float,
    storminess: Float = 0f,
): Modifier = composed {
    val clampedIntensity = intensity.coerceIn(0f, 1f)
    val clampedStorm = storminess.coerceIn(0f, 1f)
    val supported = GlassPaneRainShader.isSupported()
    val active = supported && clampedIntensity > 0.001f

    if (!active) {
        return@composed Modifier
    }

    val runtimeShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { GlassPaneRainShader.createRuntimeShader() }.getOrNull()
        } else {
            null
        }
    } ?: return@composed Modifier

    val safeTopLuma = if (topLuminance.isFinite()) topLuminance.coerceIn(0f, 1f) else TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
    val safeOverallLuma = if (overallBrightness.isFinite()) overallBrightness.coerceIn(0f, 1f) else safeTopLuma

    this.graphicsLayer {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            size.width > 1f &&
            size.height > 1f &&
            clampedIntensity > 0.001f
        ) {
            runtimeShader.setFloatUniform("resolution", size.width, size.height)
            runtimeShader.setFloatUniform("time", clockState.elapsedSecState.floatValue)
            runtimeShader.setFloatUniform("intensity", clampedIntensity)
            runtimeShader.setFloatUniform("topLuminance", safeTopLuma)
            runtimeShader.setFloatUniform("overallBrightness", safeOverallLuma)
            runtimeShader.setFloatUniform("storminess", clampedStorm)
            runtimeShader.setFloatUniform("lightningFlash", clockState.dropletFlashState.floatValue)
            runtimeShader.setFloatUniform(
                "lightningOrigin",
                clockState.lightningOriginXState.floatValue,
                clockState.lightningOriginYState.floatValue,
            )
            renderEffect = RenderEffect
                .createRuntimeShaderEffect(runtimeShader, "content")
                .asComposeRenderEffect()
        } else {
            renderEffect = null
        }
    }
}

/**
 * Applies the Android 13+ AGSL [RuntimeShader] glass-pane rain / storm [RenderEffect] with an
 * internally managed pause-safe clock (convenience overload for Rain-only call sites).
 */
fun Modifier.glassPaneRainEffect(
    intensity: Float,
    isPlaying: Boolean,
    topLuminance: Float,
    overallBrightness: Float,
    storminess: Float = 0f,
    nightAttenuation: StormNightAttenuation = StormNightAttenuation.FULL,
): Modifier = composed {
    val clampedIntensity = intensity.coerceIn(0f, 1f)
    val clampedStorm = storminess.coerceIn(0f, 1f)
    val active = GlassPaneRainShader.isSupported() && clampedIntensity > 0.001f
    if (!active) return@composed Modifier

    val clockState = rememberGlassPaneWeatherClock(
        isPlaying = isPlaying && active,
        stormIntensity = clampedIntensity * clampedStorm,
        topLuminance = topLuminance,
        nightAttenuation = nightAttenuation,
    )
    this.glassPaneRainEffect(
        clockState = clockState,
        intensity = clampedIntensity,
        topLuminance = topLuminance,
        overallBrightness = overallBrightness,
        storminess = clampedStorm,
    )
}

/**
 * Native hardware-Canvas [RenderNode] wrapper applying the exact same parameterized AGSL
 * [RuntimeShader] glass-pane rain / storm [RenderEffect] inside [com.example.service.VeilWallpaperService] /
 * [SeasonalWallpaperEngine] on Android 13+ (API 33+).
 *
 * Gracefully falls back (returns `false`) on API < 33 or software canvases.
 */
class NativeGlassPaneRainPass {

    private var runtimeShader: RuntimeShader? = null
    private var renderNode: RenderNode? = null
    private var shaderInitFailed = false

    fun renderIfSupported(
        targetCanvas: Canvas,
        widthPx: Int,
        heightPx: Int,
        elapsedSec: Float,
        intensity: Float,
        topLuminance: Float,
        overallBrightness: Float,
        storminess: Float = 0f,
        lightningFlash: Float = 0f,
        lightningOriginX: Float = 0.52f,
        lightningOriginY: Float = 0.14f,
        drawBackdrop: (Canvas) -> Unit,
    ): Boolean {
        val clampedIntensity = intensity.coerceIn(0f, 1f)
        if (clampedIntensity <= 0.001f || widthPx <= 1 || heightPx <= 1) return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (!targetCanvas.isHardwareAccelerated || shaderInitFailed) return false

        val shader = runtimeShader ?: runCatching {
            GlassPaneRainShader.createRuntimeShader()
        }.getOrNull().also { created ->
            if (created == null) {
                shaderInitFailed = true
            } else {
                runtimeShader = created
            }
        } ?: return false

        val node = renderNode ?: RenderNode("VeilGlassPaneRainNode").also { renderNode = it }
        return runCatching {
            node.setPosition(0, 0, widthPx, heightPx)
            val safeTop = if (topLuminance.isFinite()) topLuminance.coerceIn(0f, 1f) else TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
            val safeOverall = if (overallBrightness.isFinite()) overallBrightness.coerceIn(0f, 1f) else safeTop
            val safeStorm = storminess.coerceIn(0f, 1f)
            val safeFlash = lightningFlash.coerceIn(0f, 1f)

            shader.setFloatUniform("resolution", widthPx.toFloat(), heightPx.toFloat())
            shader.setFloatUniform("time", elapsedSec)
            shader.setFloatUniform("intensity", clampedIntensity)
            shader.setFloatUniform("topLuminance", safeTop)
            shader.setFloatUniform("overallBrightness", safeOverall)
            shader.setFloatUniform("storminess", safeStorm)
            shader.setFloatUniform("lightningFlash", safeFlash)
            shader.setFloatUniform(
                "lightningOrigin",
                lightningOriginX.coerceIn(0f, 1f),
                lightningOriginY.coerceIn(0f, 1f),
            )
            node.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader, "content"))

            val recordingCanvas = node.beginRecording(widthPx, heightPx)
            try {
                drawBackdrop(recordingCanvas)
            } finally {
                node.endRecording()
            }
            targetCanvas.drawRenderNode(node)
            true
        }.getOrElse {
            shaderInitFailed = true
            false
        }
    }

    fun release() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { renderNode?.discardDisplayList() }
        }
        renderNode = null
        runtimeShader = null
    }
}

/**
 * Lightweight, luminance-adaptive fallback glass-pane droplet renderer used ONLY when AGSL
 * [RuntimeShader] / [RenderEffect] is unavailable (Android 7–12 / API 24–32, software bitmap
 * exports, or pure system wallpaper without a Compose backdrop buffer).
 *
 * Matches the AGSL 3D glass lighting (subtle dark inner shadow along the top rim, bright curved
 * specular meniscus along the bottom rim, organic wavy fading trails, and flash-lit rims) with
 * zero opaque gray circles or flat bubbles.
 */
class GlassPaneRainFallback {

    private data class BeadSpec(
        val xNorm: Float,
        val yNorm: Float,
        val radiusFraction: Float,
        val cycleSec: Float,
        val phase: Float,
        val isSliding: Boolean,
        val slideSpanNorm: Float,
        val wobblePhase: Float,
        val stormOnly: Boolean,
    )

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    // Ultra-clear glass sheen (nearly transparent center, crisp optical meniscus near outer edge).
    private val clearGlassGradient = RadialGradient(
        0f,
        0.18f,
        1f,
        intArrayOf(
            0x06FFFFFF,
            0x0ADCE9F8,
            0x22EAF4FF,
            0x00DCE9F8,
        ),
        floatArrayOf(0f, 0.62f, 0.90f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val shaderMatrix = android.graphics.Matrix()

    private val beads: List<BeadSpec> = buildList {
        // Indices 0..37: base rain (27 static/micro + 11 sliding teardrops)
        // Indices 38..65: extra storm droplets (16 static/micro + 12 faster sliding teardrops)
        for (i in 0 until 66) {
            val stormOnly = i >= 38
            val isSliding = if (!stormOnly) i >= 27 else i >= 54
            val h1 = hash01(i * 1973 + 17)
            val h2 = hash01(i * 4211 + 83)
            val h3 = hash01(i * 6827 + 41)
            val h4 = hash01(i * 9137 + 19)
            add(
                BeadSpec(
                    xNorm = 0.04f + 0.92f * h1,
                    yNorm = if (isSliding) 0.04f + 0.42f * h2 else 0.04f + 0.92f * h2,
                    radiusFraction = if (isSliding) {
                        0.0095f + 0.0058f * h3
                    } else {
                        0.0032f + 0.0055f * h3
                    },
                    cycleSec = if (isSliding) 11.5f + 9f * h4 else 16f + 12f * h4,
                    phase = h1 * 0.7f + h4 * 0.3f,
                    isSliding = isSliding,
                    slideSpanNorm = if (isSliding) 0.28f + 0.32f * h3 else 0f,
                    wobblePhase = h2 * (2f * PI.toFloat()),
                    stormOnly = stormOnly,
                ),
            )
        }
    }

    /**
     * Draws a subtle cool stormy ambient wash (for fallback paths without the AGSL shader)
     * strictly behind the upper clouds, falling rain, and glass droplets.
     */
    fun drawStormAmbientWash(
        canvas: Canvas,
        width: Float,
        height: Float,
        alpha: Float,
        topLuminance: Float,
        lightningFlash: Float = 0f,
    ) {
        val safeAlpha = alpha.coerceIn(0f, 1f)
        if (safeAlpha <= 0.001f || width <= 1f || height <= 1f) return
        val safeTop = if (topLuminance.isFinite()) topLuminance.coerceIn(0f, 1f) else TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
        val lumaScale = lerp(0.24f, 1.0f, smoothstep(0.06f, 0.82f, safeTop))
        val flashRelief = 1f - lightningFlash.coerceIn(0f, 1f) * 0.42f
        val topWashAlpha = (safeAlpha * lumaScale * flashRelief * 0.30f * 255f).roundToInt().coerceIn(0, 255)
        val bottomWashAlpha = (safeAlpha * lumaScale * flashRelief * 0.16f * 255f).roundToInt().coerceIn(0, 255)
        if (topWashAlpha <= 1) return

        fillPaint.shader = android.graphics.LinearGradient(
            0f,
            0f,
            0f,
            height,
            intArrayOf(
                AndroidColor.argb(topWashAlpha, 10, 17, 30),
                AndroidColor.argb(bottomWashAlpha, 14, 22, 36),
            ),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, width, height, fillPaint)
        fillPaint.shader = null
    }

    fun drawOnNativeCanvas(
        canvas: Canvas,
        width: Float,
        height: Float,
        elapsedSec: Float,
        alpha: Float,
        topLuminance: Float,
        overallBrightness: Float,
        storminess: Float = 0f,
        lightningFlash: Float = 0f,
        lightningOriginX: Float = 0.52f,
        lightningOriginY: Float = 0.14f,
    ) {
        val masterAlpha = alpha.coerceIn(0f, 1f)
        if (masterAlpha <= 0.001f || width <= 1f || height <= 1f) return

        val storm = storminess.coerceIn(0f, 1f)
        val flash = lightningFlash.coerceIn(0f, 1f)
        val minDim = min(width, height)
        val safeTop = if (topLuminance.isFinite()) topLuminance.coerceIn(0f, 1f) else TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
        val safeOverall = if (overallBrightness.isFinite()) overallBrightness.coerceIn(0f, 1f) else safeTop
        val speedMult = lerp(1f, 1.76f, storm)
        val wobbleAmp = minDim * lerp(0.0095f, 0.0115f, storm)

        for (i in beads.indices) {
            val b = beads[i]
            if (b.stormOnly && storm <= 0.02f) continue

            val beadStormAlpha = if (b.stormOnly) storm else 1f
            val cycleSec = b.cycleSec / if (b.isSliding) speedMult else 1f
            val rawCycle = b.phase + elapsedSec / cycleSec
            val p = rawCycle - floor(rawCycle.toDouble()).toFloat()

            val envAlpha = if (b.isSliding) {
                when {
                    p < 0.09f -> smoothstep(0f, 0.09f, p)
                    p > 0.85f -> 1f - smoothstep(0.85f, 1f, p)
                    else -> 1f
                }
            } else {
                0.78f + 0.22f * sin(p * 2f * PI.toFloat())
            }
            if (envAlpha <= 0.01f) continue

            val slideT = if (b.isSliding) {
                val rawS = smoothstep(0.04f, 0.92f, p)
                val slip = rawS + 0.030f * sin(rawS * 6f * PI.toFloat() + b.wobblePhase) * rawS * (1f - rawS)
                slip.coerceIn(0f, 1f)
            } else {
                0f
            }

            val baseX = b.xNorm * width
            val baseY = b.yNorm * height
            val slideDy = slideT * b.slideSpanNorm * height
            val cx = baseX + if (b.isSliding) fallbackWobbleX(slideT, b.wobblePhase, wobbleAmp) else 0f
            val cy = baseY + slideDy
            val r = max(1.5f, minDim * b.radiusFraction)
            val yNorm = (cy / height).coerceIn(0f, 1f)
            val xNorm = (cx / width).coerceIn(0f, 1f)
            val localEnv = lerp(safeTop, safeOverall, smoothstep(0.16f, 0.64f, yNorm))

            val flashProx = if (flash > 0.002f) {
                val dx = lightningOriginX - xNorm
                val dy = lightningOriginY - yNorm
                lerp(0.42f, 1.0f, exp(-sqrt(dx * dx + dy * dy) * 1.25f))
            } else {
                0f
            }
            val flashBoost = flash * flashProx
            val specScale = (lerp(0.36f, 0.78f, smoothstep(0.06f, 0.78f, localEnv)) + flashBoost * 0.62f)
                .coerceAtMost(1.25f)
            val topShadowScale = lerp(0.24f, 0.36f, smoothstep(0.08f, 0.75f, localEnv))
            val dropAlpha = envAlpha * masterAlpha * beadStormAlpha

            // Faint fading wavy wet trail anchored to the exact slide path above the teardrop.
            if (b.isSliding && slideDy > r * 1.8f) {
                val trailSpanT = min(slideT, lerp(0.44f, 0.58f, storm))
                val steps = 6
                for (s in 0 until steps) {
                    val f0 = s / steps.toFloat()
                    val f1 = (s + 1) / steps.toFloat()
                    val t0 = (slideT - trailSpanT * f0).coerceAtLeast(0f)
                    val t1 = (slideT - trailSpanT * f1).coerceAtLeast(0f)
                    val y0 = baseY + t0 * b.slideSpanNorm * height - r * 0.65f
                    val y1 = baseY + t1 * b.slideSpanNorm * height - r * 0.65f
                    val x0 = baseX + fallbackWobbleX(t0, b.wobblePhase, wobbleAmp)
                    val x1 = baseX + fallbackWobbleX(t1, b.wobblePhase, wobbleAmp)
                    val segFade = exp(-f0 * lerp(2.5f, 1.9f, storm))
                    trailPaint.color = AndroidColor.argb(
                        (dropAlpha * (specScale * 0.19f + flashBoost * 0.16f) * segFade * 255f)
                            .roundToInt()
                            .coerceIn(0, 255),
                        220,
                        236,
                        252,
                    )
                    trailPaint.strokeWidth = max(0.85f, r * (0.34f - 0.16f * f0))
                    canvas.drawLine(x0, y0, x1, y1, trailPaint)
                }
            }

            val rx = r * (if (b.isSliding) 0.90f else 1.0f)
            val ry = r * (if (b.isSliding) lerp(1.36f, 1.46f, storm) else 1.06f)

            // Ultra-translucent clear glass body sheen (never an opaque gray bubble).
            shaderMatrix.reset()
            shaderMatrix.setScale(rx, ry)
            shaderMatrix.postTranslate(cx, cy)
            clearGlassGradient.setLocalMatrix(shaderMatrix)
            fillPaint.shader = clearGlassGradient
            fillPaint.alpha = (dropAlpha * lerp(0.45f, 0.80f, specScale.coerceAtMost(1f)) * 255f)
                .roundToInt()
                .coerceIn(0, 255)
            canvas.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, fillPaint)
            fillPaint.shader = null

            // Subtle dark inner shadow along the TOP rim (gives 3D dome depth).
            rimPaint.color = AndroidColor.argb(
                (dropAlpha * topShadowScale * 255f).roundToInt().coerceIn(0, 255),
                8,
                14,
                24,
            )
            rimPaint.strokeWidth = max(0.9f, r * 0.22f)
            canvas.drawArc(
                cx - rx * 0.86f,
                cy - ry * 0.86f,
                cx + rx * 0.86f,
                cy + ry * 0.86f,
                205f,
                130f,
                false,
                rimPaint,
            )

            // Bright curved specular meniscus along the BOTTOM rim (flares during in-cloud flashes).
            rimPaint.color = AndroidColor.argb(
                (dropAlpha * (specScale * 0.62f + flashBoost * 0.48f) * 255f).roundToInt().coerceIn(0, 255),
                238,
                247,
                255,
            )
            rimPaint.strokeWidth = max(0.9f, r * 0.20f)
            canvas.drawArc(
                cx - rx * 0.82f,
                cy - ry * 0.82f,
                cx + rx * 0.82f,
                cy + ry * 0.82f,
                24f,
                132f,
                false,
                rimPaint,
            )

            // Crisp upper-left sky reflection pinpoint glint.
            fillPaint.color = AndroidColor.argb(
                (dropAlpha * min(1f, specScale * 0.82f + flashBoost * 0.35f) * 255f)
                    .roundToInt()
                    .coerceIn(0, 255),
                255,
                255,
                255,
            )
            val glintR = max(0.7f, min(rx, ry) * 0.20f)
            canvas.drawCircle(cx - rx * 0.28f, cy - ry * 0.28f, glintR, fillPaint)
        }
    }

    private fun fallbackWobbleX(t: Float, phase: Float, amp: Float): Float =
        (sin(t * 4.8f * PI.toFloat() + phase) * 0.72f + sin(t * 10.2f * PI.toFloat() + phase * 1.7f) * 0.28f) * amp

    private fun hash01(seed: Int): Float {
        var x = seed
        x = (x xor (x ushr 16)) * 0x45d9f3b
        x = (x xor (x ushr 16)) * 0x45d9f3b
        x = x xor (x ushr 16)
        return ((x and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat())
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / max(0.0001f, edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)
}
