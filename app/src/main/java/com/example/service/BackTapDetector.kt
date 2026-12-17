package com.example.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.model.BackTapDefaults
import kotlin.math.abs

/**
 * Custom back-of-phone double-tap detector backed by [Sensor.TYPE_LINEAR_ACCELERATION].
 *
 * Monitors Z-axis impulses (`abs(event.values[2])`) at [SensorManager.SENSOR_DELAY_GAME]
 * and fires [onDoubleTap] when two impulses exceed [tapThreshold] between
 * [MIN_DOUBLE_TAP_INTERVAL_MS] (120 ms) and [MAX_DOUBLE_TAP_INTERVAL_MS] (450 ms) apart,
 * followed by a [COOLDOWN_MS] (800 ms) lockout window.
 */
class BackTapDetector(
    context: Context,
    initialThreshold: Float = BackTapDefaults.DEFAULT_THRESHOLD,
    private val clockMs: () -> Long = { SystemClock.elapsedRealtime() },
    private val onZSample: ((absZ: Float, exceededThreshold: Boolean) -> Unit)? = null,
    private val onDoubleTap: () -> Unit,
) : SensorEventListener {

    companion object {
        const val MIN_DOUBLE_TAP_INTERVAL_MS = 120L
        const val MAX_DOUBLE_TAP_INTERVAL_MS = 450L
        const val COOLDOWN_MS = 800L
    }

    private val sensorManager: SensorManager? =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val linearAccelerationSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)

    /**
     * Live-updatable Z-axis acceleration threshold (m/s^2).
     * Changes take effect immediately on the next sensor sample without restarting.
     */
    @Volatile
    var tapThreshold: Float = sanitizeThreshold(initialThreshold)
        set(value) {
            if (!value.isNaN() && !value.isInfinite()) {
                field = sanitizeThreshold(value)
            }
        }

    @Volatile
    var isRunning: Boolean = false
        private set

    val isSensorAvailable: Boolean
        get() = linearAccelerationSensor != null

    private val stateLock = Any()
    private var firstTapTimestampMs: Long = -1L
    private var cooldownUntilMs: Long = -1L

    /**
     * Registers the linear acceleration sensor listener at [SensorManager.SENSOR_DELAY_GAME].
     * Idempotent: calling when already started returns true without re-registering.
     */
    fun start(): Boolean {
        val manager = sensorManager ?: return false
        val sensor = linearAccelerationSensor ?: return false
        synchronized(stateLock) {
            if (isRunning) return true
            resetStateLocked()
            val registered = runCatching {
                manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
            }.getOrDefault(false)
            isRunning = registered
            return registered
        }
    }

    /**
     * Unregisters the sensor listener and clears any pending tap/cooldown timestamps.
     */
    fun stop() {
        synchronized(stateLock) {
            if (isRunning) {
                runCatching { sensorManager?.unregisterListener(this) }
                isRunning = false
            }
            resetStateLocked()
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || event.sensor?.type != Sensor.TYPE_LINEAR_ACCELERATION) return
        if (event.values.size < 3) return
        val absZ = abs(event.values[2])
        if (absZ.isNaN() || absZ.isInfinite()) return
        processZSample(absZ = absZ, timestampMs = clockMs())
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }

    /**
     * Evaluates a single absolute Z-axis linear acceleration impulse at [timestampMs].
     * Exposed internally for deterministic unit testing of bounce rejection, pairing window,
     * and post-trigger cooldown.
     */
    internal fun processZSample(absZ: Float, timestampMs: Long): Boolean {
        val threshold = tapThreshold
        val exceeded = absZ > threshold

        onZSample?.invoke(absZ, exceeded)

        var triggered = false
        synchronized(stateLock) {
            if (cooldownUntilMs >= 0L && timestampMs < cooldownUntilMs) {
                return false
            }

            if (!exceeded) {
                if (firstTapTimestampMs >= 0L &&
                    (timestampMs - firstTapTimestampMs) > MAX_DOUBLE_TAP_INTERVAL_MS
                ) {
                    firstTapTimestampMs = -1L
                }
                return false
            }

            if (firstTapTimestampMs < 0L) {
                firstTapTimestampMs = timestampMs
            } else {
                val deltaMs = timestampMs - firstTapTimestampMs
                when {
                    deltaMs < MIN_DOUBLE_TAP_INTERVAL_MS -> {
                        // Bounce/ringing floor: ignore samples within 120 ms of the first spike
                        // without shifting firstTapTimestampMs forward.
                    }
                    deltaMs <= MAX_DOUBLE_TAP_INTERVAL_MS -> {
                        firstTapTimestampMs = -1L
                        cooldownUntilMs = timestampMs + COOLDOWN_MS
                        triggered = true
                    }
                    else -> {
                        // Previous tap expired; promote this spike to the new first tap.
                        firstTapTimestampMs = timestampMs
                    }
                }
            }
        }

        if (triggered) {
            onDoubleTap()
        }
        return triggered
    }

    private fun resetStateLocked() {
        firstTapTimestampMs = -1L
        cooldownUntilMs = -1L
    }

    private fun sanitizeThreshold(value: Float): Float = value.coerceAtLeast(0.1f)
}

/**
 * Shared API-safe haptic helper used for back-tap confirmation and live calibration pings.
 */
object BackTapHaptics {
    fun triggerActionPulse(context: Context) {
        vibrate(context = context, durationMs = 32L, amplitude = 200)
    }

    fun triggerCalibrationPing(context: Context) {
        vibrate(context = context, durationMs = 18L, amplitude = 130)
    }

    private fun vibrate(context: Context, durationMs: Long, amplitude: Int) {
        runCatching {
            val vibrator = resolveVibrator(context) ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val resolvedAmplitude = if (vibrator.hasAmplitudeControl()) {
                    amplitude.coerceIn(1, 255)
                } else {
                    VibrationEffect.DEFAULT_AMPLITUDE
                }
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, resolvedAmplitude))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        }
    }

    private fun resolveVibrator(context: Context): Vibrator? {
        val appContext = context.applicationContext
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}
