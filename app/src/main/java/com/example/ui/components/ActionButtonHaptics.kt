package com.example.ui.components

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.R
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
 * Hardware abstraction for Veil Orb haptic and scroll sound impulses.
 */
interface ActionButtonHapticPerformer {
    val supportsAmplitudeControl: Boolean
    fun performChargePulse(sample: ChargeHapticSample)
    fun performArmDetent()
    fun performReleaseSnap(charged: Boolean)
    fun performLongPressActivate() {
        performArmDetent()
    }
    fun performLevel1ScrollSnap() {
        performArmDetent()
    }
    fun performLevel2ScrollTick() {
        performArmDetent()
    }
    fun playLevel2ScrollSound() {}
    fun playGenieOpenWhoosh() {}
    fun playGenieCloseWhoosh() {}
    fun cancel()
}

/**
 * Pure, deterministic state machine that translates continuous drag/scroll movement on the
 * Veil Orb bubble into smoothly ramping charging-up intensity and cadence,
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

        private const val MIN_STEP_AMPLITUDE_DP = 3.0f
        private const val MIN_STEP_FALLBACK_DP = 5.0f

        private const val MAX_CADENCE_AMPLITUDE_MS = 64f
        private const val MIN_CADENCE_AMPLITUDE_MS = 30f

        private const val MAX_CADENCE_FALLBACK_MS = 96f
        private const val MIN_CADENCE_FALLBACK_MS = 52f

        private const val MIN_AMPLITUDE = 18f
        private const val MAX_AMPLITUDE = 104f

        private const val MIN_PRIMITIVE_SCALE = 0.12f
        private const val MAX_PRIMITIVE_SCALE = 0.48f

        private const val MIN_DURATION_AMPLITUDE_MS = 6f
        private const val MAX_DURATION_AMPLITUDE_MS = 10f

        private const val MIN_DURATION_FALLBACK_MS = 7f
        private const val MAX_DURATION_FALLBACK_MS = 11f

        private fun lerpFloat(start: Float, end: Float, fraction: Float): Float {
            return start + (end - start) * fraction.coerceIn(0f, 1f)
        }
    }
}

/**
 * Android Vibrator + AudioManager implementation with cached capability queries, crisp
 * lower-intensity LRA composition primitives on API 30+, gentle waveform fallbacks on API 26+,
 * and silent/DND-aware Level 2+ scroll click sounds.
 */
class AndroidActionButtonHapticPerformer(
    context: Context,
) : ActionButtonHapticPerformer {
    private val appContext: Context = context.applicationContext ?: context
    private val vibrator: Vibrator? = resolveVibrator(appContext)
    private val audioManager: AudioManager? = runCatching {
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }.getOrNull()
    private val notificationManager: NotificationManager? = runCatching {
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    }.getOrNull()

    private val whooshSoundPool: SoundPool? = runCatching {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        SoundPool.Builder()
            .setMaxStreams(2)
            .setAudioAttributes(attributes)
            .build()
    }.getOrNull()
    private val genieOpenSoundId: Int = runCatching {
        whooshSoundPool?.load(appContext, R.raw.orb_genie_open_whoosh, 1) ?: 0
    }.getOrDefault(0)
    private val genieCloseSoundId: Int = runCatching {
        whooshSoundPool?.load(appContext, R.raw.orb_genie_close_whoosh, 1) ?: 0
    }.getOrDefault(0)

    private val hasVibrator: Boolean = runCatching { vibrator?.hasVibrator() == true }.getOrDefault(false)
    private val hasHardwareAmplitudeControl: Boolean = if (hasVibrator && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        runCatching { vibrator?.hasAmplitudeControl() == true }.getOrDefault(false)
    } else {
        false
    }
    private val supportsQuickRisePrimitive: Boolean = if (hasVibrator && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        runCatching {
            vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE) == true
        }.getOrDefault(false)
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

    override fun performLongPressActivate() {
        val v = vibrator ?: return
        if (!hasVibrator) return
        runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                    supportsQuickRisePrimitive &&
                    supportsClickPrimitive -> {
                    val effect = VibrationEffect.startComposition()
                        .addPrimitive(
                            VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
                            LONG_PRESS_RISE_SCALE,
                        )
                        .addPrimitive(
                            VibrationEffect.Composition.PRIMITIVE_CLICK,
                            LONG_PRESS_POP_SCALE,
                        )
                        .compose()
                    v.vibrate(effect)
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsQuickRisePrimitive -> {
                    val effect = VibrationEffect.startComposition()
                        .addPrimitive(
                            VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
                            LONG_PRESS_RISE_SCALE,
                        )
                        .compose()
                    v.vibrate(effect)
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsClickPrimitive -> {
                    val effect = VibrationEffect.startComposition()
                        .addPrimitive(
                            VibrationEffect.Composition.PRIMITIVE_CLICK,
                            LONG_PRESS_POP_SCALE,
                        )
                        .compose()
                    v.vibrate(effect)
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasHardwareAmplitudeControl -> {
                    // Gentle escalating ramp ("ziiiip") followed immediately by a crisp pop
                    v.vibrate(
                        VibrationEffect.createWaveform(
                            longArrayOf(0L, 14L, 14L, 14L, 8L, 12L),
                            intArrayOf(0, 32, 64, 104, 0, 155),
                            -1,
                        ),
                    )
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                    v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                    v.vibrate(
                        VibrationEffect.createWaveform(
                            longArrayOf(0L, 10L, 12L, 12L),
                            -1,
                        ),
                    )
                }

                else -> {
                    @Suppress("DEPRECATION")
                    v.vibrate(longArrayOf(0L, 10L, 12L, 12L), -1)
                }
            }
        }
    }

    override fun performLevel1ScrollSnap() {
        val v = vibrator ?: return
        if (!hasVibrator) return
        runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsClickPrimitive -> {
                    val effect = VibrationEffect.startComposition()
                        .addPrimitive(
                            VibrationEffect.Composition.PRIMITIVE_CLICK,
                            LEVEL1_SNAP_SCALE,
                        )
                        .compose()
                    v.vibrate(effect)
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasHardwareAmplitudeControl -> {
                    v.vibrate(
                        VibrationEffect.createWaveform(
                            longArrayOf(0L, 10L),
                            intArrayOf(0, 112),
                            -1,
                        ),
                    )
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                    v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                    v.vibrate(VibrationEffect.createOneShot(10L, VibrationEffect.DEFAULT_AMPLITUDE))
                }

                else -> {
                    @Suppress("DEPRECATION")
                    v.vibrate(10L)
                }
            }
        }
    }

    override fun performLevel2ScrollTick() {
        val v = vibrator ?: return
        if (!hasVibrator) return
        runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsTickPrimitive -> {
                    val effect = VibrationEffect.startComposition()
                        .addPrimitive(
                            VibrationEffect.Composition.PRIMITIVE_TICK,
                            LEVEL2_TICK_SCALE,
                        )
                        .compose()
                    v.vibrate(effect)
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasHardwareAmplitudeControl -> {
                    v.vibrate(
                        VibrationEffect.createWaveform(
                            longArrayOf(0L, 7L),
                            intArrayOf(0, 72),
                            -1,
                        ),
                    )
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                    v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                    v.vibrate(VibrationEffect.createOneShot(7L, VibrationEffect.DEFAULT_AMPLITUDE))
                }

                else -> {
                    @Suppress("DEPRECATION")
                    v.vibrate(7L)
                }
            }
        }
    }

    override fun playLevel2ScrollSound() {
        val am = audioManager ?: return
        runCatching {
            if (!canPlayScrollSound(am, notificationManager)) return
            am.playSoundEffect(AudioManager.FX_KEY_CLICK, LEVEL2_SCROLL_SOUND_VOLUME)
        }
    }

    override fun playGenieOpenWhoosh() {
        val am = audioManager ?: return
        val pool = whooshSoundPool ?: return
        if (genieOpenSoundId == 0) return
        runCatching {
            if (!canPlayScrollSound(am, notificationManager)) return
            pool.play(genieOpenSoundId, GENIE_WHOOSH_VOLUME, GENIE_WHOOSH_VOLUME, 1, 0, 1.0f)
        }
    }

    override fun playGenieCloseWhoosh() {
        val am = audioManager ?: return
        val pool = whooshSoundPool ?: return
        if (genieCloseSoundId == 0) return
        runCatching {
            if (!canPlayScrollSound(am, notificationManager)) return
            pool.play(genieCloseSoundId, GENIE_WHOOSH_VOLUME, GENIE_WHOOSH_VOLUME, 1, 0, 1.0f)
        }
    }

    override fun performChargePulse(sample: ChargeHapticSample) {
        val v = vibrator ?: return
        if (!hasVibrator) return
        runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supportsLowTickPrimitive -> {
                    val effect = VibrationEffect.startComposition()
                        .addPrimitive(
                            VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                            sample.primitiveScale.coerceIn(0.08f, 0.55f),
                        )
                        .compose()
                    v.vibrate(effect)
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsTickPrimitive -> {
                    val effect = VibrationEffect.startComposition()
                        .addPrimitive(
                            VibrationEffect.Composition.PRIMITIVE_TICK,
                            (sample.primitiveScale * 0.78f).coerceIn(0.08f, 0.45f),
                        )
                        .compose()
                    v.vibrate(effect)
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasHardwareAmplitudeControl -> {
                    v.vibrate(
                        VibrationEffect.createWaveform(
                            longArrayOf(0L, sample.durationMs.coerceIn(5L, 10L)),
                            intArrayOf(0, sample.amplitude.coerceIn(1, 110)),
                            -1,
                        ),
                    )
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                    v.vibrate(
                        VibrationEffect.createOneShot(
                            sample.durationMs.coerceIn(5L, 10L),
                            VibrationEffect.DEFAULT_AMPLITUDE,
                        ),
                    )
                }

                else -> {
                    @Suppress("DEPRECATION")
                    v.vibrate(sample.durationMs.coerceIn(5L, 10L))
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
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, ARM_DETENT_SCALE)
                        .compose()
                    v.vibrate(effect)
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasHardwareAmplitudeControl -> {
                    v.vibrate(
                        VibrationEffect.createWaveform(
                            longArrayOf(0L, 9L),
                            intArrayOf(0, 92),
                            -1,
                        ),
                    )
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                    v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                    v.vibrate(VibrationEffect.createOneShot(9L, VibrationEffect.DEFAULT_AMPLITUDE))
                }

                else -> {
                    @Suppress("DEPRECATION")
                    v.vibrate(9L)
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
                    val effect = VibrationEffect.startComposition()
                        .addPrimitive(
                            VibrationEffect.Composition.PRIMITIVE_CLICK,
                            if (charged) RELEASE_CHARGED_SCALE else RELEASE_LIGHT_SCALE,
                        )
                        .compose()
                    v.vibrate(effect)
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasHardwareAmplitudeControl -> {
                    v.vibrate(
                        VibrationEffect.createWaveform(
                            longArrayOf(0L, if (charged) 11L else 9L),
                            intArrayOf(0, if (charged) 128 else 102),
                            -1,
                        ),
                    )
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                    v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                    v.vibrate(
                        VibrationEffect.createOneShot(
                            if (charged) 12L else 9L,
                            VibrationEffect.DEFAULT_AMPLITUDE,
                        ),
                    )
                }

                else -> {
                    @Suppress("DEPRECATION")
                    v.vibrate(if (charged) 12L else 9L)
                }
            }
        }
    }

    override fun cancel() {
        val v = vibrator ?: return
        if (hasVibrator) {
            runCatching { v.cancel() }
        }
    }

    fun releaseAudio() {
        runCatching { whooshSoundPool?.release() }
    }

    companion object {
        private const val LONG_PRESS_RISE_SCALE = 0.55f
        private const val LONG_PRESS_POP_SCALE = 0.75f
        private const val LEVEL1_SNAP_SCALE = 0.55f
        private const val LEVEL2_TICK_SCALE = 0.35f
        private const val ARM_DETENT_SCALE = 0.45f
        private const val RELEASE_CHARGED_SCALE = 0.62f
        private const val RELEASE_LIGHT_SCALE = 0.48f
        private const val LEVEL2_SCROLL_SOUND_VOLUME = 0.35f
        private const val GENIE_WHOOSH_VOLUME = 0.78f

        internal fun canPlayScrollSound(
            audioManager: AudioManager,
            notificationManager: NotificationManager?,
        ): Boolean {
            if (audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
                return false
            }
            if (audioManager.getStreamVolume(AudioManager.STREAM_SYSTEM) <= 0) {
                return false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                audioManager.isStreamMute(AudioManager.STREAM_SYSTEM)
            ) {
                return false
            }
            if (notificationManager != null) {
                val filter = runCatching { notificationManager.currentInterruptionFilter }.getOrNull()
                if (
                    filter != null &&
                    filter != NotificationManager.INTERRUPTION_FILTER_ALL &&
                    filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
                ) {
                    return false
                }
            }
            return true
        }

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
 * Coordinates crisp Veil Orb haptic profiles and synchronized Level 2+ scroll sounds.
 * Offloads Binder IPC to a single conflated background worker so rapid gestures never stutter the
 * UI thread, while prioritizing activation and release impulses over stale drag pulses.
 */
class ActionButtonHapticController(
    private val performer: ActionButtonHapticPerformer,
    private val tracker: ActionButtonChargeTracker = ActionButtonChargeTracker(),
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val dispatchSynchronously: Boolean = false,
) {
    private sealed interface PrimaryCommand {
        data object LongPressActivate : PrimaryCommand
        data class ReleaseSnap(val charged: Boolean) : PrimaryCommand
    }

    private sealed interface DiscreteCommand {
        data object Level1ScrollSnap : DiscreteCommand
        data class Level2ScrollTick(
            val hapticEnabled: Boolean,
            val soundEnabled: Boolean,
        ) : DiscreteCommand
        data object ArmDetent : DiscreteCommand
        data object GenieOpenWhoosh : DiscreteCommand
        data object GenieCloseWhoosh : DiscreteCommand
    }

    private val pendingDrag = AtomicReference<ChargeHapticSample?>(null)
    private val pendingDiscrete = AtomicReference<DiscreteCommand?>(null)
    private val pendingPrimary = AtomicReference<PrimaryCommand?>(null)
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

    fun triggerLongPressActivate(enabled: Boolean) {
        tracker.reset()
        pendingDrag.set(null)
        pendingDiscrete.set(null)
        if (!enabled) return
        if (dispatchSynchronously) {
            performer.performLongPressActivate()
        } else {
            pendingPrimary.set(PrimaryCommand.LongPressActivate)
            wakeSignal.trySend(Unit)
        }
    }

    fun triggerLevel1ScrollSnap(enabled: Boolean) {
        if (!enabled) return
        if (dispatchSynchronously) {
            performer.performLevel1ScrollSnap()
        } else {
            pendingDiscrete.set(DiscreteCommand.Level1ScrollSnap)
            wakeSignal.trySend(Unit)
        }
    }

    fun triggerLevel2ScrollTick(
        hapticEnabled: Boolean,
        soundEnabled: Boolean = false,
    ) {
        if (!hapticEnabled && !soundEnabled) return
        if (dispatchSynchronously) {
            if (hapticEnabled) performer.performLevel2ScrollTick()
            if (soundEnabled) performer.playLevel2ScrollSound()
        } else {
            pendingDiscrete.set(
                DiscreteCommand.Level2ScrollTick(
                    hapticEnabled = hapticEnabled,
                    soundEnabled = soundEnabled,
                ),
            )
            wakeSignal.trySend(Unit)
        }
    }

    fun triggerArmDetent(enabled: Boolean) {
        if (!enabled) return
        if (dispatchSynchronously) {
            performer.performArmDetent()
        } else {
            pendingDiscrete.set(DiscreteCommand.ArmDetent)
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
        pendingDiscrete.set(null)
        if (!enabled) return

        if (dispatchSynchronously) {
            performer.performReleaseSnap(charged = charged)
        } else {
            pendingPrimary.set(PrimaryCommand.ReleaseSnap(charged = charged))
            wakeSignal.trySend(Unit)
        }
    }

    fun triggerGenieOpenWhoosh(orbSoundsEnabled: Boolean) {
        if (!orbSoundsEnabled) return
        if (dispatchSynchronously) {
            performer.playGenieOpenWhoosh()
        } else {
            pendingDiscrete.set(DiscreteCommand.GenieOpenWhoosh)
            wakeSignal.trySend(Unit)
        }
    }

    fun triggerGenieCloseWhoosh(orbSoundsEnabled: Boolean) {
        if (!orbSoundsEnabled) return
        if (dispatchSynchronously) {
            performer.playGenieCloseWhoosh()
        } else {
            pendingDiscrete.set(DiscreteCommand.GenieCloseWhoosh)
            wakeSignal.trySend(Unit)
        }
    }

    fun resetDrag() {
        tracker.reset()
        pendingDrag.set(null)
        pendingDiscrete.set(null)
    }

    fun release() {
        tracker.reset()
        pendingDrag.set(null)
        pendingDiscrete.set(null)
        pendingPrimary.set(null)
        wakeSignal.close()
        workerScope?.cancel()
        performer.cancel()
        (performer as? AndroidActionButtonHapticPerformer)?.releaseAudio()
    }

    private fun drainPending() {
        val primary = pendingPrimary.getAndSet(null)
        if (primary != null) {
            pendingDrag.set(null)
            pendingDiscrete.set(null)
            when (primary) {
                PrimaryCommand.LongPressActivate -> performer.performLongPressActivate()
                is PrimaryCommand.ReleaseSnap -> performer.performReleaseSnap(charged = primary.charged)
            }
            return
        }
        val discrete = pendingDiscrete.getAndSet(null)
        if (discrete != null) {
            when (discrete) {
                DiscreteCommand.Level1ScrollSnap -> performer.performLevel1ScrollSnap()
                is DiscreteCommand.Level2ScrollTick -> {
                    if (discrete.hapticEnabled) performer.performLevel2ScrollTick()
                    if (discrete.soundEnabled) performer.playLevel2ScrollSound()
                }
                DiscreteCommand.ArmDetent -> performer.performArmDetent()
                DiscreteCommand.GenieOpenWhoosh -> performer.playGenieOpenWhoosh()
                DiscreteCommand.GenieCloseWhoosh -> performer.playGenieCloseWhoosh()
            }
            return
        }
        val drag = pendingDrag.getAndSet(null)
        if (drag != null) {
            performer.performChargePulse(drag)
        }
    }
}
