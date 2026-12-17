package com.example.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.model.BackTapDefaults
import kotlin.math.abs

/**
 * Custom back-of-phone double-tap and triple-tap detector backed by
 * [Sensor.TYPE_LINEAR_ACCELERATION].
 *
 * Monitors Z-axis impulses (`abs(event.values[2])`) at [SensorManager.SENSOR_DELAY_GAME]:
 * - Enforces a [MIN_DOUBLE_TAP_INTERVAL_MS] (120 ms) bounce floor and
 *   [MAX_DOUBLE_TAP_INTERVAL_MS] (450 ms) max inter-tap interval.
 * - When [waitForTripleTap] is false (Triple-Tap set to None), fires [onDoubleTap]
 *   immediately on the 2nd tap with zero wait delay.
 * - When [waitForTripleTap] is true, starts a [TRIPLE_TAP_WAIT_WINDOW_MS] (450 ms)
 *   wait window after the 2nd tap. If a 3rd tap arrives within 120 ms–450 ms of the
 *   2nd tap, cancels the pending double-tap and fires [onTripleTap]. Otherwise fires
 *   [onDoubleTap] when the window expires.
 * - Enforces an [COOLDOWN_MS] (800 ms) post-trigger lockout window.
 */
class BackTapDetector(
    context: Context,
    initialThreshold: Float = BackTapDefaults.DEFAULT_THRESHOLD,
    initialWaitForTripleTap: Boolean = false,
    private val clockMs: () -> Long = { SystemClock.elapsedRealtime() },
    private val onZSample: ((absZ: Float, exceededThreshold: Boolean) -> Unit)? = null,
    private val onDoubleTap: () -> Unit,
    private val onTripleTap: () -> Unit = {},
) : SensorEventListener {

    companion object {
        const val MIN_DOUBLE_TAP_INTERVAL_MS = 120L
        const val MAX_DOUBLE_TAP_INTERVAL_MS = 450L
        const val TRIPLE_TAP_WAIT_WINDOW_MS = 450L
        const val COOLDOWN_MS = 800L
    }

    private val sensorManager: SensorManager? =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val linearAccelerationSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)

    private val mainHandler = Handler(Looper.getMainLooper())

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

    /**
     * Live-updatable flag indicating whether double-taps should wait up to
     * [TRIPLE_TAP_WAIT_WINDOW_MS] for a potential 3rd tap before firing.
     */
    @Volatile
    var waitForTripleTap: Boolean = initialWaitForTripleTap

    @Volatile
    var isRunning: Boolean = false
        private set

    val isSensorAvailable: Boolean
        get() = linearAccelerationSensor != null

    private val stateLock = Any()
    private var firstTapTimestampMs: Long = -1L
    private var secondTapTimestampMs: Long = -1L
    private var pendingDoubleTapToken: Long = 0L
    private var pendingDoubleTapRunnable: Runnable? = null
    private var cooldownUntilMs: Long = -1L

    /**
     * Registers the linear acceleration sensor listener at [SensorManager.SENSOR_DELAY_GAME].
     * Idempotent: calling when already started returns true without re-registering.
     */
    fun start(): Boolean {
        val manager = sensorManager ?: return false
        val sensor = linearAccelerationSensor ?: return false
        val pendingToCancel: Runnable?
        val registered: Boolean
        synchronized(stateLock) {
            if (isRunning) return true
            pendingToCancel = resetStateLocked()
            registered = runCatching {
                manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
            }.getOrDefault(false)
            isRunning = registered
        }
        pendingToCancel?.let { mainHandler.removeCallbacks(it) }
        return registered
    }

    /**
     * Unregisters the sensor listener and clears any pending tap/cooldown timestamps.
     */
    fun stop() {
        val pendingToCancel: Runnable?
        synchronized(stateLock) {
            if (isRunning) {
                runCatching { sensorManager?.unregisterListener(this) }
                isRunning = false
            }
            pendingToCancel = resetStateLocked()
        }
        pendingToCancel?.let { mainHandler.removeCallbacks(it) }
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
     * Returns true if a gesture fired synchronously on this sample.
     * Exposed internally for deterministic unit testing of bounce rejection, pairing window,
     * triple-tap disambiguation, and post-trigger cooldown.
     */
    internal fun processZSample(absZ: Float, timestampMs: Long): Boolean {
        val threshold = tapThreshold
        val exceeded = absZ > threshold

        onZSample?.invoke(absZ, exceeded)

        var fireDoubleTap = false
        var fireTripleTap = false
        var scheduleDoubleTapWait = false
        var scheduledToken = 0L
        var runnableToCancel: Runnable? = null

        synchronized(stateLock) {
            if (secondTapTimestampMs >= 0L &&
                (timestampMs - secondTapTimestampMs) > TRIPLE_TAP_WAIT_WINDOW_MS
            ) {
                val expiredEndMs = secondTapTimestampMs + TRIPLE_TAP_WAIT_WINDOW_MS
                runnableToCancel = pendingDoubleTapRunnable
                pendingDoubleTapRunnable = null
                pendingDoubleTapToken += 1L
                firstTapTimestampMs = -1L
                secondTapTimestampMs = -1L
                cooldownUntilMs = expiredEndMs + COOLDOWN_MS
                fireDoubleTap = true
            }

            if (!fireDoubleTap) {
                if (cooldownUntilMs >= 0L && timestampMs < cooldownUntilMs) {
                    return false
                }

                if (!exceeded) {
                    if (secondTapTimestampMs < 0L &&
                        firstTapTimestampMs >= 0L &&
                        (timestampMs - firstTapTimestampMs) > MAX_DOUBLE_TAP_INTERVAL_MS
                    ) {
                        firstTapTimestampMs = -1L
                    }
                    return false
                }

                if (secondTapTimestampMs >= 0L) {
                    val deltaFromSecond = timestampMs - secondTapTimestampMs
                    when {
                        deltaFromSecond < MIN_DOUBLE_TAP_INTERVAL_MS -> {
                            // Bounce/ringing floor after 2nd tap: ignore without cancelling wait window.
                        }
                        deltaFromSecond <= TRIPLE_TAP_WAIT_WINDOW_MS -> {
                            // 3rd tap arrived within window: cancel pending double-tap and fire triple-tap.
                            runnableToCancel = pendingDoubleTapRunnable
                            pendingDoubleTapRunnable = null
                            pendingDoubleTapToken += 1L
                            firstTapTimestampMs = -1L
                            secondTapTimestampMs = -1L
                            cooldownUntilMs = timestampMs + COOLDOWN_MS
                            fireTripleTap = true
                        }
                    }
                } else if (firstTapTimestampMs < 0L) {
                    firstTapTimestampMs = timestampMs
                } else {
                    val deltaMs = timestampMs - firstTapTimestampMs
                    when {
                        deltaMs < MIN_DOUBLE_TAP_INTERVAL_MS -> {
                            // Bounce/ringing floor: ignore samples within 120 ms of the first spike
                            // without shifting firstTapTimestampMs forward.
                        }
                        deltaMs <= MAX_DOUBLE_TAP_INTERVAL_MS -> {
                            if (!waitForTripleTap) {
                                firstTapTimestampMs = -1L
                                secondTapTimestampMs = -1L
                                cooldownUntilMs = timestampMs + COOLDOWN_MS
                                fireDoubleTap = true
                            } else {
                                runnableToCancel = pendingDoubleTapRunnable
                                pendingDoubleTapToken += 1L
                                scheduledToken = pendingDoubleTapToken
                                secondTapTimestampMs = timestampMs
                                scheduleDoubleTapWait = true
                            }
                        }
                        else -> {
                            // Previous tap expired; promote this spike to the new first tap.
                            firstTapTimestampMs = timestampMs
                        }
                    }
                }
            }
        }

        runnableToCancel?.let { mainHandler.removeCallbacks(it) }

        if (scheduleDoubleTapWait) {
            val runnable = Runnable {
                var shouldFire = false
                synchronized(stateLock) {
                    if (pendingDoubleTapToken == scheduledToken && secondTapTimestampMs >= 0L) {
                        pendingDoubleTapRunnable = null
                        pendingDoubleTapToken += 1L
                        firstTapTimestampMs = -1L
                        secondTapTimestampMs = -1L
                        cooldownUntilMs = clockMs() + COOLDOWN_MS
                        shouldFire = true
                    }
                }
                if (shouldFire) {
                    onDoubleTap()
                }
            }
            val shouldPost = synchronized(stateLock) {
                if (pendingDoubleTapToken == scheduledToken && secondTapTimestampMs >= 0L) {
                    pendingDoubleTapRunnable = runnable
                    true
                } else {
                    false
                }
            }
            if (shouldPost) {
                mainHandler.postDelayed(runnable, TRIPLE_TAP_WAIT_WINDOW_MS)
            }
        }

        if (fireTripleTap) {
            onTripleTap()
            return true
        }
        if (fireDoubleTap) {
            onDoubleTap()
            return true
        }
        return false
    }

    private fun resetStateLocked(): Runnable? {
        firstTapTimestampMs = -1L
        secondTapTimestampMs = -1L
        cooldownUntilMs = -1L
        pendingDoubleTapToken += 1L
        val pending = pendingDoubleTapRunnable
        pendingDoubleTapRunnable = null
        return pending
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
