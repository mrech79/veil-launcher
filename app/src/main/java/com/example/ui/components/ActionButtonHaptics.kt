package com.example.ui.components

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Computed tactile impulse parameters for a single throttled charging-up drag tick.
 */
data class ChargeHapticSample(
    val charge: Float,
    val amplitude: Int,
    val primitiveScale: Float,
    val durationMs: Long,
    val cadenceMs: Long,
)

/**
 * Hardware abstraction for 5-Way Action Button haptic impulses.
 */
interface ActionButtonHapticPerformer {
    val supportsAmplitudeControl: Boolean
    fun performChargePulse(sample: ChargeHapticSample)
    fun performArmDetent()
    fun performReleaseSnap(charged: Boolean)
    fun cancel()
}

/**
 * Pure, deterministic state machine that translates continuous drag/scroll movement on the
 * 5-Way Action Button bubble into smoothly ramping charging-up intensity and cadence,
 * throttling emissions so rapid touch events never stutter the UI thread.
 */
class ActionButtonChargeTracker {
    private var lastSampleTimeMs: Long = 0L
    private var lastPulseTimeMs: Long = 0L
    private var accumulatedStepPx: Float = 0f
    private var smoothedSpeedPxPerSec: Float = 0f
    private var peakCharge: Float = 0f

    val hasBuiltCharge: Boolean
        get() = peakCharge >= CHARGED_RELEASE_THRESHOLD

    fun reset() {
        lastSampleTimeMs = 0L
        lastPulseTimeMs = 0L
        accumulatedStepPx = 0f
        smoothedSpeedPxPerSec = 0f
        peakCharge = 0f
    }

    fun onDragMove(
        displacementPx: Float,
        stepDeltaPx: Float,
        fullChargeDistancePx: Float,
        density: Float,
        supportsAmplitudeControl: Boolean,
        nowMs: Long,
    ): ChargeHapticSample? {
        if (stepDeltaPx <= 0f) return null

        val safeDensity = density.coerceAtLeast(0.75f)
        val safeFullChargePx = fullChargeDistancePx.coerceAtLeast(24f * safeDensity)
        accumulatedStepPx += stepDeltaPx

        val dtMs = if (lastSampleTimeMs > 0L && nowMs > lastSampleTimeMs) {
            (nowMs - lastSampleTimeMs).coerceIn(4L, 250L)
        } else {
            16L
        }
        lastSampleTimeMs = nowMs

        val instantSpeedPxPerSec = (stepDeltaPx * 1000f) / dtMs.toFloat()
        smoothedSpeedPxPerSec = if (smoothedSpeedPxPerSec <= 0f) {
            instantSpeedPxPerSec
        } else {
            smoothedSpeedPxPerSec * 0.62f + instantSpeedPxPerSec * 0.38f
        }

        val distanceRatio = (displacementPx.coerceAtLeast(0f) / safeFullChargePx).coerceIn(0f, 1f)
        val fullChargeSpeedPxPerSec = FULL_CHARGE_SPEED_DP_PER_SEC * safeDensity
        val speedRatio = (smoothedSpeedPxPerSec / fullChargeSpeedPxPerSec).coerceIn(0f, 1f)

        val blended = (distanceRatio * DISTANCE_WEIGHT + speedRatio * SPEED_WEIGHT).coerceIn(0f, 1f)
        val charge = blended.pow(CHARGE_CURVE_EXPONENT).coerceIn(0f, 1f)

        val minStepPx = (
            if (supportsAmplitudeControl) MIN_STEP_AMPLITUDE_DP else MIN_STEP_FALLBACK_DP
            ) * safeDensity
        if (accumulatedStepPx < minStepPx) return null

        val cadenceMs = if (supportsAmplitudeControl) {
            lerpFloat(MAX_CADENCE_AMPLITUDE_MS, MIN_CADENCE_AMPLITUDE_MS, charge).roundToLong()
        } else {
            lerpFloat(MAX_CADENCE_FALLBACK_MS, MIN_CADENCE_FALLBACK_MS, charge).roundToLong()
        }

        val elapsedSincePulse = if (lastPulseTimeMs == 0L) Long.MAX_VALUE else (nowMs - lastPulseTimeMs)
        if (elapsedSincePulse < cadenceMs) return null

        lastPulseTimeMs = nowMs
        accumulatedStepPx = 0f
        if (charge > peakCharge) {
            peakCharge = charge
        }

        val amplitude = if (supportsAmplitudeControl) {
            lerpFloat(MIN_AMPLITUDE, MAX_AMPLITUDE, charge).roundToInt().coerceIn(1, 255)
        } else {
            VibrationEffect.DEFAULT_AMPLITUDE
        }
        val primitiveScale = if (supportsAmplitudeControl) {
            lerpFloat(MIN_PRIMITIVE_SCALE, MAX_PRIMITIVE_SCALE, charge).coerceIn(0.08f, 1f)
        } else {
            0f
        }
        val durationMs = if (supportsAmplitudeControl) {
            lerpFloat(MIN_DURATION_AMPLITUDE_MS, MAX_DURATION_AMPLITUDE_MS, charge).roundToLong()
        } else {
            lerpFloat(MIN_DURATION_FALLBACK_MS, MAX_DURATION_FALLBACK_MS, charge).roundToLong()
        }

        return ChargeHapticSample(
            charge = charge,
            amplitude = amplitude,
            primitiveScale = primitiveScale,
            durationMs = durationMs,
            cadenceMs = cadenceMs,
        )
    }

    companion object {
        private const val DISTANCE_WEIGHT = 0.72f
        private const val SPEED_WEIGHT = 0.28f
        private const val CHARGE_CURVE_EXPONENT = 1.15f
        private const val FULL_CHARGE_SPEED_DP_PER_SEC = 950f
        private const val CHARGED_RELEASE_THRESHOLD = 0.16f

        private const val MIN_STEP_AMPLITUDE_DP = 2.5f
        private const val MIN_STEP_FALLBACK_DP = 4.5f

        private const val MAX_CADENCE_AMPLITUDE_MS = 58f
        private const val MIN_CADENCE_AMPLITUDE_MS = 24f

        private const val MAX_CADENCE_FALLBACK_MS = 96f
        private const val MIN_CADENCE_FALLBACK_MS = 48f

        private const val MIN_AMPLITUDE = 24f
        private const val MAX_AMPLITUDE = 185f

        private const val MIN_PRIMITIVE_SCALE = 0.14f
        private const val MAX_PRIMITIVE_SCALE = 0.84f

        private const val MIN_DURATION_AMPLITUDE_MS = 7f
        private const val MAX_DURATION_AMPLITUDE_MS = 14f

        private const val MIN_DURATION_FALLBACK_MS = 8f
        private const val MAX_DURATION_FALLBACK_MS = 15f

        private fun lerpFloat(start: Float, end: Float, fraction: Float): Float {
            return start + (end - start) * fraction.coerceIn(0f, 1f)
        }
    }
}

/**
 * Android Vibrator-backed implementation with cached capability queries, LRA primitive support
 * on API 30+, amplitude-modulated one-shots on API 26+, and clean cadence/duration fallback
 * on devices without amplitude control.
 */
class AndroidActionButtonHapticPerformer(
    context: Context,
) : ActionButtonHapticPerformer {
    private val vibrator: Vibrator? = resolveVibrator(context)
    private val hasVibrator: Boolean = runCatching { vibrator?.hasVibrator() == true }.getOrDefault(false)
    private val hasHardwareAmplitudeControl: Boolean = if (hasVibrator && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        runCatching { vibrator?.hasAmplitudeControl() == true }.getOrDefault(false)
    } else {
        false
    }
    private val supportsLowTickPrimitive: Boolean = if (hasVibrator && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching {
            vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK) == true
        }.getOrDefault(false)
    } else {
        false
    }
    private val supportsTickPrimitive: Boolean = if (hasVibrator && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        runCatching {
            vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK) == true
        }.getOrDefault(false)
    } else {
        false
    }
    private val supportsClickPrimitive: Boolean = if (hasVibrator && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        runCatching {
            vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK) == true
        }.getOrDefault(false)
    } else {
        false
    }

    override val supportsAmplitudeControl: Boolean =
        hasHardwareAmplitudeControl || supportsLowTickPrimitive || supportsTickPrimitive

    override fun performChargePulse(sample: ChargeHapticSample) {
        val v = vibrator ?: return
        if (!hasVibrator) return
        runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supportsLowTickPrimitive -> {
                    val effect = VibrationEffect.startComposition()
                        .addPrimitive(
                            VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                            sample.primitiveScale.coerceIn(0.08f, 1f),
                        )
                        .compose()
                    v.vibrate(effect)
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsTickPrimitive -> {
                    val effect = VibrationEffect.startComposition()
                        .addPrimitive(
                            VibrationEffect.Composition.PRIMITIVE_TICK,
                            (sample.primitiveScale * 0.85f).coerceIn(0.08f, 0.90f),
                        )
                        .compose()
                    v.vibrate(effect)
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasHardwareAmplitudeControl -> {
                    v.vibrate(
                        VibrationEffect.createOneShot(
                            sample.durationMs.coerceAtLeast(1L),
                            sample.amplitude.coerceIn(1, 255),
                        ),
                    )
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                    v.vibrate(
                        VibrationEffect.createOneShot(
                            sample.durationMs.coerceAtLeast(1L),
                            VibrationEffect.DEFAULT_AMPLITUDE,
                        ),
                    )
                }

                else -> {
                    @Suppress("DEPRECATION")
                    v.vibrate(sample.durationMs.coerceAtLeast(1L))
                }
            }
        }
    }

    override fun performArmDetent() {
        val v = vibrator ?: return
        if (!hasVibrator) return
        runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsTickPrimitive -> {
                    val effect = VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.62f)
                        .compose()
                    v.vibrate(effect)
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                    v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasHardwareAmplitudeControl -> {
                    v.vibrate(VibrationEffect.createOneShot(12L, 128))
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                    v.vibrate(VibrationEffect.createOneShot(12L, VibrationEffect.DEFAULT_AMPLITUDE))
                }

                else -> {
                    @Suppress("DEPRECATION")
                    v.vibrate(12L)
                }
            }
        }
    }

    override fun performReleaseSnap(charged: Boolean) {
        val v = vibrator ?: return
        if (!hasVibrator) return
        runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsClickPrimitive -> {
                    val composition = VibrationEffect.startComposition()
                    if (charged && supportsTickPrimitive) {
                        composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.48f)
                        composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f, 8)
                    } else {
                        composition.addPrimitive(
                            VibrationEffect.Composition.PRIMITIVE_CLICK,
                            if (charged) 1.0f else 0.85f,
                        )
                    }
                    v.vibrate(composition.compose())
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                    v.vibrate(
                        VibrationEffect.createPredefined(
                            if (charged) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_CLICK,
                        ),
                    )
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasHardwareAmplitudeControl -> {
                    if (charged) {
                        v.vibrate(
                            VibrationEffect.createWaveform(
                                longArrayOf(0L, 10L, 9L, 20L),
                                intArrayOf(0, 145, 0, 255),
                                -1,
                            ),
                        )
                    } else {
                        v.vibrate(VibrationEffect.createOneShot(16L, 220))
                    }
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                    v.vibrate(
                        VibrationEffect.createOneShot(
                            if (charged) 24L else 16L,
                            VibrationEffect.DEFAULT_AMPLITUDE,
                        ),
                    )
                }

                else -> {
                    @Suppress("DEPRECATION")
                    v.vibrate(if (charged) 24L else 16L)
                }
            }
        }
    }

    override fun cancel() {
        val v = vibrator ?: return
        if (!hasVibrator) return
        runCatching { v.cancel() }
    }

    companion object {
        private fun resolveVibrator(context: Context): Vibrator? {
            val appContext = context.applicationContext ?: context
            return runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    manager?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
            }.getOrNull()
        }
    }
}

/**
 * Coordinates throttled charging-up drag haptics and crisp release snap/pop impulses for the
 * 5-Way Action Button bubble. Offloads Binder IPC to a single conflated background worker so
 * continuous drags never stutter the UI thread, while prioritizing release snaps over stale
 * drag pulses.
 */
class ActionButtonHapticController(
    private val performer: ActionButtonHapticPerformer,
    private val tracker: ActionButtonChargeTracker = ActionButtonChargeTracker(),
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val dispatchSynchronously: Boolean = false,
) {
    private data class ReleaseCommand(val charged: Boolean)

    private val pendingDrag = AtomicReference<ChargeHapticSample?>(null)
    private val pendingDetent = AtomicReference<Boolean?>(null)
    private val pendingRelease = AtomicReference<ReleaseCommand?>(null)
    private val wakeSignal = Channel<Unit>(Channel.CONFLATED)
    private val workerScope: CoroutineScope? = if (dispatchSynchronously) {
        null
    } else {
        CoroutineScope(SupervisorJob() + dispatcher).also { scope ->
            scope.launch {
                for (signal in wakeSignal) {
                    drainPending()
                }
            }
        }
    }

    constructor(context: Context) : this(
        performer = AndroidActionButtonHapticPerformer(context),
    )

    fun onDragMove(
        enabled: Boolean,
        displacementPx: Float,
        stepDeltaPx: Float,
        fullChargeDistancePx: Float,
        density: Float,
        nowMs: Long = SystemClock.uptimeMillis(),
    ) {
        if (!enabled) {
            tracker.reset()
            return
        }
        val sample = tracker.onDragMove(
            displacementPx = displacementPx,
            stepDeltaPx = stepDeltaPx,
            fullChargeDistancePx = fullChargeDistancePx,
            density = density,
            supportsAmplitudeControl = performer.supportsAmplitudeControl,
            nowMs = nowMs,
        ) ?: return

        if (dispatchSynchronously) {
            performer.performChargePulse(sample)
        } else {
            pendingDrag.set(sample)
            wakeSignal.trySend(Unit)
        }
    }

    fun triggerArmDetent(enabled: Boolean) {
        if (!enabled) return
        if (dispatchSynchronously) {
            performer.performArmDetent()
        } else {
            pendingDetent.set(true)
            wakeSignal.trySend(Unit)
        }
    }

    fun triggerReleaseSnap(
        enabled: Boolean,
        forceCharged: Boolean = false,
    ) {
        val charged = forceCharged || tracker.hasBuiltCharge
        tracker.reset()
        pendingDrag.set(null)
        pendingDetent.set(null)
        if (!enabled) return

        if (dispatchSynchronously) {
            performer.performReleaseSnap(charged = charged)
        } else {
            pendingRelease.set(ReleaseCommand(charged = charged))
            wakeSignal.trySend(Unit)
        }
    }

    fun resetDrag() {
        tracker.reset()
        pendingDrag.set(null)
        pendingDetent.set(null)
    }

    fun release() {
        tracker.reset()
        pendingDrag.set(null)
        pendingDetent.set(null)
        pendingRelease.set(null)
        wakeSignal.close()
        workerScope?.cancel()
        performer.cancel()
    }

    private fun drainPending() {
        val release = pendingRelease.getAndSet(null)
        if (release != null) {
            pendingDrag.set(null)
            pendingDetent.set(null)
            performer.performReleaseSnap(charged = release.charged)
            return
        }
        val detent = pendingDetent.getAndSet(null)
        if (detent != null) {
            performer.performArmDetent()
            return
        }
        val drag = pendingDrag.getAndSet(null)
        if (drag != null) {
            performer.performChargePulse(drag)
        }
    }
}
