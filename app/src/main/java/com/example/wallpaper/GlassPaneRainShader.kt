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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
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

/**
 * Android 13+ (API 33+) AGSL [RuntimeShader] glass-pane rain effect applied via
 * [RenderEffect.createRuntimeShaderEffect] strictly to the wallpaper background layer.
 *
 * Features two cohesive optical layers:
 * 1. Static & micro beading droplets resting across the glass with subtle 3D refraction and specular glints.
 * 2. Slow gravity-sliding teardrops with organic glass-anchored wobble and gradually fading wet trails
 *    containing tiny residual micro-beads.
 *
 * Adapts specular highlights, caustic glow, and contact shadows to [topLuminance],
 * [overallBrightness], and local sampled pixel brightness so dark night scenes and bright daytime
 * wallpapers both look natural.
 */
object GlassPaneRainShader {

    /** Returns true when Android 13+ AGSL [RuntimeShader] + [RenderEffect] is supported. */
    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    /**
     * AGSL shader source for realistic 3D-refracting glass-pane rain droplets over [content].
     */
    const val AGSL_SOURCE: String = """
        uniform shader content;
        uniform float2 resolution;
        uniform float time;
        uniform float intensity;
        uniform float topLuminance;
        uniform float overallBrightness;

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

        // Glass-anchored organic horizontal wobble path for a sliding droplet cell.
        float wobblePathX(float localY, float2 cellSeed) {
            float baseX = (cellSeed.x - 0.5) * 0.34;
            float phaseY = localY + 0.5;
            float w1 = sin(phaseY * 7.22566 + cellSeed.y * 6.2831853) * 0.13;
            float w2 = sin(phaseY * 16.33628 + cellSeed.x * 11.31) * 0.042;
            return baseX + w1 + w2;
        }

        // Layer 2: Slow gravity-sliding teardrops with stick-slip motion, fading wet trail,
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
            float occupancy
        ) {
            float2 st = uv * gridSize + phaseShift;
            float2 cell = floor(st);
            float2 local = fract(st) - 0.5;

            float2 cellSeed = hash22(cell + float2(seedOffset, seedOffset * 1.91));
            float activeRand = hash12(cell * 1.71 + float2(seedOffset * 3.17, 4.93));
            if (activeRand > occupancy) {
                return float4(0.0);
            }

            // Slow, realistic downward gravity pace with staggered cell cycles.
            float speed = (0.048 + cellSeed.y * 0.036) * speedScale;
            float p = fract(t * speed + cellSeed.x * 9.73 + cellSeed.y * 4.17);
            float appear = smoothstep(0.0, 0.09, p) * (1.0 - smoothstep(0.84, 1.0, p));
            if (appear <= 0.001) {
                return float4(0.0);
            }

            // Stick-slip hesitation + smooth gravity glide downward (increasing Y in screen coords).
            float rawSlide = smoothstep(0.04, 0.92, p);
            float hesitation = sin(rawSlide * 18.849555 + cellSeed.y * 6.2831853)
                * 0.036 * rawSlide * (1.0 - rawSlide);
            float slip = clamp(rawSlide + hesitation, 0.0, 1.0);
            float dropY = mix(-0.41, 0.41, slip);
            float dropX = wobblePathX(dropY, cellSeed);

            // Convert cell-space delta into aspect-true glass units so teardrops stay round/organic.
            float2 deltaIso = float2((local.x - dropX) / gridSize.x, (local.y - dropY) / gridSize.y);
            float dropR = baseRadius * (0.82 + 0.34 * fract(cellSeed.x * 5.17 + cellSeed.y * 2.93));

            // Teardrop silhouette: slightly tapered upper crown, heavier rounded bottom belly.
            float yRel = clamp(deltaIso.y / max(dropR, 0.001), -1.5, 1.5);
            float widthTaper = mix(0.76, 1.09, smoothstep(-1.05, 0.65, yRel));
            float2 shaped = float2(deltaIso.x / widthTaper, deltaIso.y * 0.78);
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
                float trackX = wobblePathX(local.y, cellSeed);
                float dxTrackIso = (local.x - trackX) / gridSize.x;

                float startFade = smoothstep(-0.43, -0.35, local.y);
                float headJoin = smoothstep(0.0, 0.022, distAbove);
                float trailDecay = exp(-distAbove * 3.6) * smoothstep(0.72, 0.0, distAbove);
                float trailHalfW = dropR * (0.24 + 0.24 * exp(-distAbove * 5.2));
                float rawTrail = smoothstep(trailHalfW, trailHalfW * 0.14, abs(dxTrackIso));

                trailMask = rawTrail * startFade * headJoin * trailDecay * appear;
                trailNormal = float2(dxTrackIso / max(trailHalfW, 0.001), 0.0) * trailMask * 0.30;

                // Tiny residual micro-beads clinging along the wet wake behind the drop.
                float slotCoord = (local.y + 0.5) * 11.0;
                float slotId = floor(slotCoord);
                float slotRnd = hash12(float2(slotId + cell.x * 13.7, cell.y * 7.3 + seedOffset));
                if (slotRnd < 0.58 && distAbove > (dropR * gridSize.y * 1.45)) {
                    float beadY = (slotId + 0.5 + (slotRnd - 0.29) * 0.45) / 11.0 - 0.5;
                    float beadX = wobblePathX(beadY, cellSeed);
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

        half4 main(float2 fragCoord) {
            half4 baseSample = content.eval(fragCoord);
            float effIntensity = clamp(intensity, 0.0, 1.0);
            if (effIntensity <= 0.001 || resolution.x <= 1.0 || resolution.y <= 1.0) {
                return baseSample;
            }

            float minDim = max(min(resolution.x, resolution.y), 1.0);
            float2 uv = fragCoord / minDim;
            float yNorm = clamp(fragCoord.y / max(resolution.y, 1.0), 0.0, 1.0);

            // 1. Static & micro beading droplets across the glass pane.
            float3 medBeads = evalStaticBeads(uv, 11.5, time, 17.3, 0.48, 0.11, 0.22);
            float3 microBeads = evalStaticBeads(uv + float2(0.37, 0.19), 23.0, time, 61.9, 0.46, 0.08, 0.18);

            float staticMask = max(medBeads.z, microBeads.z * 0.85);
            float2 staticNormal = mix(microBeads.xy * 0.62, medBeads.xy, smoothstep(0.05, 0.40, medBeads.z));

            // 2. Slow gravity-sliding drops + fading wet trails (2 staggered scales).
            float4 slideLarge = evalSlidingLayer(
                uv,
                float2(4.6, 0.92),
                float2(0.13, 0.07),
                time,
                103.5,
                0.88,
                0.0235,
                0.68
            );
            float4 slideMed = evalSlidingLayer(
                uv,
                float2(7.4, 1.32),
                float2(0.58, 0.41),
                time,
                211.7,
                1.12,
                0.0165,
                0.56
            );

            float slidingDropMask = max(slideLarge.z, slideMed.z);
            float2 slidingNormal = mix(slideMed.xy, slideLarge.xy, smoothstep(0.05, 0.45, slideLarge.z));
            float trailMask = max(slideLarge.w, slideMed.w * 0.85);

            // Sliding drops absorb/clear static beads directly underneath their path.
            float clearFactor = clamp(slidingDropMask + trailMask * 0.72, 0.0, 1.0);
            float effectiveStatic = staticMask * (1.0 - clearFactor);

            float dropMask = max(slidingDropMask, effectiveStatic);
            float2 normal2D = mix(staticNormal, slidingNormal, smoothstep(0.02, 0.35, slidingDropMask));
            if (dropMask <= 0.001 && trailMask > 0.001) {
                normal2D = mix(slideMed.xy, slideLarge.xy, smoothstep(0.05, 0.45, slideLarge.w));
            }

            float wetCoverage = clamp(max(dropMask, trailMask * 0.65) * effIntensity, 0.0, 1.0);
            if (wetCoverage <= 0.001) {
                return baseSample;
            }

            // 3. 3D optical refraction of the underlying wallpaper pixels inside each droplet & trail.
            // Convex water droplets act as tiny converging lenses, inverting/magnifying the background.
            float refractScalePx = minDim * 0.044 * effIntensity;
            float2 sampleCoord = fragCoord - normal2D * refractScalePx;
            sampleCoord = clamp(sampleCoord, float2(0.5), resolution - float2(0.5));
            half4 refracted = content.eval(sampleCoord);

            // Subtle chromatic cool-glass micro-offset on larger drops for authentic wet optics.
            float2 caOffset = normal2D * (minDim * 0.0022 * effIntensity * slidingDropMask);
            half blueShift = content.eval(clamp(sampleCoord - caOffset, float2(0.5), resolution - float2(0.5))).b;
            float3 dropRgb = float3(
                float(refracted.r),
                float(refracted.g),
                mix(float(refracted.b), float(blueShift), 0.40)
            );

            // 4. Wallpaper-luminance adaptive lighting (respects topLuminance, overallBrightness & local pixel luma).
            float localLuma = dot(float3(baseSample.rgb), float3(0.2126, 0.7152, 0.0722));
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

            float baseAlpha = float(baseSample.a);
            float3 finalRgb = mix(float3(baseSample.rgb), clamp(dropRgb, 0.0, baseAlpha), wetCoverage);
            return half4(half3(finalRgb), baseSample.a);
        }
    """

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun createRuntimeShader(): RuntimeShader = RuntimeShader(AGSL_SOURCE)
}

/**
 * Battery-safe animation clock for the glass-pane rain effect.
 *
 * Automatically pauses whenever:
 * - [isPlaying] is `false` (e.g., app drawer or settings sheet open, or Rain inactive),
 * - the host [Lifecycle] drops below [Lifecycle.State.STARTED] (home screen not actively visible), or
 * - the device screen turns off (`ACTION_SCREEN_OFF` / `!PowerManager.isInteractive`).
 */
@Composable
fun rememberGlassPaneRainTime(isPlaying: Boolean): State<Float> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val elapsedSec = remember { mutableFloatStateOf(0f) }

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

    LaunchedEffect(lifecycleOwner, isPlaying, isScreenInteractive) {
        if (!isPlaying || !isScreenInteractive) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val dtSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                        elapsedSec.floatValue += dtSec
                    }
                    lastNanos = frameNanos
                }
            }
        }
    }

    return elapsedSec
}

/**
 * Applies the Android 13+ AGSL [RuntimeShader] glass-pane rain [RenderEffect] strictly to the
 * wallpaper background layer this modifier is attached to.
 *
 * Reads the animation ticker inside [graphicsLayer] (draw/layer phase only) so per-frame updates
 * never trigger Compose recomposition. Safely becomes a no-op when API < 33 or [intensity] <= 0.001f.
 */
fun Modifier.glassPaneRainEffect(
    intensity: Float,
    isPlaying: Boolean,
    topLuminance: Float,
    overallBrightness: Float,
): Modifier = composed {
    val clampedIntensity = intensity.coerceIn(0f, 1f)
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

    val timeState = rememberGlassPaneRainTime(isPlaying = isPlaying && active)
    val safeTopLuma = if (topLuminance.isFinite()) topLuminance.coerceIn(0f, 1f) else TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
    val safeOverallLuma = if (overallBrightness.isFinite()) overallBrightness.coerceIn(0f, 1f) else safeTopLuma

    this.graphicsLayer {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            size.width > 1f &&
            size.height > 1f &&
            clampedIntensity > 0.001f
        ) {
            runtimeShader.setFloatUniform("resolution", size.width, size.height)
            runtimeShader.setFloatUniform("time", timeState.value)
            runtimeShader.setFloatUniform("intensity", clampedIntensity)
            runtimeShader.setFloatUniform("topLuminance", safeTopLuma)
            runtimeShader.setFloatUniform("overallBrightness", safeOverallLuma)
            renderEffect = RenderEffect
                .createRuntimeShaderEffect(runtimeShader, "content")
                .asComposeRenderEffect()
        } else {
            renderEffect = null
        }
    }
}

/**
 * Native hardware-Canvas [RenderNode] wrapper applying the exact same AGSL [RuntimeShader]
 * glass-pane rain [RenderEffect] inside [com.example.service.VeilWallpaperService] /
 * [SeasonalWallpaperEngine] on Android 13+ (API 33+).
 *
 * Gracefully falls back (returns `false`) on API < 33 or software canvases.
 */
class NativeGlassPaneRainPass {

    private var runtimeShader: RuntimeShader? = null
    private var renderNode: RenderNode? = null
    private var shaderInitFailed = false

    /**
     * Renders [drawBackdrop] through the AGSL glass-pane rain [RenderEffect] onto [targetCanvas]
     * when running on API 33+ with a hardware-accelerated canvas.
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

            shader.setFloatUniform("resolution", widthPx.toFloat(), heightPx.toFloat())
            shader.setFloatUniform("time", elapsedSec)
            shader.setFloatUniform("intensity", clampedIntensity)
            shader.setFloatUniform("topLuminance", safeTop)
            shader.setFloatUniform("overallBrightness", safeOverall)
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
 * Lightweight, luminance-adaptive fallback glass-pane rain renderer used ONLY when AGSL
 * [RuntimeShader] / [RenderEffect] is unavailable (Android 7–12 / API 24–32, software bitmap
 * exports, or pure system wallpaper without a Compose backdrop buffer).
 *
 * Uses subtle translucent specular beading and slow sliding droplets with soft fading wet trails
 * (zero legacy falling rain streaks and zero opaque gray bubbles).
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
        // 28 static/micro resting beads + 10 slow gravity-sliding drops
        for (i in 0 until 38) {
            val isSliding = i >= 28
            val h1 = hash01(i * 1973 + 17)
            val h2 = hash01(i * 4211 + 83)
            val h3 = hash01(i * 6827 + 41)
            val h4 = hash01(i * 9137 + 19)
            add(
                BeadSpec(
                    xNorm = 0.05f + 0.90f * h1,
                    yNorm = if (isSliding) 0.04f + 0.42f * h2 else 0.04f + 0.92f * h2,
                    radiusFraction = if (isSliding) {
                        0.0085f + 0.0045f * h3
                    } else {
                        0.0032f + 0.0044f * h3
                    },
                    cycleSec = if (isSliding) 11f + 9f * h4 else 16f + 12f * h4,
                    phase = h1 * 0.7f + h4 * 0.3f,
                    isSliding = isSliding,
                    slideSpanNorm = if (isSliding) 0.24f + 0.28f * h3 else 0f,
                    wobblePhase = h2 * (2f * PI.toFloat()),
                ),
            )
        }
    }

    fun drawOnNativeCanvas(
        canvas: Canvas,
        width: Float,
        height: Float,
        elapsedSec: Float,
        alpha: Float,
        topLuminance: Float,
        overallBrightness: Float,
    ) {
        val masterAlpha = alpha.coerceIn(0f, 1f)
        if (masterAlpha <= 0.001f || width <= 1f || height <= 1f) return

        val minDim = min(width, height)
        val safeTop = if (topLuminance.isFinite()) topLuminance.coerceIn(0f, 1f) else TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
        val safeOverall = if (overallBrightness.isFinite()) overallBrightness.coerceIn(0f, 1f) else safeTop

        for (i in beads.indices) {
            val b = beads[i]
            val rawCycle = b.phase + elapsedSec / b.cycleSec
            val p = rawCycle - floor(rawCycle.toDouble()).toFloat()

            val envAlpha = if (b.isSliding) {
                when {
                    p < 0.10f -> smoothstep(0f, 0.10f, p)
                    p > 0.85f -> 1f - smoothstep(0.85f, 1f, p)
                    else -> 1f
                }
            } else {
                0.76f + 0.24f * sin(p * 2f * PI.toFloat())
            }
            if (envAlpha <= 0.01f) continue

            val slideT = if (b.isSliding) {
                val rawS = smoothstep(0.05f, 0.90f, p)
                val slip = rawS + 0.028f * sin(rawS * 6f * PI.toFloat() + b.wobblePhase) * rawS * (1f - rawS)
                slip.coerceIn(0f, 1f)
            } else {
                0f
            }

            val baseX = b.xNorm * width
            val baseY = b.yNorm * height
            val slideDy = slideT * b.slideSpanNorm * height
            val wobbleDx = if (b.isSliding) {
                sin(slideT * 4.5f * PI.toFloat() + b.wobblePhase) * minDim * 0.008f
            } else {
                0f
            }
            val cx = baseX + wobbleDx
            val cy = baseY + slideDy
            val r = max(1.4f, minDim * b.radiusFraction)
            val yNorm = (cy / height).coerceIn(0f, 1f)
            val localEnv = lerp(safeTop, safeOverall, smoothstep(0.16f, 0.64f, yNorm))
            val specScale = lerp(0.32f, 0.72f, smoothstep(0.06f, 0.78f, localEnv))
            val shadowScale = lerp(0.14f, 0.24f, smoothstep(0.08f, 0.75f, localEnv))
            val dropAlpha = envAlpha * masterAlpha

            // Faint fading wet trail behind sliding drops.
            if (b.isSliding && slideDy > r * 1.8f) {
                val trailLen = min(slideDy, height * 0.14f)
                val steps = 4
                for (s in 0 until steps) {
                    val f0 = s / steps.toFloat()
                    val f1 = (s + 1) / steps.toFloat()
                    val y0 = cy - r * 0.7f - trailLen * f0
                    val y1 = cy - r * 0.7f - trailLen * f1
                    val x0 = cx - sin(f0 * 2.4f + b.wobblePhase) * r * 0.25f
                    val x1 = cx - sin(f1 * 2.4f + b.wobblePhase) * r * 0.25f
                    val segFade = exp(-f0 * 2.6f)
                    trailPaint.color = AndroidColor.argb(
                        (dropAlpha * specScale * 0.20f * segFade * 255f).roundToInt().coerceIn(0, 255),
                        220,
                        236,
                        252,
                    )
                    trailPaint.strokeWidth = max(0.9f, r * (0.36f - 0.16f * f0))
                    canvas.drawLine(x0, y0, x1, y1, trailPaint)
                }
            }

            val rx = r * (if (b.isSliding) 0.94f else 1.0f)
            val ry = r * (if (b.isSliding) 1.24f else 1.06f)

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
            fillPaint.alpha = (dropAlpha * lerp(0.55f, 0.95f, specScale) * 255f).roundToInt().coerceIn(0, 255)
            canvas.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, fillPaint)
            fillPaint.shader = null

            // Delicate bright lower caustic rim.
            rimPaint.color = AndroidColor.argb(
                (dropAlpha * specScale * 0.42f * 255f).roundToInt().coerceIn(0, 255),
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
                (dropAlpha * specScale * 0.88f * 255f).roundToInt().coerceIn(0, 255),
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
