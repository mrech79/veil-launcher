package com.example.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import com.example.model.BackTapCalibrationProfile
import kotlin.math.abs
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
 * Single buffered sample used for post-window calibration peak extraction.
 */
data class CalibrationCapturePoint(
    val sensorTimestampNs: Long,
    val arrivalNs: Long,
    val magnitudeMps2: Float,
    val az: Float,
)

/**
 * Detected peak marker mapped onto the normalized horizontal axis of the waveform display.
 */
data class WaveformPeakMarker(
    val xFraction: Float,
    val valueMps2: Float,
)

/**
 * Immutable display snapshot for one sensor waveform lane.
 */
data class SensorLaneSnapshot(
    val subscribed: Boolean,
    val hasRecentSignal: Boolean,
    val currentValue: Float,
    val sessionPeak: Float,
    val buckets: FloatArray,
    val maxScale: Float,
)

/**
 * Immutable telemetry snapshot consumed by the Register Tap modal at ~30 fps.
 */
data class BackTapTelemetrySnapshot(
    val linearAccel: SensorLaneSnapshot,
    val gyroscope: SensorLaneSnapshot,
    val rawAccel: SensorLaneSnapshot,
    val isCapturingWindow: Boolean,
    val isFrozen: Boolean,
    val highlightStartFraction: Float?,
    val highlightEndFraction: Float?,
    val peakMarkers: List<WaveformPeakMarker>,
) {
    companion object {
        fun empty(
            linearSubscribed: Boolean = false,
            gyroSubscribed: Boolean = false,
            rawSubscribed: Boolean = false,
        ): BackTapTelemetrySnapshot = BackTapTelemetrySnapshot(
            linearAccel = SensorLaneSnapshot(
                subscribed = linearSubscribed,
                hasRecentSignal = false,
                currentValue = 0f,
                sessionPeak = 0f,
                buckets = FloatArray(BackTapCalibrationRecorder.DISPLAY_BUCKET_COUNT) { Float.NaN },
                maxScale = BackTapCalibrationRecorder.LINEAR_MIN_SCALE,
            ),
            gyroscope = SensorLaneSnapshot(
                subscribed = gyroSubscribed,
                hasRecentSignal = false,
                currentValue = 0f,
                sessionPeak = 0f,
                buckets = FloatArray(BackTapCalibrationRecorder.DISPLAY_BUCKET_COUNT) { Float.NaN },
                maxScale = BackTapCalibrationRecorder.GYRO_MIN_SCALE,
            ),
            rawAccel = SensorLaneSnapshot(
                subscribed = rawSubscribed,
                hasRecentSignal = false,
                currentValue = 0f,
                sessionPeak = 0f,
                buckets = FloatArray(BackTapCalibrationRecorder.DISPLAY_BUCKET_COUNT) { Float.NaN },
                maxScale = BackTapCalibrationRecorder.RAW_MIN_SCALE,
            ),
            isCapturingWindow = false,
            isFrozen = false,
            highlightStartFraction = null,
            highlightEndFraction = null,
            peakMarkers = emptyList(),
        )
    }
}

/**
 * Result of post-window peak extraction on a buffered linear-acceleration capture curve.
 */
sealed class CalibrationWindowEvaluation {
    data class Accepted(
        val sample: BackTapRecordedSample,
        val peaks: List<CalibrationCapturePoint>,
    ) : CalibrationWindowEvaluation()

    data class Rejected(
        val reason: BackTapCalibrationRejectReason,
        val detectedTaps: Int,
        val peaks: List<CalibrationCapturePoint>,
    ) : CalibrationWindowEvaluation()
}

/**
 * Pure post-window peak-finder for calibration capture buffers.
 *
 * Operates solely on the buffered linear-acceleration magnitude curve without live gyro,
 * Z-dominance, or old amplitude-floor rejection gates:
 * 1. Rejects only if the entire window shows continuous vigorous shaking.
 * 2. Finds local maxima above a low adaptive noise floor.
 * 3. Applies ~110 ms non-maximum suppression debounce so mechanical rebounds never count
 *    as extra taps.
 * 4. Extracts the top [targetTapCount] peaks (2 for Double Tap, 3 for Triple Tap) and sorts
 *    them chronologically.
 */
object BackTapCalibrationPeakFinder {
    const val DEBOUNCE_WINDOW_NS = 110_000_000L
    const val LOW_NOISE_FLOOR_MIN_MPS2 = 0.55f

    fun evaluate(
        samples: List<CalibrationCapturePoint>,
        targetTapCount: Int,
    ): CalibrationWindowEvaluation {
        if (samples.size < 4) {
            return CalibrationWindowEvaluation.Rejected(
                reason = BackTapCalibrationRejectReason.INCOMPLETE_TAPS,
                detectedTaps = 0,
                peaks = emptyList(),
            )
        }

        val sortedMags = FloatArray(samples.size) { samples[it].magnitudeMps2 }.apply { sort() }
        val p25Mag = sortedMags[(sortedMags.size * 0.25f).toInt().coerceIn(0, sortedMags.lastIndex)]
        val medianMag = sortedMags[(sortedMags.size * 0.50f).toInt().coerceIn(0, sortedMags.lastIndex)]
        val maxMag = sortedMags[sortedMags.lastIndex]

        // 1) Continuous shaking check across the whole settling window
        val activeThreshold = max(0.75f, maxMag * 0.22f).coerceAtMost(1.8f)
        var activeCount = 0
        for (pt in samples) {
            if (pt.magnitudeMps2 >= activeThreshold) activeCount += 1
        }
        val activeFraction = activeCount.toFloat() / samples.size.toFloat()

        val firstTs = samples.first().sensorTimestampNs
        val lastTs = samples.last().sensorTimestampNs
        val spanNs = (lastTs - firstTs).coerceAtLeast(1L)
        val sliceSpikeThreshold = max(0.95f, maxMag * 0.35f)
        val sliceOccupied = BooleanArray(6)
        for (pt in samples) {
            if (pt.magnitudeMps2 >= sliceSpikeThreshold) {
                val sliceIdx = (((pt.sensorTimestampNs - firstTs) * 6L) / spanNs).toInt().coerceIn(0, 5)
                sliceOccupied[sliceIdx] = true
            }
        }
        val occupiedSliceCount = sliceOccupied.count { it }

        val isContinuousShaking =
            (activeFraction >= 0.58f && medianMag >= 0.90f) ||
                (occupiedSliceCount >= 6 && activeFraction >= 0.45f && medianMag >= 0.65f)
        if (isContinuousShaking) {
            return CalibrationWindowEvaluation.Rejected(
                reason = BackTapCalibrationRejectReason.MOVEMENT_OR_SHAKING,
                detectedTaps = 0,
                peaks = emptyList(),
            )
        }

        // 2) Low adaptive noise floor + local maxima extraction
        val noiseFloor = p25Mag.coerceIn(0.05f, 0.55f)
        val peakThreshold = max(LOW_NOISE_FLOOR_MIN_MPS2, noiseFloor * 2.2f).coerceAtMost(1.05f)

        val localMaxIndices = mutableListOf<Int>()
        for (i in samples.indices) {
            val cur = samples[i].magnitudeMps2
            if (cur < peakThreshold) continue
            val prev = if (i > 0) samples[i - 1].magnitudeMps2 else Float.NEGATIVE_INFINITY
            val next = if (i < samples.lastIndex) samples[i + 1].magnitudeMps2 else Float.NEGATIVE_INFINITY
            if (cur >= prev && cur >= next) {
                localMaxIndices.add(i)
            }
        }

        // 3) Height-sorted 110 ms non-maximum suppression debounce (suppresses rebounds)
        localMaxIndices.sortByDescending { samples[it].magnitudeMps2 }
        val debouncedIndices = mutableListOf<Int>()
        for (candidateIdx in localMaxIndices) {
            val candidateTs = samples[candidateIdx].sensorTimestampNs
            val overlapsExisting = debouncedIndices.any { keptIdx ->
                abs(candidateTs - samples[keptIdx].sensorTimestampNs) < DEBOUNCE_WINDOW_NS
            }
            if (!overlapsExisting) {
                debouncedIndices.add(candidateIdx)
            }
        }

        if (debouncedIndices.size < targetTapCount) {
            val partialPeaks = debouncedIndices
                .sortedBy { samples[it].sensorTimestampNs }
                .map { samples[it] }
            return CalibrationWindowEvaluation.Rejected(
                reason = BackTapCalibrationRejectReason.INCOMPLETE_TAPS,
                detectedTaps = partialPeaks.size,
                peaks = partialPeaks,
            )
        }

        // 4) Extract top N peaks by magnitude, then order chronologically
        val selectedIndices = debouncedIndices
            .take(targetTapCount)
            .sortedBy { samples[it].sensorTimestampNs }
        val selectedPeaks = selectedIndices.map { samples[it] }

        val tapPeaks = selectedPeaks.map { it.magnitudeMps2.coerceIn(0.6f, 50f) }

        val intervalsMs = mutableListOf<Float>()
        val quietGapsMs = mutableListOf<Float>()
        for (k in 1 until selectedIndices.size) {
            val prevIdx = selectedIndices[k - 1]
            val curIdx = selectedIndices[k]
            val prevPt = samples[prevIdx]
            val curPt = samples[curIdx]
            val intervalMs = ((curPt.sensorTimestampNs - prevPt.sensorTimestampNs) / 1_000_000f)
                .coerceIn(85f, 950f)
            intervalsMs.add(intervalMs)

            val valleyFloor = max(noiseFloor * 2.0f, min(prevPt.magnitudeMps2, curPt.magnitudeMps2) * 0.35f)
            var longestQuietNs = 0L
            var quietStartNs = -1L
            for (j in (prevIdx + 1) until curIdx) {
                val pt = samples[j]
                if (pt.magnitudeMps2 <= valleyFloor) {
                    if (quietStartNs < 0L) quietStartNs = pt.sensorTimestampNs
                    val runNs = (pt.sensorTimestampNs - quietStartNs).coerceAtLeast(0L)
                    if (runNs > longestQuietNs) longestQuietNs = runNs
                } else {
                    quietStartNs = -1L
                }
            }
            quietGapsMs.add((longestQuietNs / 1_000_000f).coerceIn(12f, 500f))
        }

        val pulseWidthsMs = selectedIndices.map { pIdx ->
            val peakPt = samples[pIdx]
            val decayFloor = max(noiseFloor * 1.5f, peakPt.magnitudeMps2 * 0.25f)
            var startIdx = pIdx
            while (startIdx > 0 &&
                (peakPt.sensorTimestampNs - samples[startIdx - 1].sensorTimestampNs) <= 90_000_000L &&
                samples[startIdx - 1].magnitudeMps2 >= decayFloor
            ) {
                startIdx -= 1
            }
            var endIdx = pIdx
            while (endIdx < samples.lastIndex &&
                (samples[endIdx + 1].sensorTimestampNs - peakPt.sensorTimestampNs) <= 90_000_000L &&
                samples[endIdx + 1].magnitudeMps2 >= decayFloor
            ) {
                endIdx += 1
            }
            val widthMs = (samples[endIdx].sensorTimestampNs - samples[startIdx].sensorTimestampNs) / 1_000_000f
            widthMs.coerceIn(15f, 150f)
        }

        val maxJerksMps3 = selectedIndices.map { pIdx ->
            val peakTs = samples[pIdx].sensorTimestampNs
            var maxJerk = 0f
            var j = max(1, pIdx - 12)
            val endJ = min(samples.lastIndex, pIdx + 12)
            while (j <= endJ) {
                val cur = samples[j]
                val prev = samples[j - 1]
                if (abs(cur.sensorTimestampNs - peakTs) <= 35_000_000L) {
                    val dtNs = cur.sensorTimestampNs - prev.sensorTimestampNs
                    if (dtNs in 1L..50_000_000L) {
                        val dtSec = dtNs / 1_000_000_000f
                        val zJerk = abs(cur.az - prev.az) / dtSec
                        val magJerk = abs(cur.magnitudeMps2 - prev.magnitudeMps2) / dtSec
                        maxJerk = max(maxJerk, max(zJerk, magJerk))
                    }
                }
                j += 1
            }
            maxJerk.coerceIn(25f, 450f)
        }

        return CalibrationWindowEvaluation.Accepted(
            sample = BackTapRecordedSample(
                tapPeaksMps2 = tapPeaks,
                intervalsMs = intervalsMs,
                pulseWidthsMs = pulseWidthsMs,
                quietGapsMs = quietGapsMs,
                maxJerksMps3 = maxJerksMps3,
            ),
            peaks = selectedPeaks,
        )
    }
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
                .coerceIn(0.6f, 50f)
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
 * Decoupled 200 Hz calibration recorder for guided 2-sample Back-Tap registration.
 *
 * Bypasses live walking/gyro rejection gates and old amplitude floors:
 * - Starts recording into a raw capture buffer on the first noticeable linear-acceleration spike.
 * - Keeps capturing for a fixed settling window (~1.2 s for Double Tap, ~1.5 s for Triple Tap).
 * - Evaluates the full buffered curve with [BackTapCalibrationPeakFinder] after the window closes.
 * - Maintains rolling ~2.8 s ring buffers per sensor (Linear Acceleration, Gyroscope, and optional
 *   Raw Accelerometer) for live sparkline inspection and frozen captured-window review.
 */
class BackTapCalibrationRecorder(
    context: Context,
    private val targetTapCount: Int,
    private val onTapSpikeDetected: (tapIndex: Int, peakMps2: Float) -> Unit,
    private val onSampleCaptured: (BackTapRecordedSample) -> Unit,
    private val onSampleRejected: (reason: BackTapCalibrationRejectReason, detectedTaps: Int) -> Unit,
) : SensorEventListener {

    private class SensorRingBuffer(private val capacity: Int) {
        private val timestampsNs = LongArray(capacity)
        private val values = FloatArray(capacity)
        private var writeIndex: Int = 0
        private var count: Int = 0
        var lastEventArrivalNs: Long = -1L
            private set
        var currentValue: Float = 0f
            private set
        var sessionPeak: Float = 0f
            private set

        fun append(arrivalNs: Long, value: Float) {
            timestampsNs[writeIndex] = arrivalNs
            values[writeIndex] = value
            writeIndex = (writeIndex + 1) % capacity
            if (count < capacity) count += 1
            lastEventArrivalNs = arrivalNs
            currentValue = value
            if (value > sessionPeak) sessionPeak = value
        }

        fun resetAll() {
            writeIndex = 0
            count = 0
            lastEventArrivalNs = -1L
            currentValue = 0f
            sessionPeak = 0f
        }

        fun resetSessionPeak() {
            sessionPeak = currentValue
        }

        fun buildLaneSnapshot(
            subscribed: Boolean,
            windowStartNs: Long,
            windowEndNs: Long,
            minScale: Float,
        ): SensorLaneSnapshot {
            val buckets = FloatArray(DISPLAY_BUCKET_COUNT) { Float.NaN }
            val spanNs = (windowEndNs - windowStartNs).coerceAtLeast(1L)
            var visibleMax = 0f
            for (i in 0 until count) {
                val ts = timestampsNs[i]
                if (ts in windowStartNs..windowEndNs) {
                    val idx = (((ts - windowStartNs) * DISPLAY_BUCKET_COUNT) / spanNs)
                        .toInt()
                        .coerceIn(0, DISPLAY_BUCKET_COUNT - 1)
                    val v = values[i]
                    if (buckets[idx].isNaN() || v > buckets[idx]) {
                        buckets[idx] = v
                    }
                    if (v > visibleMax) visibleMax = v
                }
            }
            val hasSignal = subscribed &&
                lastEventArrivalNs > 0L &&
                (windowEndNs - lastEventArrivalNs) <= NO_SIGNAL_TIMEOUT_NS
            return SensorLaneSnapshot(
                subscribed = subscribed,
                hasRecentSignal = hasSignal,
                currentValue = if (hasSignal) currentValue else 0f,
                sessionPeak = sessionPeak,
                buckets = buckets,
                maxScale = max(minScale, visibleMax * 1.18f),
            )
        }
    }

    companion object {
        private const val SENSOR_SAMPLING_PERIOD_US = BackTapDetector.SENSOR_SAMPLING_PERIOD_US
        private const val RING_CAPACITY = 768
        const val DISPLAY_BUCKET_COUNT = 140
        const val DISPLAY_WINDOW_NS = 2_800_000_000L
        private const val NO_SIGNAL_TIMEOUT_NS = 750_000_000L
        const val LINEAR_MIN_SCALE = 5.0f
        const val GYRO_MIN_SCALE = 4.0f
        const val RAW_MIN_SCALE = 5.0f

        private const val DOUBLE_TAP_WINDOW_MS = 1_200L
        private const val TRIPLE_TAP_WINDOW_MS = 1_500L
        private const val WINDOW_TIMER_MARGIN_MS = 60L

        private const val TRIGGER_MIN_MAG_MPS2 = 0.65f
        private const val TRIGGER_MAX_MAG_MPS2 = 1.25f
        private const val LIVE_FEEDBACK_DEBOUNCE_NS = 110_000_000L
        private const val PRE_TRIGGER_KEEP_NS = 75_000_000L
        private const val REJECT_COOLDOWN_NS = 250_000_000L
        private const val GRAVITY_LPF_TAU_SEC = 0.18f
    }

    private val captureWindowMs: Long =
        if (targetTapCount >= 3) TRIPLE_TAP_WINDOW_MS else DOUBLE_TAP_WINDOW_MS
    private val captureWindowNs: Long = captureWindowMs * 1_000_000L

    private val sensorManager: SensorManager? =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val linearAccelerationSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)

    private val rawAccelerometerSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val gyroscopeSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    val isSensorAvailable: Boolean
        get() = linearAccelerationSensor != null || rawAccelerometerSensor != null

    private val mainHandler = Handler(Looper.getMainLooper())
    private val stateLock = Any()
    private var sensorThread: HandlerThread? = null
    private var sensorHandler: Handler? = null
    private var isRunning: Boolean = false
    private var isAcceptingInput: Boolean = false

    private var linearSubscribed: Boolean = false
    private var gyroSubscribed: Boolean = false
    private var rawSubscribed: Boolean = false
    private var captureUsesRawFallback: Boolean = false

    // Per-sensor display ring buffers
    private val linearRing = SensorRingBuffer(RING_CAPACITY)
    private val gyroRing = SensorRingBuffer(RING_CAPACITY)
    private val rawRing = SensorRingBuffer(RING_CAPACITY)

    // Raw accelerometer gravity LPF state
    private var hasGravityEstimate: Boolean = false
    private var gravityX: Float = 0f
    private var gravityY: Float = 0f
    private var gravityZ: Float = 0f
    private var prevRawAccelTimestampNs: Long = -1L

    // Resting noise EMA used only for gentle capture trigger threshold
    private var restingNoiseEma: Float = 0.15f
    private var ignoreUntilArrivalNs: Long = -1L

    // Pre-trigger & active raw capture buffer
    private val preTriggerBuffer = ArrayDeque<CalibrationCapturePoint>(32)
    private val captureBuffer = ArrayList<CalibrationCapturePoint>(384)
    private var isCapturingWindow: Boolean = false
    private var captureStartArrivalNs: Long = -1L
    private var captureStartSensorNs: Long = -1L
    private var captureToken: Long = 0L
    private var pendingWindowCloseRunnable: Runnable? = null

    // Live preliminary tap dot feedback while the settling window is open
    private var liveFeedbackCount: Int = 0
    private var lastLiveFeedbackArrivalNs: Long = -1L
    private val liveFeedbackPeaks = mutableListOf<CalibrationCapturePoint>()

    // Highlight & frozen snapshot state for the waveform lanes
    private var lastWindowStartArrivalNs: Long = -1L
    private var lastWindowEndArrivalNs: Long = -1L
    private val lastWindowPeaks = mutableListOf<CalibrationCapturePoint>()
    private var frozenSnapshot: BackTapTelemetrySnapshot? = null

    fun start(referenceSample: BackTapRecordedSample? = null): Boolean {
        val manager = sensorManager ?: return false
        if (linearAccelerationSensor == null && rawAccelerometerSensor == null) return false

        var threadToQuitOnFailure: HandlerThread? = null
        val pendingToCancel: Runnable?
        val registered: Boolean

        synchronized(stateLock) {
            if (isRunning) {
                pendingToCancel = resetAttemptLocked()
                frozenSnapshot = null
                isAcceptingInput = true
                registered = true
            } else {
                pendingToCancel = resetAllLocked()
                val thread = HandlerThread("BackTapCalibrationThread").apply { start() }
                val handler = Handler(thread.looper)

                val linReg = linearAccelerationSensor?.let { sensor ->
                    runCatching {
                        manager.registerListener(this, sensor, SENSOR_SAMPLING_PERIOD_US, handler)
                    }.getOrDefault(false)
                } ?: false
                val rawReg = rawAccelerometerSensor?.let { sensor ->
                    runCatching {
                        manager.registerListener(this, sensor, SENSOR_SAMPLING_PERIOD_US, handler)
                    }.getOrDefault(false)
                } ?: false
                val gyroReg = gyroscopeSensor?.let { sensor ->
                    runCatching {
                        manager.registerListener(this, sensor, SENSOR_SAMPLING_PERIOD_US, handler)
                    }.getOrDefault(false)
                } ?: false

                if (!linReg && !rawReg) {
                    runCatching { manager.unregisterListener(this) }
                    threadToQuitOnFailure = thread
                    sensorThread = null
                    sensorHandler = null
                    linearSubscribed = false
                    gyroSubscribed = false
                    rawSubscribed = false
                    captureUsesRawFallback = false
                    isRunning = false
                    isAcceptingInput = false
                    registered = false
                } else {
                    sensorThread = thread
                    sensorHandler = handler
                    linearSubscribed = linReg
                    gyroSubscribed = gyroReg
                    rawSubscribed = rawReg
                    captureUsesRawFallback = !linReg && rawReg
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
            pendingToCancel = resetAttemptLocked()
            frozenSnapshot = null
            lastWindowStartArrivalNs = -1L
            lastWindowEndArrivalNs = -1L
            lastWindowPeaks.clear()
            isAcceptingInput = isRunning
        }
        pendingToCancel?.let { mainHandler.removeCallbacks(it) }
    }

    fun resetSessionPeaks() {
        synchronized(stateLock) {
            linearRing.resetSessionPeak()
            gyroRing.resetSessionPeak()
            rawRing.resetSessionPeak()
            frozenSnapshot = null
            lastWindowStartArrivalNs = -1L
            lastWindowEndArrivalNs = -1L
            lastWindowPeaks.clear()
        }
    }

    fun snapshotTelemetry(nowElapsedNs: Long = SystemClock.elapsedRealtimeNanos()): BackTapTelemetrySnapshot {
        synchronized(stateLock) {
            frozenSnapshot?.let { return it }
            return buildTelemetrySnapshotLocked(nowElapsedNs = nowElapsedNs, frozen = false)
        }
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
            pendingToCancel = resetAttemptLocked()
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
        if (!x.isFinite() || !y.isFinite() || !z.isFinite()) return

        val arrivalNs = SystemClock.elapsedRealtimeNanos()
        val sensorTsNs = if (event.timestamp > 0L) event.timestamp else arrivalNs

        when (event.sensor?.type) {
            Sensor.TYPE_GYROSCOPE -> {
                val omega = sqrt(x * x + y * y + z * z)
                synchronized(stateLock) {
                    gyroRing.append(arrivalNs, omega)
                }
            }
            Sensor.TYPE_LINEAR_ACCELERATION -> {
                val mag = sqrt(x * x + y * y + z * z)
                processPrimaryOrTelemetry(
                    sensorTsNs = sensorTsNs,
                    arrivalNs = arrivalNs,
                    mag = mag,
                    az = z,
                    isLinearSensor = true,
                )
            }
            Sensor.TYPE_ACCELEROMETER -> {
                processRawAccelerometer(
                    sensorTsNs = sensorTsNs,
                    arrivalNs = arrivalNs,
                    rawX = x,
                    rawY = y,
                    rawZ = z,
                )
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }

    private fun processRawAccelerometer(
        sensorTsNs: Long,
        arrivalNs: Long,
        rawX: Float,
        rawY: Float,
        rawZ: Float,
    ) {
        val deltaMag: Float
        val dz: Float
        val shouldDriveCapture: Boolean
        synchronized(stateLock) {
            if (!hasGravityEstimate) {
                gravityX = rawX
                gravityY = rawY
                gravityZ = rawZ
                hasGravityEstimate = true
                prevRawAccelTimestampNs = sensorTsNs
                rawRing.append(arrivalNs, 0f)
                return
            }
            val dtNs = (sensorTsNs - prevRawAccelTimestampNs).coerceAtLeast(1L)
            prevRawAccelTimestampNs = sensorTsNs
            val dtSec = (dtNs / 1_000_000_000f).coerceIn(0f, 0.25f)
            val alpha = GRAVITY_LPF_TAU_SEC / (GRAVITY_LPF_TAU_SEC + dtSec)
            gravityX = alpha * gravityX + (1f - alpha) * rawX
            gravityY = alpha * gravityY + (1f - alpha) * rawY
            gravityZ = alpha * gravityZ + (1f - alpha) * rawZ
            val dx = rawX - gravityX
            val dy = rawY - gravityY
            dz = rawZ - gravityZ
            deltaMag = sqrt(dx * dx + dy * dy + dz * dz)
            rawRing.append(arrivalNs, deltaMag)
            shouldDriveCapture = captureUsesRawFallback
        }
        if (shouldDriveCapture) {
            processPrimaryOrTelemetry(
                sensorTsNs = sensorTsNs,
                arrivalNs = arrivalNs,
                mag = deltaMag,
                az = dz,
                isLinearSensor = false,
            )
        }
    }

    private fun processPrimaryOrTelemetry(
        sensorTsNs: Long,
        arrivalNs: Long,
        mag: Float,
        az: Float,
        isLinearSensor: Boolean,
    ) {
        var emitFeedbackIndex = -1
        var emitFeedbackPeak = 0f
        var scheduleToken = -1L
        var finalizeNowToken = -1L
        var runnableToCancel: Runnable? = null

        synchronized(stateLock) {
            if (isLinearSensor) {
                linearRing.append(arrivalNs, mag)
            }
            val point = CalibrationCapturePoint(
                sensorTimestampNs = sensorTsNs,
                arrivalNs = arrivalNs,
                magnitudeMps2 = mag,
                az = az,
            )

            if (!isAcceptingInput || (ignoreUntilArrivalNs > 0L && arrivalNs < ignoreUntilArrivalNs)) {
                return
            }

            if (!isCapturingWindow) {
                preTriggerBuffer.addLast(point)
                while (preTriggerBuffer.isNotEmpty() &&
                    (arrivalNs - preTriggerBuffer.first().arrivalNs) > PRE_TRIGGER_KEEP_NS
                ) {
                    preTriggerBuffer.removeFirst()
                }
                if (mag < 1.0f) {
                    restingNoiseEma = restingNoiseEma * 0.92f + mag * 0.08f
                }

                val triggerThreshold = max(TRIGGER_MIN_MAG_MPS2, restingNoiseEma * 2.5f)
                    .coerceAtMost(TRIGGER_MAX_MAG_MPS2)

                if (mag >= triggerThreshold) {
                    isCapturingWindow = true
                    captureBuffer.clear()
                    captureBuffer.addAll(preTriggerBuffer)
                    captureStartArrivalNs = preTriggerBuffer.firstOrNull()?.arrivalNs ?: arrivalNs
                    captureStartSensorNs = sensorTsNs
                    captureToken += 1L
                    scheduleToken = captureToken
                    runnableToCancel = pendingWindowCloseRunnable
                    pendingWindowCloseRunnable = null

                    liveFeedbackCount = 1
                    lastLiveFeedbackArrivalNs = arrivalNs
                    liveFeedbackPeaks.clear()
                    liveFeedbackPeaks.add(point)
                    emitFeedbackIndex = 1
                    emitFeedbackPeak = mag
                }
            } else {
                captureBuffer.add(point)

                // Lightweight debounced live dot feedback while settling window is still open
                val liveThreshold = max(TRIGGER_MIN_MAG_MPS2, restingNoiseEma * 2.5f)
                    .coerceAtMost(TRIGGER_MAX_MAG_MPS2)
                if (mag >= liveThreshold) {
                    val sinceLastFeedback = arrivalNs - lastLiveFeedbackArrivalNs
                    if (sinceLastFeedback >= LIVE_FEEDBACK_DEBOUNCE_NS) {
                        liveFeedbackCount += 1
                        lastLiveFeedbackArrivalNs = arrivalNs
                        liveFeedbackPeaks.add(point)
                        if (liveFeedbackCount <= targetTapCount) {
                            emitFeedbackIndex = liveFeedbackCount
                            emitFeedbackPeak = mag
                        }
                    } else if (liveFeedbackPeaks.isNotEmpty() && mag > liveFeedbackPeaks.last().magnitudeMps2) {
                        liveFeedbackPeaks[liveFeedbackPeaks.lastIndex] = point
                    }
                }

                val elapsedArrivalNs = arrivalNs - captureStartArrivalNs
                val elapsedSensorNs = sensorTsNs - captureStartSensorNs
                if (elapsedArrivalNs >= captureWindowNs || elapsedSensorNs >= captureWindowNs) {
                    finalizeNowToken = captureToken
                    runnableToCancel = pendingWindowCloseRunnable
                    pendingWindowCloseRunnable = null
                }
            }
        }

        runnableToCancel?.let { mainHandler.removeCallbacks(it) }

        if (emitFeedbackIndex > 0) {
            val tapIdx = emitFeedbackIndex
            val tapPeak = emitFeedbackPeak
            mainHandler.post {
                onTapSpikeDetected(tapIdx, tapPeak)
            }
        }

        if (scheduleToken > 0L) {
            val expected = scheduleToken
            val closeRunnable = Runnable { finalizeCaptureWindow(expected) }
            val shouldPost = synchronized(stateLock) {
                if (captureToken == expected && isCapturingWindow && isAcceptingInput) {
                    pendingWindowCloseRunnable = closeRunnable
                    true
                } else {
                    false
                }
            }
            if (shouldPost) {
                mainHandler.postDelayed(closeRunnable, captureWindowMs + WINDOW_TIMER_MARGIN_MS)
            }
        }

        if (finalizeNowToken > 0L) {
            val expected = finalizeNowToken
            mainHandler.post {
                finalizeCaptureWindow(expected)
            }
        }
    }

    private fun finalizeCaptureWindow(expectedToken: Long) {
        val bufferedSnapshot: List<CalibrationCapturePoint>
        val windowStartArrivalNs: Long
        val windowEndArrivalNs: Long

        synchronized(stateLock) {
            if (captureToken != expectedToken || !isCapturingWindow || !isAcceptingInput) return
            isCapturingWindow = false
            pendingWindowCloseRunnable = null
            captureToken += 1L
            bufferedSnapshot = captureBuffer.toList()
            windowStartArrivalNs = captureStartArrivalNs
            windowEndArrivalNs = bufferedSnapshot.lastOrNull()?.arrivalNs
                ?: SystemClock.elapsedRealtimeNanos()
            captureBuffer.clear()
            preTriggerBuffer.clear()
            liveFeedbackCount = 0
            lastLiveFeedbackArrivalNs = -1L
            liveFeedbackPeaks.clear()
        }

        val evaluation = BackTapCalibrationPeakFinder.evaluate(
            samples = bufferedSnapshot,
            targetTapCount = targetTapCount,
        )

        when (evaluation) {
            is CalibrationWindowEvaluation.Accepted -> {
                synchronized(stateLock) {
                    lastWindowStartArrivalNs = windowStartArrivalNs
                    lastWindowEndArrivalNs = windowEndArrivalNs
                    lastWindowPeaks.clear()
                    lastWindowPeaks.addAll(evaluation.peaks)
                    // Pin a frozen telemetry snapshot so the user can inspect exact spikes & variance
                    frozenSnapshot = buildTelemetrySnapshotLocked(
                        nowElapsedNs = windowEndArrivalNs,
                        frozen = true,
                    )
                }
                onSampleCaptured(evaluation.sample)
            }
            is CalibrationWindowEvaluation.Rejected -> {
                synchronized(stateLock) {
                    lastWindowStartArrivalNs = windowStartArrivalNs
                    lastWindowEndArrivalNs = windowEndArrivalNs
                    lastWindowPeaks.clear()
                    lastWindowPeaks.addAll(evaluation.peaks)
                    ignoreUntilArrivalNs = SystemClock.elapsedRealtimeNanos() + REJECT_COOLDOWN_NS
                }
                onSampleRejected(evaluation.reason, evaluation.detectedTaps)
            }
        }
    }

    private fun buildTelemetrySnapshotLocked(
        nowElapsedNs: Long,
        frozen: Boolean,
    ): BackTapTelemetrySnapshot {
        val windowEndNs = nowElapsedNs
        val windowStartNs = nowElapsedNs - DISPLAY_WINDOW_NS

        val linearLane = linearRing.buildLaneSnapshot(
            subscribed = linearSubscribed,
            windowStartNs = windowStartNs,
            windowEndNs = windowEndNs,
            minScale = LINEAR_MIN_SCALE,
        )
        val gyroLane = gyroRing.buildLaneSnapshot(
            subscribed = gyroSubscribed,
            windowStartNs = windowStartNs,
            windowEndNs = windowEndNs,
            minScale = GYRO_MIN_SCALE,
        )
        val rawLane = rawRing.buildLaneSnapshot(
            subscribed = rawSubscribed,
            windowStartNs = windowStartNs,
            windowEndNs = windowEndNs,
            minScale = RAW_MIN_SCALE,
        )

        var hlStart: Float? = null
        var hlEnd: Float? = null
        if (isCapturingWindow && captureStartArrivalNs > 0L) {
            hlStart = ((captureStartArrivalNs - windowStartNs).toFloat() / DISPLAY_WINDOW_NS).coerceIn(0f, 1f)
            hlEnd = 1f
        } else if (lastWindowEndArrivalNs > windowStartNs && lastWindowStartArrivalNs > 0L) {
            val s = ((lastWindowStartArrivalNs - windowStartNs).toFloat() / DISPLAY_WINDOW_NS).coerceIn(0f, 1f)
            val e = ((lastWindowEndArrivalNs - windowStartNs).toFloat() / DISPLAY_WINDOW_NS).coerceIn(0f, 1f)
            if (e > s + 0.01f) {
                hlStart = s
                hlEnd = e
            }
        }

        val activePeaksSource = if (isCapturingWindow) liveFeedbackPeaks else lastWindowPeaks
        val markers = activePeaksSource.mapNotNull { pt ->
            if (pt.arrivalNs in windowStartNs..windowEndNs) {
                val frac = ((pt.arrivalNs - windowStartNs).toFloat() / DISPLAY_WINDOW_NS).coerceIn(0f, 1f)
                WaveformPeakMarker(xFraction = frac, valueMps2 = pt.magnitudeMps2)
            } else {
                null
            }
        }

        return BackTapTelemetrySnapshot(
            linearAccel = linearLane,
            gyroscope = gyroLane,
            rawAccel = rawLane,
            isCapturingWindow = isCapturingWindow,
            isFrozen = frozen,
            highlightStartFraction = hlStart,
            highlightEndFraction = hlEnd,
            peakMarkers = markers,
        )
    }

    private fun resetAttemptLocked(): Runnable? {
        isCapturingWindow = false
        captureStartArrivalNs = -1L
        captureStartSensorNs = -1L
        captureBuffer.clear()
        preTriggerBuffer.clear()
        liveFeedbackCount = 0
        lastLiveFeedbackArrivalNs = -1L
        liveFeedbackPeaks.clear()
        captureToken += 1L
        val pending = pendingWindowCloseRunnable
        pendingWindowCloseRunnable = null
        return pending
    }

    private fun resetAllLocked(): Runnable? {
        linearRing.resetAll()
        gyroRing.resetAll()
        rawRing.resetAll()
        hasGravityEstimate = false
        gravityX = 0f
        gravityY = 0f
        gravityZ = 0f
        prevRawAccelTimestampNs = -1L
        restingNoiseEma = 0.15f
        ignoreUntilArrivalNs = -1L
        lastWindowStartArrivalNs = -1L
        lastWindowEndArrivalNs = -1L
        lastWindowPeaks.clear()
        frozenSnapshot = null
        return resetAttemptLocked()
    }
}
