package com.example.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import com.example.model.BackTapCalibrationProfile
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Single validated back-tap sample captured during the guided Register Tap flow.
 */
data class BackTapRecordedSample(
    val tapPeaksMps2: List<Float>,
    val intervalsMs: List<Float>,
    val pulseWidthsMs: List<Float>,
    val quietGapsMs: List<Float>,
    val maxJerksMps3: List<Float>,
) {
    val avgPeakMps2: Float
        get() = tapPeaksMps2.average().toFloat()

    val avgIntervalMs: Float
        get() = intervalsMs.average().toFloat()
}

enum class BackTapCalibrationRejectReason {
    INCOMPLETE_TAPS,
    TOO_MANY_TAPS,
    MOVEMENT_OR_SHAKING,
    SIDE_BUMP,
    UNEVEN_OR_SLOW_RHYTHM,
    INCONSISTENT_WITH_FIRST_SAMPLE,
}

/**
 * Computes the averaged [BackTapCalibrationProfile] across two validated registration samples.
 */
object BackTapCalibrationAverager {
    fun averageSamples(
        targetTapCount: Int,
        sample1: BackTapRecordedSample,
        sample2: BackTapRecordedSample,
        calibratedAtMs: Long = System.currentTimeMillis(),
    ): BackTapCalibrationProfile {
        val averagedPeaks = List(targetTapCount) { index ->
            ((sample1.tapPeaksMps2[index] + sample2.tapPeaksMps2[index]) / 2f)
                .coerceIn(1.1f, 50f)
        }
        val avgPeak = averagedPeaks.average().toFloat()
        val minPeak = averagedPeaks.minOrNull() ?: avgPeak
        val avgInterval = (((sample1.intervalsMs.average() + sample2.intervalsMs.average()) / 2.0).toFloat())
            .coerceIn(85f, 650f)
        val avgPulseWidth = (((sample1.pulseWidthsMs.average() + sample2.pulseWidthsMs.average()) / 2.0).toFloat())
            .coerceIn(10f, 170f)
        val avgQuietGap = (((sample1.quietGapsMs.average() + sample2.quietGapsMs.average()) / 2.0).toFloat())
            .coerceIn(10f, 500f)
        val avgJerk = (((sample1.maxJerksMps3.average() + sample2.maxJerksMps3.average()) / 2.0).toFloat())
            .coerceIn(25f, 450f)

        return BackTapCalibrationProfile(
            tapCount = targetTapCount,
            tapPeaksMps2 = averagedPeaks,
            avgPeakMps2 = avgPeak,
            minPeakMps2 = minPeak,
            avgIntervalMs = avgInterval,
            avgPulseWidthMs = avgPulseWidth,
            avgQuietGapMs = avgQuietGap,
            avgJerkMps3 = avgJerk,
            calibratedAtMs = calibratedAtMs,
        )
    }
}

/**
 * Live 200 Hz sensor recorder for guided 2-sample Back-Tap registration.
 *
 * Uses the exact same linear-acceleration (with raw accelerometer high-pass fallback) and
 * gyroscope sensor stack as [BackTapDetector], records each tap spike's peak magnitude,
 * inter-tap timing interval, pulse decay width, quiet valley duration, and jerk, and rejects
 * noisy/invalid attempts (shaking, side bumps, incomplete or extra taps, erratic rhythm).
 */
class BackTapCalibrationRecorder(
    context: Context,
    private val targetTapCount: Int,
    private val onTapSpikeDetected: (tapIndex: Int, peakMps2: Float) -> Unit,
    private val onSampleCaptured: (BackTapRecordedSample) -> Unit,
    private val onSampleRejected: (reason: BackTapCalibrationRejectReason, detectedTaps: Int) -> Unit,
) : SensorEventListener {

    private data class CapturedSpike(
        val peakNs: Long,
        val decayNs: Long,
        val peakAbsZ: Float,
        val pulseWidthMs: Float,
        val precedingQuietMs: Float,
        val maxJerkMps3: Float,
    )

    companion object {
        private const val SENSOR_SAMPLING_PERIOD_US = BackTapDetector.SENSOR_SAMPLING_PERIOD_US
        private const val GYRO_BUFFER_CAPACITY = 64
        private const val GYRO_WINDOW_NS = 120_000_000L
        private const val BASELINE_EMA_TAU_SEC = 0.25f
        private const val GRAVITY_LPF_TAU_SEC = 0.18f
        private const val MAX_SAMPLE_GAP_NS = 250_000_000L
        private const val MAX_PREV_QUIET_BACKTRACK_NS = 25_000_000L

        private const val CAPTURE_ONSET_MPS2 = 0.42f
        private const val CAPTURE_MIN_PEAK_MPS2 = 1.15f
        private const val CAPTURE_MIN_JERK_MPS3 = 24f
        private const val CAPTURE_Z_DOMINANCE = 0.85f
        private const val CAPTURE_GYRO_CEILING_RAD_S = 3.8f
        private const val CAPTURE_MIN_PULSE_WIDTH_NS = 8_000_000L
        private const val CAPTURE_MAX_PULSE_WIDTH_NS = 165_000_000L
        private const val CAPTURE_SHAKING_WIDTH_NS = 240_000_000L
        private const val PULSE_DECAY_SETTLE_NS = 15_000_000L

        private const val MIN_BOUNCE_FLOOR_MS = 75f
        private const val MIN_VALID_INTERVAL_MS = 85f
        private const val MAX_VALID_INTERVAL_MS = 650f
        private const val MIN_VALID_QUIET_GAP_MS = 10f

        private const val COMPLETE_GRACE_MS = 380L
        private const val INCOMPLETE_TIMEOUT_MS = 720L
        private const val OVER_COUNT_SETTLE_MS = 220L
        private const val REJECT_COOLDOWN_MS = 350L
    }

    private val sensorManager: SensorManager? =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val linearAccelerationSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)

    private val rawAccelerometerSensor: Sensor? =
        if (linearAccelerationSensor == null) {
            sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        } else {
            null
        }

    private val activeAccelerationSensor: Sensor? =
        linearAccelerationSensor ?: rawAccelerometerSensor

    private val usesRawAccelerometerFallback: Boolean =
        linearAccelerationSensor == null && rawAccelerometerSensor != null

    private val gyroscopeSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    val isSensorAvailable: Boolean
        get() = activeAccelerationSensor != null

    private val mainHandler = Handler(Looper.getMainLooper())
    private val stateLock = Any()
    private var sensorThread: HandlerThread? = null
    private var sensorHandler: Handler? = null
    private var isRunning: Boolean = false
    private var isAcceptingInput: Boolean = false
    private var gyroscopeEnabled: Boolean = false
    private var referenceFirstSample: BackTapRecordedSample? = null
    private var ignoreUntilNs: Long = -1L

    private var pendingFinalizeToken: Long = 0L
    private var pendingFinalizeRunnable: Runnable? = null

    // Gyroscope rolling buffer
    private val gyroTimestampsNs = LongArray(GYRO_BUFFER_CAPACITY)
    private val gyroMagnitudes = FloatArray(GYRO_BUFFER_CAPACITY)
    private var gyroWriteIndex: Int = 0
    private var gyroCount: Int = 0

    // Raw accelerometer gravity estimator
    private var hasGravityEstimate: Boolean = false
    private var gravityX: Float = 0f
    private var gravityY: Float = 0f
    private var gravityZ: Float = 0f
    private var prevRawAccelTimestampNs: Long = -1L

    // Linear acceleration baseline estimator
    private var hasPrevAccel: Boolean = false
    private var prevAccelTimestampNs: Long = -1L
    private var baseX: Float = 0f
    private var baseY: Float = 0f
    private var baseZ: Float = 0f
    private var prevDz: Float = 0f

    // Current pulse tracking
    private var pulseActive: Boolean = false
    private var pulseRejectedBroad: Boolean = false
    private var pulseBaseStartNs: Long = -1L
    private var pulsePeakNs: Long = -1L
    private var pulsePeakAbsZ: Float = 0f
    private var pulsePeakLateral: Float = 0f
    private var pulseMaxJerk: Float = 0f
    private var pulseMaxGyro: Float = 0f
    private var pulseDecayStartNs: Long = -1L
    private var pulsePrecedingQuietNs: Long = 0L

    // Quiet valley tracking
    private var lastQuietSampleNs: Long = -1L
    private var quietRunStartNs: Long = -1L
    private var maxQuietRunSinceLastSpikeNs: Long = 0L
    private var lastSpikeDecayNs: Long = -1L

    private val capturedSpikes = mutableListOf<CapturedSpike>()

    fun start(referenceSample: BackTapRecordedSample? = null): Boolean {
        val manager = sensorManager ?: return false
        val accelSensor = activeAccelerationSensor ?: return false
        var threadToQuitOnFailure: HandlerThread? = null
        val pendingToCancel: Runnable?
        val registered: Boolean

        synchronized(stateLock) {
            referenceFirstSample = referenceSample
            if (isRunning) {
                pendingToCancel = resetAttemptLocked()
                isAcceptingInput = true
                registered = true
            } else {
                pendingToCancel = resetAllLocked()
                val thread = HandlerThread("BackTapCalibrationThread").apply { start() }
                val handler = Handler(thread.looper)
                val accelRegistered = runCatching {
                    manager.registerListener(this, accelSensor, SENSOR_SAMPLING_PERIOD_US, handler)
                }.getOrDefault(false)
                if (!accelRegistered) {
                    threadToQuitOnFailure = thread
                    sensorThread = null
                    sensorHandler = null
                    isRunning = false
                    isAcceptingInput = false
                    registered = false
                } else {
                    sensorThread = thread
                    sensorHandler = handler
                    gyroscopeEnabled = gyroscopeSensor?.let { gyro ->
                        runCatching {
                            manager.registerListener(this, gyro, SENSOR_SAMPLING_PERIOD_US, handler)
                        }.getOrDefault(false)
                    } ?: false
                    isRunning = true
                    isAcceptingInput = true
                    registered = true
                }
            }
        }
        pendingToCancel?.let { mainHandler.removeCallbacks(it) }
        threadToQuitOnFailure?.quitSafely()
        return registered
    }

    fun pauseCapture() {
        val pendingToCancel: Runnable?
        synchronized(stateLock) {
            isAcceptingInput = false
            pendingToCancel = resetAttemptLocked()
        }
        pendingToCancel?.let { mainHandler.removeCallbacks(it) }
    }

    fun resumeCapture(referenceSample: BackTapRecordedSample? = null) {
        val pendingToCancel: Runnable?
        synchronized(stateLock) {
            referenceFirstSample = referenceSample
            pendingToCancel = resetAttemptLocked()
            isAcceptingInput = isRunning
        }
        pendingToCancel?.let { mainHandler.removeCallbacks(it) }
    }

    fun stop() {
        val pendingToCancel: Runnable?
        val threadToQuit: HandlerThread?
        val handlerToClear: Handler?
        synchronized(stateLock) {
            if (isRunning) {
                runCatching { sensorManager?.unregisterListener(this) }
                isRunning = false
            }
            isAcceptingInput = false
            threadToQuit = sensorThread
            handlerToClear = sensorHandler
            sensorThread = null
            sensorHandler = null
            pendingToCancel = resetAllLocked()
        }
        pendingToCancel?.let { mainHandler.removeCallbacks(it) }
        handlerToClear?.removeCallbacksAndMessages(null)
        threadToQuit?.quitSafely()
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || event.values.size < 3) return
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        if (x.isNaN() || x.isInfinite() || y.isNaN() || y.isInfinite() || z.isNaN() || z.isInfinite()) {
            return
        }
        when (event.sensor?.type) {
            Sensor.TYPE_GYROSCOPE -> {
                synchronized(stateLock) {
                    val omega = sqrt(x * x + y * y + z * z)
                    gyroTimestampsNs[gyroWriteIndex] = event.timestamp
                    gyroMagnitudes[gyroWriteIndex] = omega
                    gyroWriteIndex = (gyroWriteIndex + 1) % GYRO_BUFFER_CAPACITY
                    if (gyroCount < GYRO_BUFFER_CAPACITY) {
                        gyroCount += 1
                    }
                }
            }
            Sensor.TYPE_LINEAR_ACCELERATION -> {
                processAcceleration(event.timestamp, x, y, z, isRaw = false)
            }
            Sensor.TYPE_ACCELEROMETER -> {
                if (usesRawAccelerometerFallback) {
                    processAcceleration(event.timestamp, x, y, z, isRaw = true)
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }

    private fun processAcceleration(
        timestampNs: Long,
        rawX: Float,
        rawY: Float,
        rawZ: Float,
        isRaw: Boolean,
    ) {
        var spikeToEmitIndex = -1
        var spikeToEmitPeak = 0f
        var rejectReason: BackTapCalibrationRejectReason? = null
        var rejectDetectedCount = 0
        var runnableToCancel: Runnable? = null
        var scheduleDelayMs = -1L
        var scheduleToken = 0L

        synchronized(stateLock) {
            val ax: Float
            val ay: Float
            val az: Float
            if (isRaw) {
                if (!hasGravityEstimate) {
                    gravityX = rawX
                    gravityY = rawY
                    gravityZ = rawZ
                    hasGravityEstimate = true
                    prevRawAccelTimestampNs = timestampNs
                    return
                }
                val rawDtNs = timestampNs - prevRawAccelTimestampNs
                if (rawDtNs <= 0L) return
                prevRawAccelTimestampNs = timestampNs
                val dtSec = (rawDtNs / 1_000_000_000f).coerceIn(0f, 0.25f)
                val alpha = GRAVITY_LPF_TAU_SEC / (GRAVITY_LPF_TAU_SEC + dtSec)
                gravityX = alpha * gravityX + (1f - alpha) * rawX
                gravityY = alpha * gravityY + (1f - alpha) * rawY
                gravityZ = alpha * gravityZ + (1f - alpha) * rawZ
                ax = rawX - gravityX
                ay = rawY - gravityY
                az = rawZ - gravityZ
            } else {
                ax = rawX
                ay = rawY
                az = rawZ
            }

            if (!hasPrevAccel) {
                hasPrevAccel = true
                prevAccelTimestampNs = timestampNs
                baseX = ax
                baseY = ay
                baseZ = az
                prevDz = 0f
                lastQuietSampleNs = timestampNs
                quietRunStartNs = timestampNs
                return
            }

            val dtNs = timestampNs - prevAccelTimestampNs
            if (dtNs <= 0L) return
            prevAccelTimestampNs = timestampNs

            if (dtNs > MAX_SAMPLE_GAP_NS) {
                baseX = ax
                baseY = ay
                baseZ = az
                prevDz = 0f
                resetPulseLocked()
                lastQuietSampleNs = timestampNs
                quietRunStartNs = timestampNs
                return
            }

            val dx = ax - baseX
            val dy = ay - baseY
            val dz = az - baseZ
            val absDz = abs(dz)
            val lateral = hypot(dx, dy)
            val dtSec = dtNs / 1_000_000_000f
            val instantJerk = if (dtSec <= 0.05f) abs(dz - prevDz) / dtSec else 0f
            prevDz = dz

            val isQuietSample = absDz <= CAPTURE_ONSET_MPS2
            if (isQuietSample) {
                if (quietRunStartNs < 0L) quietRunStartNs = timestampNs
                lastQuietSampleNs = timestampNs
                if (capturedSpikes.isNotEmpty() && !pulseActive) {
                    val valleyStart = if (lastSpikeDecayNs >= 0L) {
                        max(quietRunStartNs, lastSpikeDecayNs)
                    } else {
                        quietRunStartNs
                    }
                    val runNs = (timestampNs - valleyStart).coerceAtLeast(0L)
                    if (runNs > maxQuietRunSinceLastSpikeNs) {
                        maxQuietRunSinceLastSpikeNs = runNs
                    }
                }
            } else {
                quietRunStartNs = -1L
            }

            if (!pulseActive && isQuietSample) {
                val alpha = BASELINE_EMA_TAU_SEC / (BASELINE_EMA_TAU_SEC + dtSec)
                baseX = alpha * baseX + (1f - alpha) * ax
                baseY = alpha * baseY + (1f - alpha) * ay
                baseZ = alpha * baseZ + (1f - alpha) * az
            }

            if (!isAcceptingInput || (ignoreUntilNs >= 0L && timestampNs < ignoreUntilNs)) {
                resetPulseLocked()
                return
            }

            val currentPeakGyro = if (gyroscopeEnabled) peakGyroInWindowLocked(timestampNs) else 0f

            if (!pulseActive) {
                if (absDz > CAPTURE_ONSET_MPS2 || lateral > 1.6f) {
                    pulseActive = true
                    pulseRejectedBroad = false
                    pulseBaseStartNs = if (lastQuietSampleNs >= 0L &&
                        (timestampNs - lastQuietSampleNs) <= MAX_PREV_QUIET_BACKTRACK_NS
                    ) {
                        lastQuietSampleNs
                    } else {
                        timestampNs
                    }
                    pulsePeakNs = timestampNs
                    pulsePeakAbsZ = absDz
                    pulsePeakLateral = lateral
                    pulseMaxJerk = instantJerk
                    pulseMaxGyro = currentPeakGyro
                    pulseDecayStartNs = -1L
                    pulsePrecedingQuietNs = maxQuietRunSinceLastSpikeNs
                }
            } else {
                val decayThreshold = max(CAPTURE_ONSET_MPS2, pulsePeakAbsZ * 0.25f).coerceAtMost(1.4f)
                pulseMaxGyro = max(pulseMaxGyro, currentPeakGyro)
                pulseMaxJerk = max(pulseMaxJerk, instantJerk)
                if (lateral > pulsePeakLateral) {
                    pulsePeakLateral = lateral
                }
                if (absDz > pulsePeakAbsZ) {
                    pulsePeakAbsZ = absDz
                    pulsePeakNs = timestampNs
                }

                val elapsedPulseNs = timestampNs - pulseBaseStartNs
                if (!pulseRejectedBroad && elapsedPulseNs > CAPTURE_SHAKING_WIDTH_NS &&
                    (pulsePeakAbsZ >= CAPTURE_MIN_PEAK_MPS2 || pulsePeakLateral >= 1.6f)
                ) {
                    // Sustained shaking / broad oscillation
                    pulseRejectedBroad = true
                    rejectReason = BackTapCalibrationRejectReason.MOVEMENT_OR_SHAKING
                    rejectDetectedCount = capturedSpikes.size
                    runnableToCancel = resetAttemptLocked()
                    ignoreUntilNs = timestampNs + REJECT_COOLDOWN_MS * 1_000_000L
                } else if (absDz > decayThreshold || lateral > 1.2f) {
                    pulseDecayStartNs = -1L
                } else {
                    if (pulseDecayStartNs < 0L) {
                        pulseDecayStartNs = timestampNs
                    } else if ((timestampNs - pulseDecayStartNs) >= PULSE_DECAY_SETTLE_NS) {
                        val pulseWidthNs = pulseDecayStartNs - pulseBaseStartNs
                        val peakZ = pulsePeakAbsZ
                        val peakLat = pulsePeakLateral
                        val maxGyro = pulseMaxGyro
                        val maxJerk = pulseMaxJerk
                        val peakTs = pulsePeakNs
                        val decayTs = pulseDecayStartNs
                        val precedingQuietNs = pulsePrecedingQuietNs
                        resetPulseLocked()

                        if (pulseRejectedBroad) {
                            // Already rejected
                        } else if (gyroscopeEnabled && maxGyro > CAPTURE_GYRO_CEILING_RAD_S &&
                            (peakZ >= CAPTURE_MIN_PEAK_MPS2 || capturedSpikes.isNotEmpty())
                        ) {
                            rejectReason = BackTapCalibrationRejectReason.MOVEMENT_OR_SHAKING
                            rejectDetectedCount = capturedSpikes.size
                            runnableToCancel = resetAttemptLocked()
                            ignoreUntilNs = timestampNs + REJECT_COOLDOWN_MS * 1_000_000L
                        } else if (peakLat >= 1.6f && peakZ < CAPTURE_Z_DOMINANCE * peakLat) {
                            rejectReason = BackTapCalibrationRejectReason.SIDE_BUMP
                            rejectDetectedCount = capturedSpikes.size
                            runnableToCancel = resetAttemptLocked()
                            ignoreUntilNs = timestampNs + REJECT_COOLDOWN_MS * 1_000_000L
                        } else if (peakZ >= CAPTURE_MIN_PEAK_MPS2 &&
                            maxJerk >= CAPTURE_MIN_JERK_MPS3 &&
                            pulseWidthNs in CAPTURE_MIN_PULSE_WIDTH_NS..CAPTURE_MAX_PULSE_WIDTH_NS &&
                            peakZ >= CAPTURE_Z_DOMINANCE * peakLat
                        ) {
                            val prevSpike = capturedSpikes.lastOrNull()
                            val deltaMs = if (prevSpike != null) {
                                (peakTs - prevSpike.peakNs) / 1_000_000f
                            } else {
                                Float.MAX_VALUE
                            }
                            if (deltaMs >= MIN_BOUNCE_FLOOR_MS) {
                                val spike = CapturedSpike(
                                    peakNs = peakTs,
                                    decayNs = decayTs,
                                    peakAbsZ = peakZ,
                                    pulseWidthMs = pulseWidthNs / 1_000_000f,
                                    precedingQuietMs = precedingQuietNs / 1_000_000f,
                                    maxJerkMps3 = maxJerk,
                                )
                                capturedSpikes.add(spike)
                                lastSpikeDecayNs = decayTs
                                maxQuietRunSinceLastSpikeNs = if (quietRunStartNs >= 0L) {
                                    (timestampNs - max(quietRunStartNs, decayTs)).coerceAtLeast(0L)
                                } else {
                                    0L
                                }

                                spikeToEmitIndex = capturedSpikes.size
                                spikeToEmitPeak = peakZ

                                runnableToCancel = pendingFinalizeRunnable
                                pendingFinalizeRunnable = null
                                pendingFinalizeToken += 1L
                                scheduleToken = pendingFinalizeToken
                                scheduleDelayMs = when {
                                    capturedSpikes.size < targetTapCount -> INCOMPLETE_TIMEOUT_MS
                                    capturedSpikes.size == targetTapCount -> COMPLETE_GRACE_MS
                                    else -> OVER_COUNT_SETTLE_MS
                                }
                            }
                        } else if (peakZ >= CAPTURE_MIN_PEAK_MPS2 && pulseWidthNs > CAPTURE_MAX_PULSE_WIDTH_NS) {
                            rejectReason = BackTapCalibrationRejectReason.MOVEMENT_OR_SHAKING
                            rejectDetectedCount = capturedSpikes.size
                            runnableToCancel = resetAttemptLocked()
                            ignoreUntilNs = timestampNs + REJECT_COOLDOWN_MS * 1_000_000L
                        }
                    }
                }
            }
        }

        runnableToCancel?.let { mainHandler.removeCallbacks(it) }

        if (spikeToEmitIndex > 0) {
            val capturedCount = spikeToEmitIndex
            val capturedPeak = spikeToEmitPeak
            mainHandler.post {
                onTapSpikeDetected(capturedCount, capturedPeak)
            }
        }

        if (rejectReason != null) {
            val reason = rejectReason!!
            val detected = rejectDetectedCount
            mainHandler.post {
                onSampleRejected(reason, detected)
            }
            return
        }

        if (scheduleDelayMs > 0L) {
            val runnable = Runnable { finalizeAttempt(scheduleToken) }
            val shouldPost = synchronized(stateLock) {
                if (pendingFinalizeToken == scheduleToken && isAcceptingInput) {
                    pendingFinalizeRunnable = runnable
                    true
                } else {
                    false
                }
            }
            if (shouldPost) {
                mainHandler.postDelayed(runnable, scheduleDelayMs)
            }
        }
    }

    private fun finalizeAttempt(expectedToken: Long) {
        val spikesSnapshot: List<CapturedSpike>
        val refSample: BackTapRecordedSample?
        synchronized(stateLock) {
            if (pendingFinalizeToken != expectedToken || !isAcceptingInput) return
            pendingFinalizeRunnable = null
            pendingFinalizeToken += 1L
            spikesSnapshot = capturedSpikes.toList()
            refSample = referenceFirstSample
            capturedSpikes.clear()
            lastSpikeDecayNs = -1L
            maxQuietRunSinceLastSpikeNs = 0L
        }

        if (spikesSnapshot.isEmpty()) return

        val count = spikesSnapshot.size
        if (count < targetTapCount) {
            onSampleRejected(BackTapCalibrationRejectReason.INCOMPLETE_TAPS, count)
            return
        }
        if (count > targetTapCount) {
            onSampleRejected(BackTapCalibrationRejectReason.TOO_MANY_TAPS, count)
            return
        }

        val intervalsMs = mutableListOf<Float>()
        val quietGapsMs = mutableListOf<Float>()
        for (i in 1 until spikesSnapshot.size) {
            val interval = (spikesSnapshot[i].peakNs - spikesSnapshot[i - 1].peakNs) / 1_000_000f
            val quietGap = spikesSnapshot[i].precedingQuietMs
            if (interval < MIN_VALID_INTERVAL_MS || interval > MAX_VALID_INTERVAL_MS) {
                onSampleRejected(BackTapCalibrationRejectReason.UNEVEN_OR_SLOW_RHYTHM, count)
                return
            }
            if (quietGap < MIN_VALID_QUIET_GAP_MS) {
                onSampleRejected(BackTapCalibrationRejectReason.MOVEMENT_OR_SHAKING, count)
                return
            }
            intervalsMs.add(interval)
            quietGapsMs.add(quietGap)
        }

        // For triple-tap, verify the two intervals aren't wildly mismatched
        if (intervalsMs.size >= 2) {
            val minInt = intervalsMs.minOrNull() ?: 1f
            val maxInt = intervalsMs.maxOrNull() ?: 1f
            if (maxInt / max(minInt, 1f) > 2.8f) {
                onSampleRejected(BackTapCalibrationRejectReason.UNEVEN_OR_SLOW_RHYTHM, count)
                return
            }
        }

        val peaks = spikesSnapshot.map { it.peakAbsZ }
        val minPeak = peaks.minOrNull() ?: 1f
        val maxPeak = peaks.maxOrNull() ?: 1f
        if (maxPeak / max(minPeak, 0.1f) > 4.2f) {
            onSampleRejected(BackTapCalibrationRejectReason.UNEVEN_OR_SLOW_RHYTHM, count)
            return
        }

        val recorded = BackTapRecordedSample(
            tapPeaksMps2 = peaks,
            intervalsMs = intervalsMs,
            pulseWidthsMs = spikesSnapshot.map { it.pulseWidthMs },
            quietGapsMs = quietGapsMs,
            maxJerksMps3 = spikesSnapshot.map { it.maxJerkMps3 },
        )

        // Consistency check against Sample 1 so an accidental bump doesn't skew the average
        if (refSample != null) {
            val intRatio = max(recorded.avgIntervalMs, refSample.avgIntervalMs) /
                max(min(recorded.avgIntervalMs, refSample.avgIntervalMs), 1f)
            val peakRatio = max(recorded.avgPeakMps2, refSample.avgPeakMps2) /
                max(min(recorded.avgPeakMps2, refSample.avgPeakMps2), 0.1f)
            if (intRatio > 2.5f || peakRatio > 3.5f) {
                onSampleRejected(BackTapCalibrationRejectReason.INCONSISTENT_WITH_FIRST_SAMPLE, count)
                return
            }
        }

        onSampleCaptured(recorded)
    }

    private fun peakGyroInWindowLocked(nowNs: Long): Float {
        if (gyroCount == 0) return 0f
        var peak = 0f
        val minTimestampNs = nowNs - GYRO_WINDOW_NS
        for (i in 0 until gyroCount) {
            val ts = gyroTimestampsNs[i]
            if (ts in minTimestampNs..nowNs) {
                val mag = gyroMagnitudes[i]
                if (mag > peak) peak = mag
            }
        }
        return peak
    }

    private fun resetPulseLocked() {
        pulseActive = false
        pulseRejectedBroad = false
        pulseBaseStartNs = -1L
        pulsePeakNs = -1L
        pulsePeakAbsZ = 0f
        pulsePeakLateral = 0f
        pulseMaxJerk = 0f
        pulseMaxGyro = 0f
        pulseDecayStartNs = -1L
        pulsePrecedingQuietNs = 0L
    }

    private fun resetAttemptLocked(): Runnable? {
        resetPulseLocked()
        capturedSpikes.clear()
        lastSpikeDecayNs = -1L
        maxQuietRunSinceLastSpikeNs = 0L
        pendingFinalizeToken += 1L
        val pending = pendingFinalizeRunnable
        pendingFinalizeRunnable = null
        return pending
    }

    private fun resetAllLocked(): Runnable? {
        gyroWriteIndex = 0
        gyroCount = 0
        hasGravityEstimate = false
        gravityX = 0f
        gravityY = 0f
        gravityZ = 0f
        prevRawAccelTimestampNs = -1L
        hasPrevAccel = false
        prevAccelTimestampNs = -1L
        baseX = 0f
        baseY = 0f
        baseZ = 0f
        prevDz = 0f
        lastQuietSampleNs = -1L
        quietRunStartNs = -1L
        ignoreUntilNs = -1L
        return resetAttemptLocked()
    }
}
