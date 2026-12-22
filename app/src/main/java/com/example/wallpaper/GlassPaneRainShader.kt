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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Android 13+ (API 33+) AGSL [RuntimeShader] glass-pane rain & storm effect applied via
 * [RenderEffect.createRuntimeShaderEffect] strictly to the wallpaper background layer.
 *
 * Parameterized via a single shader program (no shader duplication):
 * - `storminess = 0.0`: calm glass-pane rain with resting micro-beads & slow gravity-sliding trails.
 * - `storminess = 1.0`: heavier storm intensity with higher droplet density, faster gravity-sliding
 *   trails, livelier wind wobble, darker `topLuminance`-scaled stormy ambient tint, and brief
 *   directional specular/Fresnel edge highlights synchronized with behind-glass branching lightning
 *   (`lightningFlash`, `lightningOrigin`) while optically refracting the bolt itself.
 */
object GlassPaneRainShader {

    /** Returns true when Android 13+ AGSL [RuntimeShader] + [RenderEffect] is supported. */
    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    /**
     * Single parameterized AGSL shader source driving both Rain (`storminess = 0`) and
     * Storm (`storminess = 1`) over [content] (wallpaper + optional behind-glass lightning).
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

        // Layer 1: Static & micro condensation beads resting across the glass pane.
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

            // Gentle, very slow condensation breathing so beads feel alive without flickering.
            float cycle = fract(t * (0.014 + rnd.x * 0.012) + pick * 11.7);
            float breath = 0.72 + 0.28 * sin(cycle * 6.2831853);

            float2 center = (rnd - 0.5) * 0.50;
            float2 d = local - center;
            // Subtle gravity sag on resting beads.
            d.y *= 0.91;
            d.x *= 1.0 + clamp(d.y * 0.45, -0.10, 0.12);

            float sizeRand = fract(rnd.x * 7.13 + rnd.y * 3.71);
            float r = mix(minRadius, maxRadius, sizeRand) * (0.86 + 0.14 * breath);
            float dist = length(d);
            float edge = max(0.016, r * 0.18);
            float mask = smoothstep(r, r - edge, dist);
            if (mask <= 0.001) {
                return float3(0.0);
            }

            float2 n = (d / max(r, 0.001)) * mask;
            return float3(n.x, n.y, mask);
        }

        // Glass-anchored organic horizontal wobble path for a sliding droplet cell,
        // parameterized for more aggressive wind-gust wobble during heavy storms.
        float wobblePathX(float localY, float2 cellSeed, float storm, float t) {
            float baseX = (cellSeed.x - 0.5) * mix(0.34, 0.28, storm);
            float phaseY = localY + 0.5;
            float ampScale = mix(1.0, 1.46, storm);
            float w1 = sin(phaseY * mix(7.22566, 8.85, storm) + cellSeed.y * 6.2831853) * (0.13 * ampScale);
            float w2 = sin(phaseY * mix(16.33628, 20.42, storm) + cellSeed.x * 11.31) * (0.042 * ampScale);
            float windGust = storm * (0.072 + 0.032 * sin(t * 1.15 + cellSeed.y * 3.1)) * (phaseY - 0.5);
            return clamp(baseX + w1 + w2 + windGust, -0.44, 0.44);
        }

        // Layer 2: Gravity-sliding teardrops with stick-slip motion, fading wet trail,
        // and tiny residual micro-beads left clinging along the wet track.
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

            // Realistic downward gravity pace, accelerated during storms.
            float speed = (0.048 + cellSeed.y * 0.036) * speedScale;
            float p = fract(t * speed + cellSeed.x * 9.73 + cellSeed.y * 4.17);
            float appear = smoothstep(0.0, 0.08, p) * (1.0 - smoothstep(0.84, 1.0, p));
            if (appear <= 0.001) {
                return float4(0.0);
            }

            // Stick-slip hesitation + smooth gravity glide downward (increasing Y in screen coords).
            float rawSlide = smoothstep(0.04, 0.92, p);
            float hesitationAmp = mix(0.036, 0.048, storm);
            float hesitation = sin(rawSlide * 18.849555 + cellSeed.y * 6.2831853)
                * hesitationAmp * rawSlide * (1.0 - rawSlide);
            float slip = clamp(rawSlide + hesitation, 0.0, 1.0);
            float dropY = mix(-0.41, 0.41, slip);
            float dropX = wobblePathX(dropY, cellSeed, storm, t);

            // Convert cell-space delta into aspect-true glass units so teardrops stay round/organic.
            float2 deltaIso = float2((local.x - dropX) / gridSize.x, (local.y - dropY) / gridSize.y);
            float dropR = baseRadius * (0.82 + 0.34 * fract(cellSeed.x * 5.17 + cellSeed.y * 2.93));

            // Teardrop silhouette: slightly tapered upper crown, heavier rounded bottom belly.
            float yRel = clamp(deltaIso.y / max(dropR, 0.001), -1.5, 1.5);
            float widthTaper = mix(0.76, 1.09, smoothstep(-1.05, 0.65, yRel));
            float elongation = mix(0.78, 0.72, storm);
            float2 shaped = float2(deltaIso.x / widthTaper, deltaIso.y * elongation);
            float distDrop = length(shaped);
            float dropMask = smoothstep(dropR, dropR * 0.80, distDrop) * appear;
            float2 dropNormal = (shaped / max(dropR, 0.001)) * dropMask;

            // Faint wet trail left above the sliding drop along the exact glass-fixed wobble path.
            float distAbove = dropY - local.y;
            float trailMask = 0.0;
            float2 trailNormal = float2(0.0);
            float residualMask = 0.0;
            float2 residualNormal = float2(0.0);

            if (distAbove > 0.0) {
                float trackX = wobblePathX(local.y, cellSeed, storm, t);
                float dxTrackIso = (local.x - trackX) / gridSize.x;

                float startFade = smoothstep(-0.43, -0.35, local.y);
                float headJoin = smoothstep(0.0, 0.022, distAbove);
                float decayRate = mix(3.6, 2.55, storm);
                float trailLimit = mix(0.72, 0.84, storm);
                float trailDecay = exp(-distAbove * decayRate) * smoothstep(trailLimit, 0.0, distAbove);
                float trailHalfW = dropR * (mix(0.24, 0.28, storm) + 0.24 * exp(-distAbove * 5.2));
                float rawTrail = smoothstep(trailHalfW, trailHalfW * 0.14, abs(dxTrackIso));

                trailMask = rawTrail * startFade * headJoin * trailDecay * appear;
                trailNormal = float2(dxTrackIso / max(trailHalfW, 0.001), 0.0) * trailMask * 0.32;

                // Tiny residual micro-beads clinging along the wet wake behind the drop.
                float slotCoord = (local.y + 0.5) * 11.0;
                float slotId = floor(slotCoord);
                float slotRnd = hash12(float2(slotId + cell.x * 13.7, cell.y * 7.3 + seedOffset));
                float beadChance = mix(0.58, 0.72, storm);
                if (slotRnd < beadChance && distAbove > (dropR * gridSize.y * 1.45)) {
                    float beadY = (slotId + 0.5 + (slotRnd - 0.29) * 0.45) / 11.0 - 0.5;
                    float beadX = wobblePathX(beadY, cellSeed, storm, t);
                    float2 bDelta = float2((local.x - beadX) / gridSize.x, (local.y - beadY) / gridSize.y);
                    float bR = dropR * (0.24 + 0.14 * fract(slotRnd * 9.31));
                    float bDist = length(float2(bDelta.x, bDelta.y * 0.90));
                    float bMask = smoothstep(bR, bR * 0.72, bDist) * startFade * trailDecay * appear;
                    residualMask = bMask;
                    residualNormal = (bDelta / max(bR, 0.001)) * bMask * 0.78;
                }
            }

            float combinedDropMask = max(dropMask, residualMask);
            float2 combinedNormal = mix(trailNormal, residualNormal, smoothstep(0.02, 0.30, residualMask));
            combinedNormal = mix(combinedNormal, dropNormal, smoothstep(0.02, 0.35, dropMask));
            float cleanTrail = trailMask * (1.0 - combinedDropMask);

            return float4(combinedNormal.x, combinedNormal.y, combinedDropMask, cleanTrail);
        }

        // Darker stormy slate-indigo ambient tint scaled gracefully by topLuminance so daytime
        // wallpapers feel authentically stormy without crushing dark night wallpapers to black.
        float3 applyStormAmbientTint(float3 rgb, float baseAlpha, float yNorm, float topLuma, float stormWeight) {
            if (stormWeight <= 0.001) return rgb;
            float lumaScale = mix(0.28, 1.0, smoothstep(0.06, 0.82, clamp(topLuma, 0.0, 1.0)));
            float skyProfile = mix(1.0, 0.56, smoothstep(0.06, 0.84, yNorm));
            float grade = clamp(stormWeight * lumaScale * skyProfile, 0.0, 1.0);
            float3 stormMult = mix(float3(1.0), float3(0.56, 0.65, 0.78), grade * 0.64);
            float3 cooled = rgb * stormMult;
            // Subtle cool slate-blue upper atmosphere veil (premultiplied-safe).
            float3 stormVeil = float3(0.032, 0.052, 0.088) * baseAlpha * grade * 0.42;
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

            // Storm ambient darkening eases slightly during a lightning flash so sky illumination breathes.
            float effectiveStormTint = stormWeight * (1.0 - flash * 0.42);
            float3 gradedBaseRgb = applyStormAmbientTint(
                float3(baseSample.rgb),
                baseAlpha,
                yNorm,
                topLuminance,
                effectiveStormTint
            );

            // 1. Static & micro beading droplets across the glass pane (denser during storms).
            float medGrid = mix(11.5, 13.8, storm);
            float microGrid = mix(23.0, 27.5, storm);
            float3 medBeads = evalStaticBeads(
                uv,
                medGrid,
                time,
                17.3,
                mix(0.48, 0.72, storm),
                mix(0.11, 0.125, storm),
                mix(0.22, 0.255, storm)
            );
            float3 microBeads = evalStaticBeads(
                uv + float2(0.37, 0.19),
                microGrid,
                time,
                61.9,
                mix(0.46, 0.70, storm),
                mix(0.08, 0.092, storm),
                mix(0.18, 0.21, storm)
            );

            float staticMask = max(medBeads.z, microBeads.z * 0.86);
            float2 staticNormal = mix(microBeads.xy * 0.62, medBeads.xy, smoothstep(0.05, 0.40, medBeads.z));

            // 2. Gravity-sliding teardrops + fading wet trails (faster & denser during storms).
            float stormSpeedBoost = mix(1.0, 1.85, storm);
            float4 slideLarge = evalSlidingLayer(
                uv,
                float2(mix(4.6, 5.7, storm), mix(0.92, 1.08, storm)),
                float2(0.13, 0.07),
                time,
                103.5,
                0.88 * stormSpeedBoost,
                mix(0.0235, 0.0245, storm),
                mix(0.68, 0.90, storm),
                storm
            );
            float4 slideMed = evalSlidingLayer(
                uv,
                float2(mix(7.4, 9.2, storm), mix(1.32, 1.54, storm)),
                float2(0.58, 0.41),
                time,
                211.7,
                1.12 * stormSpeedBoost,
                mix(0.0165, 0.0172, storm),
                mix(0.56, 0.82, storm),
                storm
            );

            float slidingDropMask = max(slideLarge.z, slideMed.z);
            float2 slidingNormal = mix(slideMed.xy, slideLarge.xy, smoothstep(0.05, 0.45, slideLarge.z));
            float trailMask = max(slideLarge.w, slideMed.w * 0.86);

            // Extra fast fine-rivulet sliding pass active only during Storm for heavy downpour feel.
            if (storm > 0.05) {
                float4 slideStormFine = evalSlidingLayer(
                    uv,
                    float2(11.4, 1.86),
                    float2(0.31, 0.79),
                    time,
                    337.1,
                    1.42 * stormSpeedBoost,
                    0.0125,
                    0.76 * storm,
                    storm
                );
                float fineDrop = slideStormFine.z * storm;
                slidingNormal = mix(slidingNormal, slideStormFine.xy, smoothstep(0.04, 0.40, fineDrop) * (1.0 - slidingDropMask * 0.7));
                slidingDropMask = max(slidingDropMask, fineDrop);
                trailMask = max(trailMask, slideStormFine.w * 0.78 * storm);
            }

            // Sliding drops absorb/clear static beads directly underneath their path.
            float clearFactor = clamp(slidingDropMask + trailMask * 0.72, 0.0, 1.0);
            float effectiveStatic = staticMask * (1.0 - clearFactor);

            float dropMask = max(slidingDropMask, effectiveStatic);
            float2 normal2D = mix(staticNormal, slidingNormal, smoothstep(0.02, 0.35, slidingDropMask));
            if (dropMask <= 0.001 && trailMask > 0.001) {
                normal2D = mix(slideMed.xy, slideLarge.xy, smoothstep(0.05, 0.45, slideLarge.w));
            }

            float wetCoverage = clamp(max(dropMask, trailMask * 0.68) * effIntensity, 0.0, 1.0);
            if (wetCoverage <= 0.001) {
                return half4(half3(gradedBaseRgb), baseSample.a);
            }

            // 3. 3D optical refraction of the underlying wallpaper + behind-glass lightning bolts.
            float refractScalePx = minDim * mix(0.044, 0.049, storm) * effIntensity;
            float2 sampleCoord = fragCoord - normal2D * refractScalePx;
            sampleCoord = clamp(sampleCoord, float2(0.5), resolution - float2(0.5));
            half4 refracted = content.eval(sampleCoord);

            // Subtle chromatic cool-glass micro-offset on larger drops for authentic wet optics.
            float2 caOffset = normal2D * (minDim * 0.0024 * effIntensity * slidingDropMask);
            half blueShift = content.eval(clamp(sampleCoord - caOffset, float2(0.5), resolution - float2(0.5))).b;
            float3 rawDropRgb = float3(
                float(refracted.r),
                float(refracted.g),
                mix(float(refracted.b), float(blueShift), 0.40)
            );
            float3 dropRgb = applyStormAmbientTint(rawDropRgb, baseAlpha, yNorm, topLuminance, effectiveStormTint);

            // 4. Wallpaper-luminance adaptive lighting + brief directional lightning rim illumination.
            float localLuma = dot(gradedBaseRgb, float3(0.2126, 0.7152, 0.0722));
            float globalLuma = mix(clamp(topLuminance, 0.0, 1.0), clamp(overallBrightness, 0.0, 1.0), smoothstep(0.16, 0.64, yNorm));
            float envLuma = mix(globalLuma, localLuma, 0.42);

            // Reconstruct 3D unit surface normal on the droplet dome.
            float nLenSq = clamp(dot(normal2D, normal2D), 0.0, 0.98);
            float3 normal3D = normalize(float3(normal2D.x, normal2D.y, sqrt(max(0.02, 1.0 - nLenSq))));

            // Overhead-left key light matching natural sky illumination.
            float3 lightDir = normalize(float3(-0.42, -0.58, 0.69));
            float3 viewDir = float3(0.0, 0.0, 1.0);
            float3 halfVec = normalize(lightDir + viewDir);

            // Crisp specular glint + soft Fresnel rim + lower-belly internal caustic focus.
            float specTight = pow(max(dot(normal3D, halfVec), 0.0), 42.0);
            float specBroad = pow(max(dot(normal3D, halfVec), 0.0), 10.0);
            float fresnel = pow(1.0 - max(normal3D.z, 0.0), 2.6);
            float lowerCaustic = smoothstep(0.10, 0.85, normal2D.y) * (1.0 - smoothstep(0.75, 1.0, sqrt(nLenSq)));
            float undersideShadow = smoothstep(0.32, 0.94, normal2D.y) * smoothstep(0.22, 0.85, sqrt(nLenSq));

            // Scale specular and shadow subtly so night wallpapers stay calm & dark while bright skies stay crisp.
            float specStrength = mix(0.24, 0.68, smoothstep(0.06, 0.78, envLuma));
            float causticStrength = mix(0.08, 0.24, smoothstep(0.08, 0.80, envLuma));
            float rimStrength = mix(0.10, 0.26, smoothstep(0.06, 0.75, envLuma));
            float shadowStrength = mix(0.16, 0.28, smoothstep(0.08, 0.75, envLuma));

            float3 specTint = mix(float3(0.76, 0.86, 0.98), float3(0.98, 0.99, 1.0), smoothstep(0.12, 0.68, envLuma));

            // Subtle underside depth shadow inside lower droplet meniscus.
            dropRgb *= (1.0 - undersideShadow * shadowStrength * dropMask);
            // Internal light convergence caustic at bottom belly of droplet.
            dropRgb += specTint * (lowerCaustic * causticStrength * dropMask);
            // Crisp upper-left specular highlight + Fresnel glass edge glint.
            dropRgb += specTint * ((specTight * 0.82 + specBroad * 0.18) * specStrength * dropMask);
            dropRgb += specTint * (fresnel * rimStrength * dropMask);

            // Subtle wet sheen along the fading trail behind sliding droplets.
            float trailSheen = (0.045 + 0.065 * smoothstep(0.10, 0.75, envLuma)) * trailMask * (1.0 - dropMask);
            dropRgb += specTint * trailSheen;

            // 5. Behind-glass lightning flash: directional droplet edge highlights & crisp Fresnel rim flare.
            if (flash > 0.002) {
                float2 toBolt = lightningOrigin - fragNorm;
                float boltDist = length(toBolt);
                float proximity = mix(0.45, 1.0, exp(-boltDist * 1.35));
                float2 boltDir2D = toBolt / max(boltDist, 0.001);
                float3 boltLightDir = normalize(float3(boltDir2D.x * 0.85, boltDir2D.y * 0.85, 0.58));
                float3 boltHalf = normalize(boltLightDir + viewDir);

                float nMag = max(sqrt(nLenSq), 0.001);
                float edgeAlign = 0.42 + 0.58 * max(dot(normal2D / nMag, boltDir2D), 0.0);
                float boltRim = pow(1.0 - max(normal3D.z, 0.0), 1.95) * edgeAlign;
                float boltSpec = pow(max(dot(normal3D, boltHalf), 0.0), 26.0);
                float3 flashTint = float3(0.84, 0.93, 1.0);

                float flashAmp = flash * proximity * effIntensity;
                dropRgb += flashTint * ((boltRim * 0.68 + boltSpec * 0.52) * flashAmp * dropMask);
                dropRgb += flashTint * (trailMask * (1.0 - dropMask) * 0.18 * flashAmp);
            }

            float3 finalRgb = mix(gradedBaseRgb, clamp(dropRgb, 0.0, baseAlpha), wetCoverage);
            return half4(half3(finalRgb), baseSample.a);
        }
    """

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun createRuntimeShader(): RuntimeShader = RuntimeShader(AGSL_SOURCE)
}

/**
 * Shared, draw-phase-only animation clock synchronizing the AGSL glass-pane rain shader with
 * the behind-glass [StormLightningEngine] so both read from ONE single pause-safe frame loop
 * without triggering per-frame Compose recompositions.
 */
class GlassPaneWeatherClockState internal constructor() {
    val elapsedSecState = mutableFloatStateOf(0f)
    val frameTickState = mutableIntStateOf(0)
    val dropletFlashState = mutableFloatStateOf(0f)
    val lightningOriginXState = mutableFloatStateOf(0.5f)
    val lightningOriginYState = mutableFloatStateOf(0.10f)
    val lightningEngine = StormLightningEngine()
}

/**
 * Battery-safe animation clock for glass-pane rain + behind-glass storm lightning.
 *
 * Automatically pauses all rain & storm/lightning timers whenever:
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

    var isScreenInteractive by remember(context) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        mutableStateOf(pm?.isInteractive != false)
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> isScreenInteractive = false
                    Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> isScreenInteractive = true
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED,
            )
        }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    LaunchedEffect(stormIntensity <= 0.001f) {
        if (stormIntensity <= 0.001f) {
            state.lightningEngine.clearActiveStrike()
            state.dropletFlashState.floatValue = 0f
            state.frameTickState.intValue += 1
        }
    }

    LaunchedEffect(lifecycleOwner, isPlaying, isScreenInteractive) {
        if (!isPlaying || !isScreenInteractive) return@LaunchedEffect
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
                            state.dropletFlashState.floatValue = sample.dropletFlashIntensity
                            state.lightningOriginXState.floatValue = sample.originXNorm
                            state.lightningOriginYState.floatValue = sample.originYNorm
                        } else if (state.dropletFlashState.floatValue > 0f) {
                            state.lightningEngine.clearActiveStrike()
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
 * Renders the behind-glass branching lightning bolts and soft ambient sky flash inside the
 * wallpaper backdrop container BEFORE [Modifier.glassPaneRainEffect] refracts the glass layer.
 */
@Composable
fun StormLightningBehindGlassCanvas(
    clockState: GlassPaneWeatherClockState,
    stormIntensity: Float,
    modifier: Modifier = Modifier,
) {
    if (stormIntensity <= 0.001f) return
    Canvas(modifier = modifier) {
        // Read frame tick strictly in the draw phase so updates never trigger recomposition.
        clockState.frameTickState.intValue
        if (size.width <= 1f || size.height <= 1f) return@Canvas
        drawIntoCanvas { canvas ->
            clockState.lightningEngine.drawBehindGlass(
                canvas = canvas.nativeCanvas,
                width = size.width,
                height = size.height,
            )
        }
    }
}

/**
 * Applies the Android 13+ AGSL [RuntimeShader] glass-pane rain / storm [RenderEffect] strictly
 * to the wallpaper background layer this modifier is attached to, driven by a shared
 * [GlassPaneWeatherClockState] so behind-glass lightning and raindrop illumination stay in lockstep.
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

    /**
     * Renders [drawBackdrop] (wallpaper + behind-glass lightning) through the AGSL glass-pane rain
     * [RenderEffect] onto [targetCanvas] when running on API 33+ with a hardware-accelerated canvas.
     *
     * @return `true` if the AGSL shader pass rendered; `false` if the caller should run the fallback.
     */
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
        lightningOriginX: Float = 0.5f,
        lightningOriginY: Float = 0.10f,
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
 * Lightweight, luminance-adaptive fallback glass-pane rain / storm renderer used ONLY when AGSL
 * [RuntimeShader] / [RenderEffect] is unavailable (Android 7–12 / API 24–32, software bitmap
 * exports, or pure system wallpaper without a Compose backdrop buffer).
 *
 * Parameterized with [storminess], [lightningFlash], and `(lightningOriginX, lightningOriginY)` so
 * fallback Storm matches the AGSL aesthetic (heavier droplet density, faster sliding trails,
 * livelier wind wobble, darker `topLuminance`-scaled ambient tint, and flash-lit droplet rims)
 * with zero legacy falling rain streaks and zero opaque gray bubbles.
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
    }
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val beadGradient = RadialGradient(
        0f,
        0f,
        1f,
        intArrayOf(
            0x20FFFFFF,
            0x14DCE9F8,
            0x36EAF4FF,
            0x00DCE9F8,
        ),
        floatArrayOf(0f, 0.58f, 0.88f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val shaderMatrix = android.graphics.Matrix()

    private val beads: List<BeadSpec> = buildList {
        // Indices 0..37: base rain (28 static + 10 sliding)
        // Indices 38..61: extra storm droplets (14 static + 10 fast sliding)
        for (i in 0 until 62) {
            val stormOnly = i >= 38
            val isSliding = if (!stormOnly) i >= 28 else i >= 52
            val h1 = hash01(i * 1973 + 17)
            val h2 = hash01(i * 4211 + 83)
            val h3 = hash01(i * 6827 + 41)
            val h4 = hash01(i * 9137 + 19)
            add(
                BeadSpec(
                    xNorm = 0.04f + 0.92f * h1,
                    yNorm = if (isSliding) 0.03f + 0.44f * h2 else 0.04f + 0.92f * h2,
                    radiusFraction = if (isSliding) {
                        0.0085f + 0.0046f * h3
                    } else {
                        0.0032f + 0.0045f * h3
                    },
                    cycleSec = if (isSliding) 11f + 9f * h4 else 16f + 12f * h4,
                    phase = h1 * 0.7f + h4 * 0.3f,
                    isSliding = isSliding,
                    slideSpanNorm = if (isSliding) 0.26f + 0.30f * h3 else 0f,
                    wobblePhase = h2 * (2f * PI.toFloat()),
                    stormOnly = stormOnly,
                ),
            )
        }
    }

    /**
     * Draws an optional darker stormy ambient wash (for fallback paths without the AGSL shader)
     * strictly behind the branching lightning & glass droplets.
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
        val lumaScale = lerp(0.30f, 1.0f, smoothstep(0.06f, 0.82f, safeTop))
        val flashRelief = 1f - lightningFlash.coerceIn(0f, 1f) * 0.40f
        val topWashAlpha = (safeAlpha * lumaScale * flashRelief * 0.42f * 255f).roundToInt().coerceIn(0, 255)
        val bottomWashAlpha = (safeAlpha * lumaScale * flashRelief * 0.22f * 255f).roundToInt().coerceIn(0, 255)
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
        lightningOriginX: Float = 0.5f,
        lightningOriginY: Float = 0.10f,
    ) {
        val masterAlpha = alpha.coerceIn(0f, 1f)
        if (masterAlpha <= 0.001f || width <= 1f || height <= 1f) return

        val storm = storminess.coerceIn(0f, 1f)
        val flash = lightningFlash.coerceIn(0f, 1f)
        val minDim = min(width, height)
        val safeTop = if (topLuminance.isFinite()) topLuminance.coerceIn(0f, 1f) else TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
        val safeOverall = if (overallBrightness.isFinite()) overallBrightness.coerceIn(0f, 1f) else safeTop
        val speedMult = lerp(1f, 1.82f, storm)
        val wobbleMult = lerp(1f, 1.55f, storm)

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
                0.76f + 0.24f * sin(p * 2f * PI.toFloat())
            }
            if (envAlpha <= 0.01f) continue

            val slideT = if (b.isSliding) {
                val rawS = smoothstep(0.05f, 0.90f, p)
                val slip = rawS + 0.032f * sin(rawS * 6f * PI.toFloat() + b.wobblePhase) * rawS * (1f - rawS)
                slip.coerceIn(0f, 1f)
            } else {
                0f
            }

            val baseX = b.xNorm * width
            val baseY = b.yNorm * height
            val slideDy = slideT * b.slideSpanNorm * height
            val windSlantDx = if (b.isSliding && storm > 0.01f) {
                slideDy * (0.065f + 0.025f * sin(elapsedSec * 1.15f)) * storm
            } else {
                0f
            }
            val wobbleDx = if (b.isSliding) {
                sin(slideT * 5.2f * PI.toFloat() + b.wobblePhase) * minDim * 0.0085f * wobbleMult + windSlantDx
            } else {
                0f
            }
            val cx = baseX + wobbleDx
            val cy = baseY + slideDy
            val r = max(1.4f, minDim * b.radiusFraction)
            val yNorm = (cy / height).coerceIn(0f, 1f)
            val xNorm = (cx / width).coerceIn(0f, 1f)
            val localEnv = lerp(safeTop, safeOverall, smoothstep(0.16f, 0.64f, yNorm))

            val boltProx = if (flash > 0.002f) {
                val dx = lightningOriginX - xNorm
                val dy = lightningOriginY - yNorm
                lerp(0.45f, 1.0f, exp(-sqrt(dx * dx + dy * dy) * 1.35f))
            } else {
                0f
            }
            val flashBoost = flash * boltProx
            val specScale = (lerp(0.32f, 0.72f, smoothstep(0.06f, 0.78f, localEnv)) + flashBoost * 0.65f)
                .coerceAtMost(1.25f)
            val shadowScale = lerp(0.14f, 0.24f, smoothstep(0.08f, 0.75f, localEnv))
            val dropAlpha = envAlpha * masterAlpha * beadStormAlpha

            // Faint fading wet trail behind sliding drops.
            if (b.isSliding && slideDy > r * 1.8f) {
                val trailLen = min(slideDy, height * lerp(0.14f, 0.19f, storm))
                val steps = 4
                for (s in 0 until steps) {
                    val f0 = s / steps.toFloat()
                    val f1 = (s + 1) / steps.toFloat()
                    val y0 = cy - r * 0.7f - trailLen * f0
                    val y1 = cy - r * 0.7f - trailLen * f1
                    val x0 = cx - sin(f0 * 2.4f + b.wobblePhase) * r * 0.28f - trailLen * f0 * 0.05f * storm
                    val x1 = cx - sin(f1 * 2.4f + b.wobblePhase) * r * 0.28f - trailLen * f1 * 0.05f * storm
                    val segFade = exp(-f0 * lerp(2.6f, 2.0f, storm))
                    trailPaint.color = AndroidColor.argb(
                        (dropAlpha * (specScale * 0.20f + flashBoost * 0.18f) * segFade * 255f)
                            .roundToInt()
                            .coerceIn(0, 255),
                        220,
                        236,
                        252,
                    )
                    trailPaint.strokeWidth = max(0.9f, r * (0.36f - 0.16f * f0))
                    canvas.drawLine(x0, y0, x1, y1, trailPaint)
                }
            }

            val rx = r * (if (b.isSliding) 0.94f else 1.0f)
            val ry = r * (if (b.isSliding) lerp(1.24f, 1.34f, storm) else 1.06f)

            // Subtle underside contact shadow.
            fillPaint.shader = null
            fillPaint.color = AndroidColor.argb(
                (dropAlpha * shadowScale * 255f).roundToInt().coerceIn(0, 255),
                8,
                14,
                24,
            )
            canvas.drawOval(
                cx - rx * 0.96f,
                cy - ry * 0.72f + ry * 0.24f,
                cx + rx * 0.96f,
                cy + ry * 1.12f + ry * 0.16f,
                fillPaint,
            )

            // Translucent glass meniscus body.
            shaderMatrix.reset()
            shaderMatrix.setScale(rx, ry)
            shaderMatrix.postTranslate(cx, cy)
            beadGradient.setLocalMatrix(shaderMatrix)
            fillPaint.shader = beadGradient
            fillPaint.alpha = (dropAlpha * lerp(0.55f, 0.95f, specScale.coerceAtMost(1f)) * 255f)
                .roundToInt()
                .coerceIn(0, 255)
            canvas.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, fillPaint)
            fillPaint.shader = null

            // Delicate bright lower caustic rim (flares cleanly during lightning flashes).
            rimPaint.color = AndroidColor.argb(
                (dropAlpha * (specScale * 0.42f + flashBoost * 0.45f) * 255f).roundToInt().coerceIn(0, 255),
                235,
                245,
                255,
            )
            rimPaint.strokeWidth = max(0.8f, r * 0.16f)
            canvas.drawArc(
                cx - rx * 0.82f,
                cy - ry * 0.82f,
                cx + rx * 0.82f,
                cy + ry * 0.82f,
                28f,
                124f,
                false,
                rimPaint,
            )

            // Crisp upper-left specular glint.
            fillPaint.color = AndroidColor.argb(
                (dropAlpha * min(1f, specScale * 0.88f + flashBoost * 0.35f) * 255f)
                    .roundToInt()
                    .coerceIn(0, 255),
                255,
                255,
                255,
            )
            val glintR = max(0.75f, min(rx, ry) * 0.23f)
            canvas.drawCircle(cx - rx * 0.30f, cy - ry * 0.30f, glintR, fillPaint)
        }
    }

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
