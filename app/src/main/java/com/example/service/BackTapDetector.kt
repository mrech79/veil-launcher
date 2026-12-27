package com.example.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.model.BackTapCalibrationProfile
import com.example.model.BackTapDefaults
import com.example.model.BackTapTolerance
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Compact snapshot of a live tap evaluation passed from [BackTapSignalProcessor] to callers
 * and (when debug logging is enabled) to [BackTapDebugLog].
 */
data class BackTapEvalTelemetry(
    val peakMagMps2: Float,
    val minPeakFloorMps2: Float,
    val intervalMs: Long?,
    val peakGyroRadPerSec: Float,
    val tolerance: BackTapTolerance,
    val gesture: BackTapDebugGesture,
    val zRatio: Float = 0f,
    val pulseWidthMs: Long? = null,
)

/**
 * Pure diagnostic record emitted by [BackTapSignalProcessor] when a candidate tap attempt
 * fails one of the runtime guards or rhythm checks.
 */
data class BackTapDebugRecord(
    val telemetry: BackTapEvalTelemetry,
    val verdict: BackTapDebugVerdict,
    val reason: String,
)

/**
 * Pure, timestamp-driven signal processor for back-of-phone double-tap and triple-tap detection.
 *
 * Operates directly on nanosecond-stamped linear acceleration `(timestampNs, ax, ay, az)` (or
 * raw accelerometer samples via an internal high-pass gravity estimator) and gyroscope
 * `(timestampNs, gx, gy, gz)` streams without Android [SensorEvent] coupling.
 *
 * Measures 3D linear-acceleration magnitude `sqrt(ΔX² + ΔY² + ΔZ²)` to match the exact signal
 * recorded by [BackTapCalibrationRecorder], applying:
 * - A one-sided minimum peak floor (derived from the calibrated profile with a safe lower margin;
 *   tapping harder is never penalized).
 * - Asymmetric widened inter-tap timing bounds that tolerate natural grip and cadence drift.
 * - False-positive guards scaled by [BackTapTolerance] (`Strict` / `Balanced` / `Relaxed`):
 *   1. **Gyroscope Rotation Ceiling:** Blocks impulses during wrist flips/twists.
 *   2. **Walking / Sustained Motion Lockout:** Inspects pre-tap ambient linear-acceleration
 *      activity (excluding tap impulses) to suppress walking/shaking without self-blocking taps.
 *   3. **Refractory Spacing:** Post-fire cooldown scaled by tolerance.
 *   4. **Gentle Z-Ratio & Pulse Sanity:** Rejects pure side-edge bumps and very broad pushes
 *      without choking crisp back taps.
 */
class BackTapSignalProcessor(
    initialDoubleProfile: BackTapCalibrationProfile? = null,
    initialTripleProfile: BackTapCalibrationProfile? = null,
    initialTolerance: BackTapTolerance = BackTapTolerance.BALANCED,
    initialWaitForTripleTap: Boolean = false,
    initialGyroscopeEnabled: Boolean = true,
) {
    enum class TapEvent {
        NONE,
        PENDING_DOUBLE_TAP,
        DOUBLE_TAP,
        TRIPLE_TAP,
    }

    data class EffectiveGestureSpec(
        val minPeakMps2: Float,
        val minJerkMps3: Float,
        val maxPulseWidthNs: Long,
        val minQuietValleyNs: Long,
        val minIntervalNs: Long,
        val maxIntervalNs: Long,
    ) {
        val maxIntervalMs: Long get() = maxIntervalNs / 1_000_000L
    }

    data class SampleResult(
        val event: TapEvent,
        val cancelPendingDoubleTap: Boolean = false,
        val telemetry: BackTapEvalTelemetry? = null,
        val debugRejection: BackTapDebugRecord? = null,
    )

    companion object {
        const val GYRO_WINDOW_NS = 120_000_000L
        private const val GYRO_FUTURE_SLACK_NS = 25_000_000L

        const val PULSE_DECAY_SETTLE_NS = 15_000_000L
        const val TRIPLE_TAP_CONFIRM_GRACE_MS = 80L
        const val COOLDOWN_MS = 800L
        const val SCREEN_TOUCH_SUPPRESSION_WINDOW_MS = 120L

        private const val GYRO_BUFFER_CAPACITY = 64
        private const val MOTION_BUCKET_COUNT = 24
        private const val MOTION_BUCKET_DURATION_NS = 25_000_000L
        private const val MOTION_LOOKBACK_START_NS = 560_000_000L
        private const val MOTION_LOOKBACK_END_NS = 45_000_000L
        private const val MOTION_MIN_AMBIENT_BUCKETS = 8
        private const val MOTION_ACTIVE_BUCKET_FLOOR_MPS2 = 0.70f

        private const val BASELINE_EMA_TAU_SEC = 0.25f
        private const val GRAVITY_LPF_TAU_SEC = 0.18f
        private const val MAX_SAMPLE_GAP_NS = 250_000_000L
        private const val MAX_PREV_QUIET_BACKTRACK_NS = 25_000_000L
        private const val BROAD_BASELINE_RESUME_NS = 150_000_000L
        private const val DEBUG_SOFT_ATTEMPT_MIN_MPS2 = 2.50f

        /**
         * Resolves effective runtime thresholds using asymmetric bounds on top of [profile],
         * or safe built-in defaults when uncalibrated.
         */
        fun resolveSpec(
            profile: BackTapCalibrationProfile?,
            tolerance: BackTapTolerance,
            expectedTapCount: Int,
        ): EffectiveGestureSpec {
            val validProfile = profile?.takeIf { it.isValidFor(expectedTapCount) }
            if (validProfile != null) {
                val minPeak = (validProfile.minPeakMps2 * tolerance.peakFloorFactor)
                    .coerceIn(tolerance.minPeakFloorClampMps2, 12.0f)

                val avgInterval = validProfile.avgIntervalMs
                val minIntervalMs = (avgInterval * tolerance.minIntervalFactor)
                    .coerceIn(tolerance.minIntervalFloorMs, 240f)
                val maxIntervalMs = max(
                    avgInterval * tolerance.maxIntervalFactor,
                    avgInterval + tolerance.maxIntervalBonusMs,
                ).coerceIn(minIntervalMs + 180f, tolerance.maxIntervalCapMs)

                return EffectiveGestureSpec(
                    minPeakMps2 = minPeak,
                    minJerkMps3 = tolerance.minJerkMps3,
                    maxPulseWidthNs = tolerance.maxPulseWidthMs * 1_000_000L,
                    minQuietValleyNs = tolerance.minQuietValleyMs * 1_000_000L,
                    minIntervalNs = (minIntervalMs * 1_000_000f).toLong(),
                    maxIntervalNs = (maxIntervalMs * 1_000_000f).toLong(),
                )
            }

            val defaultPeak = (BackTapDefaults.DEFAULT_PEAK_BASELINE_MPS2 * tolerance.peakFloorFactor)
                .coerceIn(tolerance.minPeakFloorClampMps2, 6.0f)

            return EffectiveGestureSpec(
                minPeakMps2 = defaultPeak,
                minJerkMps3 = tolerance.minJerkMps3,
                maxPulseWidthNs = tolerance.maxPulseWidthMs * 1_000_000L,
                minQuietValleyNs = tolerance.minQuietValleyMs * 1_000_000L,
                minIntervalNs = tolerance.defaultMinIntervalMs * 1_000_000L,
                maxIntervalNs = tolerance.defaultMaxIntervalMs * 1_000_000L,
            )
        }
    }

    @Volatile
    var doubleTapProfile: BackTapCalibrationProfile? = initialDoubleProfile?.takeIf { it.isValidFor(2) }
        set(value) {
            field = value?.takeIf { it.isValidFor(2) }
        }

    @Volatile
    var tripleTapProfile: BackTapCalibrationProfile? = initialTripleProfile?.takeIf { it.isValidFor(3) }
        set(value) {
            field = value?.takeIf { it.isValidFor(3) }
        }

    @Volatile
    var tolerance: BackTapTolerance = initialTolerance

    @Volatile
    var waitForTripleTap: Boolean = initialWaitForTripleTap

    @Volatile
    var gyroscopeEnabled: Boolean = initialGyroscopeEnabled

    @Volatile
    var lastScreenTouchMs: Long = -1L

    // Rolling gyroscope ring buffer (zero per-sample allocations)
    private val gyroTimestampsNs = LongArray(GYRO_BUFFER_CAPACITY)
    private val gyroMagnitudes = FloatArray(GYRO_BUFFER_CAPACITY)
    private var gyroWriteIndex: Int = 0
    private var gyroCount: Int = 0

    // Rolling ambient motion buckets (25 ms buckets over ~600 ms, excluding tap pulses)
    private val motionBucketEndNs = LongArray(MOTION_BUCKET_COUNT)
    private val motionBucketMaxMag = FloatArray(MOTION_BUCKET_COUNT)
    private val motionBucketHasTap = BooleanArray(MOTION_BUCKET_COUNT)
    private var motionBucketWriteIndex: Int = 0
    private var motionBucketCount: Int = 0
    private var curBucketStartNs: Long = -1L
    private var curBucketMaxMag: Float = 0f
    private var curBucketHasTap: Boolean = false
    private var motionLockoutUntilNs: Long = -1L

    // Raw accelerometer fallback gravity estimator
    private var hasGravityEstimate: Boolean = false
    private var gravityX: Float = 0f
    private var gravityY: Float = 0f
    private var gravityZ: Float = 0f
    private var prevRawAccelTimestampNs: Long = -1L

    // Slow baseline estimator for linear acceleration
    private var hasPrevAccel: Boolean = false
    private var prevAccelTimestampNs: Long = -1L
    private var baseX: Float = 0f
    private var baseY: Float = 0f
    private var baseZ: Float = 0f
    private var prevDz: Float = 0f
    private var prevMag: Float = 0f

    // Candidate pulse state
    private var pulseActive: Boolean = false
    private var pulseRejectedBroad: Boolean = false
    private var pulseBaseStartNs: Long = -1L
    private var pulsePeakNs: Long = -1L
    private var pulsePeakMag: Float = 0f
    private var pulsePeakAbsZ: Float = 0f
    private var pulseMaxJerk: Float = 0f
    private var pulseMaxGyro: Float = 0f
    private var pulseDecayStartNs: Long = -1L
    private var pulsePrecedingQuietNs: Long = 0L

    // Quiet valley tracking
    private var lastQuietSampleNs: Long = -1L
    private var quietRunStartNs: Long = -1L
    private var maxQuietRunSinceLastTapNs: Long = 0L
    private var lastTapDecayNs: Long = -1L

    // Multi-tap rhythm state (primitive fields to avoid per-sample allocations)
    private var firstTapPeakNs: Long = -1L
    private var firstTapPeakMag: Float = 0f
    private var firstTapJerk: Float = 0f
    private var firstTapPulseWidthNs: Long = 0L
    private var firstTapGyro: Float = 0f
    private var firstTapZRatio: Float = 0f

    private var secondTapPeakNs: Long = -1L
    private var secondTapPeakMag: Float = 0f
    private var secondTapJerk: Float = 0f
    private var secondTapPulseWidthNs: Long = 0L
    private var secondTapGyro: Float = 0f
    private var secondTapZRatio: Float = 0f
    private var secondTapIntervalFromFirstNs: Long = 0L
    private var secondTapQuietGapNs: Long = 0L
    private var pendingDoubleTapQualified: Boolean = false
    private var pendingDoubleTapTelemetry: BackTapEvalTelemetry? = null

    private var cooldownUntilNs: Long = -1L

    fun currentTripleWaitWindowMs(): Long {
        val tripleSpec = resolveSpec(tripleTapProfile, tolerance, expectedTapCount = 3)
        return tripleSpec.maxIntervalMs
    }

    fun resetSequenceOnly() {
        clearSequenceState()
    }

    fun reset() {
        gyroWriteIndex = 0
        gyroCount = 0

        motionBucketWriteIndex = 0
        motionBucketCount = 0
        curBucketStartNs = -1L
        curBucketMaxMag = 0f
        curBucketHasTap = false
        motionLockoutUntilNs = -1L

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
        prevMag = 0f

        resetPulseState()
        clearSequenceState()
        cooldownUntilNs = -1L
    }

    fun onGyroscopeSample(timestampNs: Long, gx: Float, gy: Float, gz: Float) {
        if (!gx.isFinite() || !gy.isFinite() || !gz.isFinite()) {
            return
        }
        val omega = sqrt(gx * gx + gy * gy + gz * gz)
        gyroTimestampsNs[gyroWriteIndex] = timestampNs
        gyroMagnitudes[gyroWriteIndex] = omega
        gyroWriteIndex = (gyroWriteIndex + 1) % GYRO_BUFFER_CAPACITY
        if (gyroCount < GYRO_BUFFER_CAPACITY) {
            gyroCount += 1
        }
    }

    /**
     * Processes a raw [Sensor.TYPE_ACCELEROMETER] sample (including gravity) by applying a
     * first-order high-pass filter before running the full back-tap gate pipeline.
     */
    fun onRawAccelerometerSample(
        timestampNs: Long,
        ax: Float,
        ay: Float,
        az: Float,
    ): SampleResult {
        if (!ax.isFinite() || !ay.isFinite() || !az.isFinite()) {
            return SampleResult(event = TapEvent.NONE)
        }
        if (!hasGravityEstimate) {
            gravityX = ax
            gravityY = ay
            gravityZ = az
            hasGravityEstimate = true
            prevRawAccelTimestampNs = timestampNs
            return onLinearAccelerationSample(timestampNs, 0f, 0f, 0f)
        }
        val dtNs = timestampNs - prevRawAccelTimestampNs
        if (dtNs <= 0L) {
            return SampleResult(event = TapEvent.NONE)
        }
        prevRawAccelTimestampNs = timestampNs
        val dtSec = (dtNs / 1_000_000_000f).coerceIn(0f, 0.25f)
        val alpha = GRAVITY_LPF_TAU_SEC / (GRAVITY_LPF_TAU_SEC + dtSec)
        gravityX = alpha * gravityX + (1f - alpha) * ax
        gravityY = alpha * gravityY + (1f - alpha) * ay
        gravityZ = alpha * gravityZ + (1f - alpha) * az
        return onLinearAccelerationSample(
            timestampNs = timestampNs,
            ax = ax - gravityX,
            ay = ay - gravityY,
            az = az - gravityZ,
        )
    }

    /**
     * Processes a linear acceleration sample `(timestampNs, ax, ay, az)` in m/s^2.
     */
    fun onLinearAccelerationSample(
        timestampNs: Long,
        ax: Float,
        ay: Float,
        az: Float,
    ): SampleResult {
        if (!ax.isFinite() || !ay.isFinite() || !az.isFinite()) {
            return SampleResult(event = TapEvent.NONE)
        }

        if (!hasPrevAccel) {
            hasPrevAccel = true
            prevAccelTimestampNs = timestampNs
            baseX = ax
            baseY = ay
            baseZ = az
            prevDz = 0f
            prevMag = 0f
            lastQuietSampleNs = timestampNs
            quietRunStartNs = timestampNs
            return SampleResult(event = TapEvent.NONE)
        }

        val dtNs = timestampNs - prevAccelTimestampNs
        if (dtNs <= 0L) {
            return SampleResult(event = TapEvent.NONE)
        }
        prevAccelTimestampNs = timestampNs

        val activeTolerance = tolerance
        val tripleEnabled = waitForTripleTap
        val doubleSpec = resolveSpec(doubleTapProfile, activeTolerance, expectedTapCount = 2)
        val tripleSpec = if (tripleEnabled) {
            resolveSpec(tripleTapProfile, activeTolerance, expectedTapCount = 3)
        } else {
            null
        }

        if (dtNs > MAX_SAMPLE_GAP_NS) {
            baseX = ax
            baseY = ay
            baseZ = az
            prevDz = 0f
            prevMag = 0f
            resetPulseState()
            lastQuietSampleNs = timestampNs
            quietRunStartNs = timestampNs
            val expired = checkPendingDoubleTapExpiry(timestampNs, tripleSpec, activeTolerance)
            return expired
        }

        val candidatePeakFloor = if (tripleSpec != null) {
            min(doubleSpec.minPeakMps2, tripleSpec.minPeakMps2)
        } else {
            doubleSpec.minPeakMps2
        }
        val maxAllowedPulseWidthNs = if (tripleSpec != null) {
            max(doubleSpec.maxPulseWidthNs, tripleSpec.maxPulseWidthNs)
        } else {
            doubleSpec.maxPulseWidthNs
        }
        val gyroCeiling = activeTolerance.gyroCeilingRadPerSec
        val minZRatio = activeTolerance.minZRatio
        val onsetThreshold = (candidatePeakFloor * 0.28f).coerceIn(0.42f, 1.40f)

        val dx = ax - baseX
        val dy = ay - baseY
        val dz = az - baseZ
        val absDz = abs(dz)
        val mag = sqrt(dx * dx + dy * dy + dz * dz)

        val dtSec = dtNs / 1_000_000_000f
        val instantJerk = if (dtSec <= 0.05f) {
            max(abs(dz - prevDz) / dtSec, abs(mag - prevMag) / dtSec)
        } else {
            0f
        }
        prevDz = dz
        prevMag = mag

        val currentPeakGyro = if (gyroscopeEnabled) peakGyroInWindow(timestampNs) else 0f

        // Record ambient motion bucket (tagging tap-active buckets so taps never self-lockout)
        recordMotionBucket(timestampNs = timestampNs, mag = mag, isTapActive = pulseActive)

        val isQuietSample = mag <= onsetThreshold
        if (isQuietSample) {
            if (quietRunStartNs < 0L) {
                quietRunStartNs = timestampNs
            }
            lastQuietSampleNs = timestampNs
            if (firstTapPeakNs >= 0L && !pulseActive) {
                val valleyStart = if (lastTapDecayNs >= 0L) {
                    max(quietRunStartNs, lastTapDecayNs)
                } else {
                    quietRunStartNs
                }
                val runNs = (timestampNs - valleyStart).coerceAtLeast(0L)
                if (runNs > maxQuietRunSinceLastTapNs) {
                    maxQuietRunSinceLastTapNs = runNs
                }
            }
        } else {
            quietRunStartNs = -1L
        }

        // Track slow baseline only when quiet (or recovering from a sustained broad offset)
        val allowBaselineUpdate = (!pulseActive && isQuietSample) ||
            (pulseRejectedBroad && pulseBaseStartNs >= 0L && (timestampNs - pulseBaseStartNs) >= BROAD_BASELINE_RESUME_NS)
        if (allowBaselineUpdate) {
            val alpha = BASELINE_EMA_TAU_SEC / (BASELINE_EMA_TAU_SEC + dtSec)
            baseX = alpha * baseX + (1f - alpha) * ax
            baseY = alpha * baseY + (1f - alpha) * ay
            baseZ = alpha * baseZ + (1f - alpha) * az
        }

        var confirmedTapPeakMag = 0f
        var confirmedTapPeakNs = -1L
        var confirmedTapDecayNs = -1L
        var confirmedTapJerk = 0f
        var confirmedTapPulseWidthNs = 0L
        var confirmedPrecedingQuietNs = 0L
        var confirmedTapGyro = 0f
        var confirmedTapZRatio = 0f
        var pulseDebugRejection: BackTapDebugRecord? = null

        if (!pulseActive) {
            if (mag > onsetThreshold) {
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
                pulsePeakMag = mag
                pulsePeakAbsZ = absDz
                pulseMaxJerk = instantJerk
                pulseMaxGyro = currentPeakGyro
                pulseDecayStartNs = -1L
                pulsePrecedingQuietNs = maxQuietRunSinceLastTapNs
            }
        } else {
            val decayThreshold = max(onsetThreshold, pulsePeakMag * 0.25f).coerceAtMost(3.0f)
            if (pulseRejectedBroad) {
                pulseMaxGyro = max(pulseMaxGyro, currentPeakGyro)
                if (mag > pulsePeakMag) {
                    pulsePeakMag = mag
                }
                if (absDz > pulsePeakAbsZ) {
                    pulsePeakAbsZ = absDz
                }
                if (mag <= decayThreshold) {
                    if (pulseDecayStartNs < 0L) {
                        pulseDecayStartNs = timestampNs
                    } else if ((timestampNs - pulseDecayStartNs) >= PULSE_DECAY_SETTLE_NS) {
                        if (pulsePeakMag >= candidatePeakFloor * 0.75f) {
                            val broadZRatio = if (pulsePeakMag > 0.001f) {
                                (pulsePeakAbsZ / pulsePeakMag).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            val broadPulseWidthMs = (pulseDecayStartNs - pulseBaseStartNs).coerceAtLeast(0L) / 1_000_000L
                            pulseDebugRejection = BackTapDebugRecord(
                                telemetry = BackTapEvalTelemetry(
                                    peakMagMps2 = pulsePeakMag,
                                    minPeakFloorMps2 = doubleSpec.minPeakMps2,
                                    intervalMs = pendingIntervalMsForDebug(pulsePeakNs),
                                    peakGyroRadPerSec = pulseMaxGyro,
                                    tolerance = activeTolerance,
                                    gesture = targetGestureForDebug(),
                                    zRatio = broadZRatio,
                                    pulseWidthMs = broadPulseWidthMs,
                                ),
                                verdict = BackTapDebugVerdict.FAIL,
                                reason = "Broad motion",
                            )
                        }
                        resetPulseState()
                    }
                } else {
                    pulseDecayStartNs = -1L
                }
            } else {
                pulseMaxGyro = max(pulseMaxGyro, currentPeakGyro)
                pulseMaxJerk = max(pulseMaxJerk, instantJerk)
                if (mag > decayThreshold) {
                    pulseDecayStartNs = -1L
                    if (mag > pulsePeakMag) {
                        pulsePeakMag = mag
                        pulsePeakNs = timestampNs
                    }
                    if (absDz > pulsePeakAbsZ) {
                        pulsePeakAbsZ = absDz
                    }
                    if ((timestampNs - pulseBaseStartNs) > maxAllowedPulseWidthNs) {
                        pulseRejectedBroad = true
                    }
                } else {
                    if (pulseDecayStartNs < 0L) {
                        pulseDecayStartNs = timestampNs
                        if ((pulseDecayStartNs - pulseBaseStartNs) > maxAllowedPulseWidthNs) {
                            pulseRejectedBroad = true
                        }
                    } else if ((timestampNs - pulseDecayStartNs) >= PULSE_DECAY_SETTLE_NS) {
                        val pulseWidthNs = (pulseDecayStartNs - pulseBaseStartNs).coerceAtLeast(0L)
                        val touchMs = lastScreenTouchMs
                        val spikeTimestampMs = pulsePeakNs / 1_000_000L
                        val screenTouchDeltaMs = if (touchMs >= 0L) {
                            abs(spikeTimestampMs - touchMs)
                        } else {
                            Long.MAX_VALUE
                        }
                        val passesScreenTouch = screenTouchDeltaMs > SCREEN_TOUCH_SUPPRESSION_WINDOW_MS
                        val isWalkingMotion = evaluateMotionLockout(
                            nowNs = timestampNs,
                            pulseStartNs = pulseBaseStartNs,
                            tolerance = activeTolerance,
                        )
                        val passesMotion = !isWalkingMotion
                        val passesGyro = !gyroscopeEnabled || pulseMaxGyro <= gyroCeiling
                        val zRatio = if (pulsePeakMag > 0.001f) pulsePeakAbsZ / pulsePeakMag else 0f
                        val passesZRatio = zRatio >= minZRatio
                        val passesPeak = pulsePeakMag >= candidatePeakFloor
                        val matchesDoubleSpike = spikeMatchesSpec(
                            peakMag = pulsePeakMag,
                            jerk = pulseMaxJerk,
                            pulseWidthNs = pulseWidthNs,
                            spec = doubleSpec,
                        )
                        val matchesTripleSpike = tripleSpec != null && spikeMatchesSpec(
                            peakMag = pulsePeakMag,
                            jerk = pulseMaxJerk,
                            pulseWidthNs = pulseWidthNs,
                            spec = tripleSpec,
                        )

                        if (passesScreenTouch && passesMotion && passesGyro && passesZRatio && (matchesDoubleSpike || matchesTripleSpike)) {
                            confirmedTapPeakMag = pulsePeakMag
                            confirmedTapPeakNs = pulsePeakNs
                            confirmedTapDecayNs = pulseDecayStartNs
                            confirmedTapJerk = pulseMaxJerk
                            confirmedTapPulseWidthNs = pulseWidthNs
                            confirmedPrecedingQuietNs = pulsePrecedingQuietNs
                            confirmedTapGyro = pulseMaxGyro
                            confirmedTapZRatio = zRatio.coerceIn(0f, 1f)
                        } else if (pulsePeakMag >= DEBUG_SOFT_ATTEMPT_MIN_MPS2) {
                            val activeFloor = if (secondTapPeakNs >= 0L && tripleSpec != null) {
                                tripleSpec.minPeakMps2
                            } else {
                                doubleSpec.minPeakMps2
                            }
                            val rejectReason = when {
                                !passesScreenTouch -> "Blocked by screen tap (${screenTouchDeltaMs}ms)"
                                !passesGyro -> "Blocked by gyro"
                                !passesMotion -> "Blocked by motion"
                                !passesPeak -> "Too soft"
                                !passesZRatio -> "Side bump"
                                pulseWidthNs > maxAllowedPulseWidthNs -> "Broad motion"
                                else -> "Soft rise"
                            }
                            pulseDebugRejection = BackTapDebugRecord(
                                telemetry = BackTapEvalTelemetry(
                                    peakMagMps2 = pulsePeakMag,
                                    minPeakFloorMps2 = activeFloor,
                                    intervalMs = pendingIntervalMsForDebug(pulsePeakNs),
                                    peakGyroRadPerSec = pulseMaxGyro,
                                    tolerance = activeTolerance,
                                    gesture = targetGestureForDebug(),
                                    zRatio = zRatio.coerceIn(0f, 1f),
                                    pulseWidthMs = pulseWidthNs / 1_000_000L,
                                ),
                                verdict = BackTapDebugVerdict.FAIL,
                                reason = rejectReason,
                            )
                        }
                        resetPulseState()
                    }
                }
            }
        }

        // Handle pending double-tap expiry while waiting for a possible 3rd tap
        if (confirmedTapPeakNs < 0L) {
            if (!pulseActive) {
                val expired = checkPendingDoubleTapExpiry(timestampNs, tripleSpec, activeTolerance)
                if (expired.event == TapEvent.DOUBLE_TAP) {
                    return expired
                }
            }
            val maxFirstWaitNs = if (tripleSpec != null) {
                max(doubleSpec.maxIntervalNs, tripleSpec.maxIntervalNs)
            } else {
                doubleSpec.maxIntervalNs
            }
            if (secondTapPeakNs < 0L &&
                firstTapPeakNs >= 0L &&
                !pulseActive &&
                (timestampNs - firstTapPeakNs) > maxFirstWaitNs
            ) {
                firstTapPeakNs = -1L
            }
            return SampleResult(
                event = TapEvent.NONE,
                debugRejection = pulseDebugRejection,
            )
        }

        return processConfirmedTap(
            confirmTimestampNs = timestampNs,
            tapPeakNs = confirmedTapPeakNs,
            tapDecayNs = confirmedTapDecayNs,
            tapPeakMag = confirmedTapPeakMag,
            tapJerk = confirmedTapJerk,
            tapPulseWidthNs = confirmedTapPulseWidthNs,
            tapGyro = confirmedTapGyro,
            tapZRatio = confirmedTapZRatio,
            precedingQuietNs = confirmedPrecedingQuietNs,
            doubleSpec = doubleSpec,
            tripleSpec = tripleSpec,
            activeTolerance = activeTolerance,
        )
    }

    /**
     * Expires a pending double-tap when the platform fallback timer fires without further samples.
     * Returns true if a qualified pending double-tap was active and should now fire.
     */
    fun forceExpirePendingDoubleTap(): Boolean =
        forceExpirePendingDoubleTapWithTelemetry() != null

    /**
     * Expires a pending double-tap and returns its telemetry snapshot if qualified to fire.
     */
    fun forceExpirePendingDoubleTapWithTelemetry(): BackTapEvalTelemetry? {
        if (secondTapPeakNs < 0L) return null
        val shouldFireDouble = pendingDoubleTapQualified
        val savedTelemetry = pendingDoubleTapTelemetry
        val activeTolerance = tolerance
        val tripleSpec = resolveSpec(tripleTapProfile, activeTolerance, expectedTapCount = 3)
        val expiredEndNs = max(prevAccelTimestampNs, secondTapPeakNs + tripleSpec.maxIntervalNs)
        clearSequenceState()
        if (shouldFireDouble) {
            cooldownUntilNs = expiredEndNs + activeTolerance.refractoryCooldownMs * 1_000_000L
            return savedTelemetry ?: BackTapEvalTelemetry(
                peakMagMps2 = 0f,
                minPeakFloorMps2 = resolveSpec(doubleTapProfile, activeTolerance, 2).minPeakMps2,
                intervalMs = null,
                peakGyroRadPerSec = 0f,
                tolerance = activeTolerance,
                gesture = BackTapDebugGesture.DOUBLE,
            )
        }
        return null
    }

    private fun spikeMatchesSpec(
        peakMag: Float,
        jerk: Float,
        pulseWidthNs: Long,
        spec: EffectiveGestureSpec,
    ): Boolean {
        return peakMag >= spec.minPeakMps2 &&
            jerk >= spec.minJerkMps3 &&
            pulseWidthNs <= spec.maxPulseWidthNs
    }

    private fun processConfirmedTap(
        confirmTimestampNs: Long,
        tapPeakNs: Long,
        tapDecayNs: Long,
        tapPeakMag: Float,
        tapJerk: Float,
        tapPulseWidthNs: Long,
        tapGyro: Float,
        tapZRatio: Float,
        precedingQuietNs: Long,
        doubleSpec: EffectiveGestureSpec,
        tripleSpec: EffectiveGestureSpec?,
        activeTolerance: BackTapTolerance,
    ): SampleResult {
        val refractoryNs = activeTolerance.refractoryCooldownMs * 1_000_000L

        // First check if an existing pending double-tap expired before this tap's peak
        if (secondTapPeakNs >= 0L && tripleSpec != null &&
            (tapPeakNs - secondTapPeakNs) > tripleSpec.maxIntervalNs
        ) {
            val shouldFireDouble = pendingDoubleTapQualified
            val savedTelemetry = pendingDoubleTapTelemetry
            val expiredEndNs = secondTapPeakNs + tripleSpec.maxIntervalNs
            clearSequenceState()
            if (shouldFireDouble) {
                cooldownUntilNs = expiredEndNs + refractoryNs
                return SampleResult(
                    event = TapEvent.DOUBLE_TAP,
                    cancelPendingDoubleTap = true,
                    telemetry = savedTelemetry,
                )
            }
        }

        if (cooldownUntilNs >= 0L && confirmTimestampNs < cooldownUntilNs) {
            val debugRec = BackTapDebugRecord(
                telemetry = BackTapEvalTelemetry(
                    peakMagMps2 = tapPeakMag,
                    minPeakFloorMps2 = doubleSpec.minPeakMps2,
                    intervalMs = null,
                    peakGyroRadPerSec = tapGyro,
                    tolerance = activeTolerance,
                    gesture = BackTapDebugGesture.DOUBLE,
                    zRatio = tapZRatio,
                    pulseWidthMs = tapPulseWidthNs / 1_000_000L,
                ),
                verdict = BackTapDebugVerdict.FAIL,
                reason = "Cooldown",
            )
            return SampleResult(event = TapEvent.NONE, debugRejection = debugRec)
        }

        val initialQuietAfterTapNs = if (quietRunStartNs >= 0L) {
            (confirmTimestampNs - max(quietRunStartNs, tapDecayNs)).coerceAtLeast(0L)
        } else {
            0L
        }

        // Case 1: Already have 2 taps and waiting for a 3rd tap
        if (secondTapPeakNs >= 0L && tripleSpec != null) {
            val deltaFromSecondNs = tapPeakNs - secondTapPeakNs
            val deltaFromSecondMs = deltaFromSecondNs / 1_000_000L
            val trioGyro = max(max(firstTapGyro, secondTapGyro), tapGyro)
            val trioMinPeak = min(min(firstTapPeakMag, secondTapPeakMag), tapPeakMag)
            val trioMinZRatio = min(min(firstTapZRatio, secondTapZRatio), tapZRatio)
            val trioMaxPulseWidthMs = max(max(firstTapPulseWidthNs, secondTapPulseWidthNs), tapPulseWidthNs) / 1_000_000L

            if (deltaFromSecondNs < tripleSpec.minIntervalNs) {
                // Bounce floor: ignore without cancelling pending double-tap
                return SampleResult(
                    event = TapEvent.NONE,
                    debugRejection = BackTapDebugRecord(
                        telemetry = BackTapEvalTelemetry(
                            peakMagMps2 = tapPeakMag,
                            minPeakFloorMps2 = tripleSpec.minPeakMps2,
                            intervalMs = deltaFromSecondMs,
                            peakGyroRadPerSec = trioGyro,
                            tolerance = activeTolerance,
                            gesture = BackTapDebugGesture.TRIPLE,
                            zRatio = trioMinZRatio,
                            pulseWidthMs = trioMaxPulseWidthMs,
                        ),
                        verdict = BackTapDebugVerdict.FAIL,
                        reason = "Rhythm mismatch",
                    ),
                )
            }

            val tap1MatchesTriple = spikeMatchesSpec(firstTapPeakMag, firstTapJerk, firstTapPulseWidthNs, tripleSpec)
            val tap2MatchesTriple = spikeMatchesSpec(secondTapPeakMag, secondTapJerk, secondTapPulseWidthNs, tripleSpec)
            val tap3MatchesTriple = spikeMatchesSpec(tapPeakMag, tapJerk, tapPulseWidthNs, tripleSpec)
            val interval12Valid = secondTapIntervalFromFirstNs in tripleSpec.minIntervalNs..tripleSpec.maxIntervalNs &&
                secondTapQuietGapNs >= tripleSpec.minQuietValleyNs
            val interval23Valid = deltaFromSecondNs in tripleSpec.minIntervalNs..tripleSpec.maxIntervalNs &&
                precedingQuietNs >= tripleSpec.minQuietValleyNs

            if (tap1MatchesTriple && tap2MatchesTriple && tap3MatchesTriple && interval12Valid && interval23Valid) {
                val avgGapMs = ((secondTapIntervalFromFirstNs + deltaFromSecondNs) / 2L) / 1_000_000L
                val telemetry = BackTapEvalTelemetry(
                    peakMagMps2 = trioMinPeak,
                    minPeakFloorMps2 = tripleSpec.minPeakMps2,
                    intervalMs = avgGapMs,
                    peakGyroRadPerSec = trioGyro,
                    tolerance = activeTolerance,
                    gesture = BackTapDebugGesture.TRIPLE,
                    zRatio = trioMinZRatio,
                    pulseWidthMs = trioMaxPulseWidthMs,
                )
                clearSequenceState()
                cooldownUntilNs = confirmTimestampNs + refractoryNs
                return SampleResult(
                    event = TapEvent.TRIPLE_TAP,
                    cancelPendingDoubleTap = true,
                    telemetry = telemetry,
                )
            }

            val failReason = when {
                !tap1MatchesTriple || !tap2MatchesTriple || !tap3MatchesTriple -> "Too soft"
                else -> "Rhythm mismatch"
            }
            return SampleResult(
                event = TapEvent.NONE,
                debugRejection = BackTapDebugRecord(
                    telemetry = BackTapEvalTelemetry(
                        peakMagMps2 = trioMinPeak,
                        minPeakFloorMps2 = tripleSpec.minPeakMps2,
                        intervalMs = deltaFromSecondMs,
                        peakGyroRadPerSec = trioGyro,
                        tolerance = activeTolerance,
                        gesture = BackTapDebugGesture.TRIPLE,
                        zRatio = trioMinZRatio,
                        pulseWidthMs = trioMaxPulseWidthMs,
                    ),
                    verdict = BackTapDebugVerdict.FAIL,
                    reason = failReason,
                ),
            )
        }

        // Safety cleanup: if triple tap was disabled while a pending 2nd tap existed, clear stale 2nd tap
        if (secondTapPeakNs >= 0L && tripleSpec == null) {
            clearSequenceState()
        }

        // Case 2: No active first tap yet
        if (firstTapPeakNs < 0L) {
            recordFirstTap(
                tapPeakNs = tapPeakNs,
                tapDecayNs = tapDecayNs,
                tapPeakMag = tapPeakMag,
                tapJerk = tapJerk,
                tapPulseWidthNs = tapPulseWidthNs,
                tapGyro = tapGyro,
                tapZRatio = tapZRatio,
                initialQuietAfterTapNs = initialQuietAfterTapNs,
            )
            return SampleResult(event = TapEvent.NONE)
        }

        // Case 3: Have 1st tap, evaluating 2nd tap
        val deltaFromFirstNs = tapPeakNs - firstTapPeakNs
        val deltaFromFirstMs = deltaFromFirstNs / 1_000_000L
        val pairGyro = max(firstTapGyro, tapGyro)
        val pairMinPeak = min(firstTapPeakMag, tapPeakMag)
        val pairMinZRatio = min(firstTapZRatio, tapZRatio)
        val pairMaxPulseWidthMs = max(firstTapPulseWidthNs, tapPulseWidthNs) / 1_000_000L

        val minAllowedIntervalNs = if (tripleSpec != null) {
            min(doubleSpec.minIntervalNs, tripleSpec.minIntervalNs)
        } else {
            doubleSpec.minIntervalNs
        }
        val maxAllowedIntervalNs = if (tripleSpec != null) {
            max(doubleSpec.maxIntervalNs, tripleSpec.maxIntervalNs)
        } else {
            doubleSpec.maxIntervalNs
        }

        if (deltaFromFirstNs < minAllowedIntervalNs) {
            // Mechanical bounce floor: ignore without advancing firstTap
            return SampleResult(
                event = TapEvent.NONE,
                debugRejection = BackTapDebugRecord(
                    telemetry = BackTapEvalTelemetry(
                        peakMagMps2 = pairMinPeak,
                        minPeakFloorMps2 = doubleSpec.minPeakMps2,
                        intervalMs = deltaFromFirstMs,
                        peakGyroRadPerSec = pairGyro,
                        tolerance = activeTolerance,
                        gesture = BackTapDebugGesture.DOUBLE,
                        zRatio = pairMinZRatio,
                        pulseWidthMs = pairMaxPulseWidthMs,
                    ),
                    verdict = BackTapDebugVerdict.FAIL,
                    reason = "Rhythm mismatch",
                ),
            )
        }

        if (deltaFromFirstNs > maxAllowedIntervalNs) {
            // Previous tap expired; promote this tap to the new first tap
            val debugRec = if (deltaFromFirstMs <= 1_500L) {
                BackTapDebugRecord(
                    telemetry = BackTapEvalTelemetry(
                        peakMagMps2 = pairMinPeak,
                        minPeakFloorMps2 = doubleSpec.minPeakMps2,
                        intervalMs = deltaFromFirstMs,
                        peakGyroRadPerSec = pairGyro,
                        tolerance = activeTolerance,
                        gesture = BackTapDebugGesture.DOUBLE,
                        zRatio = pairMinZRatio,
                        pulseWidthMs = pairMaxPulseWidthMs,
                    ),
                    verdict = BackTapDebugVerdict.FAIL,
                    reason = "Rhythm mismatch",
                )
            } else {
                null
            }
            recordFirstTap(
                tapPeakNs = tapPeakNs,
                tapDecayNs = tapDecayNs,
                tapPeakMag = tapPeakMag,
                tapJerk = tapJerk,
                tapPulseWidthNs = tapPulseWidthNs,
                tapGyro = tapGyro,
                tapZRatio = tapZRatio,
                initialQuietAfterTapNs = initialQuietAfterTapNs,
            )
            return SampleResult(event = TapEvent.NONE, debugRejection = debugRec)
        }

        val tap1MatchesDouble = spikeMatchesSpec(firstTapPeakMag, firstTapJerk, firstTapPulseWidthNs, doubleSpec)
        val tap2MatchesDouble = spikeMatchesSpec(tapPeakMag, tapJerk, tapPulseWidthNs, doubleSpec)
        val intervalMatchesDouble = deltaFromFirstNs in doubleSpec.minIntervalNs..doubleSpec.maxIntervalNs
        val quietMatchesDouble = precedingQuietNs >= doubleSpec.minQuietValleyNs
        val matchesDouble = tap1MatchesDouble && tap2MatchesDouble && intervalMatchesDouble && quietMatchesDouble

        val matchesTriplePrefix = tripleSpec != null &&
            spikeMatchesSpec(firstTapPeakMag, firstTapJerk, firstTapPulseWidthNs, tripleSpec) &&
            spikeMatchesSpec(tapPeakMag, tapJerk, tapPulseWidthNs, tripleSpec) &&
            deltaFromFirstNs in tripleSpec.minIntervalNs..tripleSpec.maxIntervalNs &&
            precedingQuietNs >= tripleSpec.minQuietValleyNs

        val pairTelemetry = BackTapEvalTelemetry(
            peakMagMps2 = pairMinPeak,
            minPeakFloorMps2 = doubleSpec.minPeakMps2,
            intervalMs = deltaFromFirstMs,
            peakGyroRadPerSec = pairGyro,
            tolerance = activeTolerance,
            gesture = BackTapDebugGesture.DOUBLE,
            zRatio = pairMinZRatio,
            pulseWidthMs = pairMaxPulseWidthMs,
        )

        return when {
            matchesDouble && tripleSpec == null -> {
                clearSequenceState()
                cooldownUntilNs = confirmTimestampNs + refractoryNs
                SampleResult(
                    event = TapEvent.DOUBLE_TAP,
                    telemetry = pairTelemetry,
                )
            }
            tripleSpec != null && (matchesDouble || matchesTriplePrefix) -> {
                secondTapPeakNs = tapPeakNs
                secondTapPeakMag = tapPeakMag
                secondTapJerk = tapJerk
                secondTapPulseWidthNs = tapPulseWidthNs
                secondTapGyro = tapGyro
                secondTapZRatio = tapZRatio
                secondTapIntervalFromFirstNs = deltaFromFirstNs
                secondTapQuietGapNs = precedingQuietNs
                pendingDoubleTapQualified = matchesDouble
                pendingDoubleTapTelemetry = pairTelemetry
                lastTapDecayNs = tapDecayNs
                maxQuietRunSinceLastTapNs = initialQuietAfterTapNs
                SampleResult(
                    event = TapEvent.PENDING_DOUBLE_TAP,
                    telemetry = pairTelemetry,
                )
            }
            else -> {
                val failReason = when {
                    !tap1MatchesDouble || !tap2MatchesDouble -> "Too soft"
                    else -> "Rhythm mismatch"
                }
                recordFirstTap(
                    tapPeakNs = tapPeakNs,
                    tapDecayNs = tapDecayNs,
                    tapPeakMag = tapPeakMag,
                    tapJerk = tapJerk,
                    tapPulseWidthNs = tapPulseWidthNs,
                    tapGyro = tapGyro,
                    tapZRatio = tapZRatio,
                    initialQuietAfterTapNs = initialQuietAfterTapNs,
                )
                SampleResult(
                    event = TapEvent.NONE,
                    debugRejection = BackTapDebugRecord(
                        telemetry = pairTelemetry,
                        verdict = BackTapDebugVerdict.FAIL,
                        reason = failReason,
                    ),
                )
            }
        }
    }

    private fun recordFirstTap(
        tapPeakNs: Long,
        tapDecayNs: Long,
        tapPeakMag: Float,
        tapJerk: Float,
        tapPulseWidthNs: Long,
        tapGyro: Float,
        tapZRatio: Float,
        initialQuietAfterTapNs: Long,
    ) {
        firstTapPeakNs = tapPeakNs
        firstTapPeakMag = tapPeakMag
        firstTapJerk = tapJerk
        firstTapPulseWidthNs = tapPulseWidthNs
        firstTapGyro = tapGyro
        firstTapZRatio = tapZRatio
        secondTapPeakNs = -1L
        pendingDoubleTapQualified = false
        pendingDoubleTapTelemetry = null
        lastTapDecayNs = tapDecayNs
        maxQuietRunSinceLastTapNs = initialQuietAfterTapNs
    }

    private fun checkPendingDoubleTapExpiry(
        timestampNs: Long,
        tripleSpec: EffectiveGestureSpec?,
        activeTolerance: BackTapTolerance,
    ): SampleResult {
        if (secondTapPeakNs < 0L) return SampleResult(event = TapEvent.NONE)
        val waitWindowNs = tripleSpec?.maxIntervalNs
            ?: resolveSpec(tripleTapProfile, activeTolerance, expectedTapCount = 3).maxIntervalNs
        if ((timestampNs - secondTapPeakNs) > waitWindowNs) {
            val shouldFireDouble = pendingDoubleTapQualified
            val savedTelemetry = pendingDoubleTapTelemetry
            val expiredEndNs = secondTapPeakNs + waitWindowNs
            clearSequenceState()
            if (shouldFireDouble) {
                cooldownUntilNs = expiredEndNs + activeTolerance.refractoryCooldownMs * 1_000_000L
                return SampleResult(
                    event = TapEvent.DOUBLE_TAP,
                    cancelPendingDoubleTap = true,
                    telemetry = savedTelemetry,
                )
            }
        }
        return SampleResult(event = TapEvent.NONE)
    }

    private fun recordMotionBucket(timestampNs: Long, mag: Float, isTapActive: Boolean) {
        if (curBucketStartNs < 0L) {
            curBucketStartNs = timestampNs
            curBucketMaxMag = mag
            curBucketHasTap = isTapActive
            return
        }
        if ((timestampNs - curBucketStartNs) >= MOTION_BUCKET_DURATION_NS) {
            motionBucketEndNs[motionBucketWriteIndex] = timestampNs
            motionBucketMaxMag[motionBucketWriteIndex] = curBucketMaxMag
            motionBucketHasTap[motionBucketWriteIndex] = curBucketHasTap
            motionBucketWriteIndex = (motionBucketWriteIndex + 1) % MOTION_BUCKET_COUNT
            if (motionBucketCount < MOTION_BUCKET_COUNT) {
                motionBucketCount += 1
            }
            curBucketStartNs = timestampNs
            curBucketMaxMag = mag
            curBucketHasTap = isTapActive
        } else {
            if (mag > curBucketMaxMag) curBucketMaxMag = mag
            if (isTapActive) curBucketHasTap = true
        }
    }

    /**
     * Checks whether sustained ambient walking/shaking motion preceded [pulseStartNs],
     * explicitly ignoring tap-active buckets so real taps never self-lockout.
     */
    private fun evaluateMotionLockout(
        nowNs: Long,
        pulseStartNs: Long,
        tolerance: BackTapTolerance,
    ): Boolean {
        if (motionLockoutUntilNs > 0L && nowNs < motionLockoutUntilNs) {
            return true
        }
        val windowStart = pulseStartNs - MOTION_LOOKBACK_START_NS
        val windowEnd = pulseStartNs - MOTION_LOOKBACK_END_NS
        var bucketSum = 0f
        var ambientCount = 0
        var activeCount = 0
        for (i in 0 until motionBucketCount) {
            val endTs = motionBucketEndNs[i]
            if (endTs in windowStart..windowEnd && !motionBucketHasTap[i]) {
                val bucketMag = motionBucketMaxMag[i]
                bucketSum += bucketMag
                ambientCount += 1
                if (bucketMag >= MOTION_ACTIVE_BUCKET_FLOOR_MPS2) {
                    activeCount += 1
                }
            }
        }
        if (ambientCount < MOTION_MIN_AMBIENT_BUCKETS) return false
        val avgAmbient = bucketSum / ambientCount.toFloat()
        val activeDuty = activeCount.toFloat() / ambientCount.toFloat()
        if (avgAmbient > tolerance.motionEnergyCeilingMps2 && activeDuty >= tolerance.motionDutyCeiling) {
            motionLockoutUntilNs = nowNs + tolerance.motionLockoutMs * 1_000_000L
            return true
        }
        return false
    }

    private fun pendingIntervalMsForDebug(nowPeakNs: Long): Long? {
        return when {
            secondTapPeakNs >= 0L -> ((nowPeakNs - secondTapPeakNs) / 1_000_000L).takeIf { it in 0L..2_000L }
            firstTapPeakNs >= 0L -> ((nowPeakNs - firstTapPeakNs) / 1_000_000L).takeIf { it in 0L..2_000L }
            else -> null
        }
    }

    private fun targetGestureForDebug(): BackTapDebugGesture =
        if (secondTapPeakNs >= 0L && waitForTripleTap) {
            BackTapDebugGesture.TRIPLE
        } else {
            BackTapDebugGesture.DOUBLE
        }

    private fun peakGyroInWindow(nowNs: Long): Float {
        if (gyroCount == 0) return 0f
        var peak = 0f
        val minTimestampNs = nowNs - GYRO_WINDOW_NS
        val maxTimestampNs = nowNs + GYRO_FUTURE_SLACK_NS
        for (i in 0 until gyroCount) {
            val ts = gyroTimestampsNs[i]
            if (ts in minTimestampNs..maxTimestampNs) {
                val mag = gyroMagnitudes[i]
                if (mag > peak) {
                    peak = mag
                }
            }
        }
        return peak
    }

    private fun resetPulseState() {
        pulseActive = false
        pulseRejectedBroad = false
        pulseBaseStartNs = -1L
        pulsePeakNs = -1L
        pulsePeakMag = 0f
        pulsePeakAbsZ = 0f
        pulseMaxJerk = 0f
        pulseMaxGyro = 0f
        pulseDecayStartNs = -1L
        pulsePrecedingQuietNs = 0L
    }

    private fun clearSequenceState() {
        firstTapPeakNs = -1L
        firstTapPeakMag = 0f
        firstTapJerk = 0f
        firstTapPulseWidthNs = 0L
        firstTapGyro = 0f
        firstTapZRatio = 0f
        secondTapPeakNs = -1L
        secondTapPeakMag = 0f
        secondTapJerk = 0f
        secondTapPulseWidthNs = 0L
        secondTapGyro = 0f
        secondTapZRatio = 0f
        secondTapIntervalFromFirstNs = 0L
        secondTapQuietGapNs = 0L
        pendingDoubleTapQualified = false
        pendingDoubleTapTelemetry = null
        lastTapDecayNs = -1L
        maxQuietRunSinceLastTapNs = 0L
    }
}

/**
 * Custom back-of-phone double-tap and triple-tap detector backed by high-rate (200 Hz)
 * [Sensor.TYPE_LINEAR_ACCELERATION] (falling back to high-pass filtered [Sensor.TYPE_ACCELEROMETER])
 * paired with [Sensor.TYPE_GYROSCOPE] rotation gating via [BackTapSignalProcessor].
 */
class BackTapDetector(
    context: Context,
    initialDoubleProfile: BackTapCalibrationProfile? = null,
    initialTripleProfile: BackTapCalibrationProfile? = null,
    initialTolerance: BackTapTolerance = BackTapTolerance.BALANCED,
    initialWaitForTripleTap: Boolean = false,
    private val enableDebugLogging: Boolean = false,
    private val onDoubleTapTelemetry: ((BackTapEvalTelemetry) -> Unit)? = null,
    private val onTripleTapTelemetry: ((BackTapEvalTelemetry) -> Unit)? = null,
    private val onDoubleTap: () -> Unit,
    private val onTripleTap: () -> Unit = {},
) : SensorEventListener {

    companion object {
        const val SENSOR_SAMPLING_PERIOD_US = 5_000

        @Volatile
        var lastScreenTouchMs: Long = -1L
            private set

        fun recordScreenTouch(timestampMs: Long = SystemClock.elapsedRealtime()) {
            if (timestampMs >= 0L) {
                lastScreenTouchMs = timestampMs
            }
        }
    }

    private val sensorManager: SensorManager? =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val linearAccelerationSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)

    private val rawAccelerometerSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    @Volatile
    private var usesRawAccelerometerFallback: Boolean =
        linearAccelerationSensor == null && rawAccelerometerSensor != null

    private val gyroscopeSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private val mainHandler = Handler(Looper.getMainLooper())

    private val signalProcessor = BackTapSignalProcessor(
        initialDoubleProfile = initialDoubleProfile,
        initialTripleProfile = initialTripleProfile,
        initialTolerance = initialTolerance,
        initialWaitForTripleTap = initialWaitForTripleTap,
        initialGyroscopeEnabled = gyroscopeSensor != null,
    )

    private val stateLock = Any()

    @Volatile
    var doubleTapProfile: BackTapCalibrationProfile? = initialDoubleProfile
        set(value) {
            synchronized(stateLock) {
                field = value
                signalProcessor.doubleTapProfile = value
            }
        }

    @Volatile
    var tripleTapProfile: BackTapCalibrationProfile? = initialTripleProfile
        set(value) {
            synchronized(stateLock) {
                field = value
                signalProcessor.tripleTapProfile = value
            }
        }

    @Volatile
    var tolerance: BackTapTolerance = initialTolerance
        set(value) {
            synchronized(stateLock) {
                field = value
                signalProcessor.tolerance = value
            }
        }

    @Volatile
    var waitForTripleTap: Boolean = initialWaitForTripleTap
        set(value) {
            val pendingToCancel: Runnable?
            synchronized(stateLock) {
                val changed = field != value
                field = value
                signalProcessor.waitForTripleTap = value
                if (changed && !value) {
                    signalProcessor.resetSequenceOnly()
                    pendingDoubleTapToken += 1L
                    pendingToCancel = pendingDoubleTapRunnable
                    pendingDoubleTapRunnable = null
                } else {
                    pendingToCancel = null
                }
            }
            pendingToCancel?.let { mainHandler.removeCallbacks(it) }
        }

    @Volatile
    var isRunning: Boolean = false
        private set

    val isSensorAvailable: Boolean
        get() = linearAccelerationSensor != null || rawAccelerometerSensor != null

    private var sensorThread: HandlerThread? = null
    private var sensorHandler: Handler? = null
    private var pendingDoubleTapToken: Long = 0L
    private var pendingDoubleTapRunnable: Runnable? = null

    /**
     * Atomically pushes updated settings into the live processor without tearing down sensors,
     * clearing any stale pending triple-tap wait when triple-tap is turned off.
     */
    fun updateConfiguration(
        doubleProfile: BackTapCalibrationProfile?,
        tripleProfile: BackTapCalibrationProfile?,
        tolerance: BackTapTolerance,
        waitForTripleTap: Boolean,
    ) {
        val pendingToCancel: Runnable?
        synchronized(stateLock) {
            val profileChanged = this.doubleTapProfile != doubleProfile ||
                this.tripleTapProfile != tripleProfile
            val waitTurnedOff = this.waitForTripleTap && !waitForTripleTap
            this.doubleTapProfile = doubleProfile
            this.tripleTapProfile = tripleProfile
            this.tolerance = tolerance
            this.waitForTripleTap = waitForTripleTap
            signalProcessor.doubleTapProfile = doubleProfile
            signalProcessor.tripleTapProfile = tripleProfile
            signalProcessor.tolerance = tolerance
            signalProcessor.waitForTripleTap = waitForTripleTap
            if (profileChanged || waitTurnedOff) {
                signalProcessor.resetSequenceOnly()
                pendingDoubleTapToken += 1L
                pendingToCancel = pendingDoubleTapRunnable
                pendingDoubleTapRunnable = null
            } else {
                pendingToCancel = null
            }
        }
        pendingToCancel?.let { mainHandler.removeCallbacks(it) }
    }

    /**
     * Registers high-rate (~200 Hz / 5000 us) acceleration and gyroscope listeners on a
     * dedicated background [HandlerThread].
     * Gracefully falls back to raw accelerometer if linear acceleration is unavailable or fails
     * registration, and skips gyro gating only if the device has no gyroscope.
     * Idempotent: calling when already started returns true without re-registering.
     */
    fun start(): Boolean {
        val manager = sensorManager ?: return false
        if (linearAccelerationSensor == null && rawAccelerometerSensor == null) return false
        val pendingToCancel: Runnable?
        var threadToQuitOnFailure: HandlerThread? = null
        val registered: Boolean
        synchronized(stateLock) {
            if (isRunning) return true
            pendingToCancel = resetStateLocked()
            val thread = HandlerThread("BackTapSensorThread").apply { start() }
            val handler = Handler(thread.looper)

            val linearRegistered = linearAccelerationSensor?.let { sensor ->
                runCatching {
                    manager.registerListener(this, sensor, SENSOR_SAMPLING_PERIOD_US, handler)
                }.getOrDefault(false)
            } ?: false

            val rawRegistered = if (!linearRegistered) {
                rawAccelerometerSensor?.let { sensor ->
                    runCatching {
                        manager.registerListener(this, sensor, SENSOR_SAMPLING_PERIOD_US, handler)
                    }.getOrDefault(false)
                } ?: false
            } else {
                false
            }

            if (!linearRegistered && !rawRegistered) {
                threadToQuitOnFailure = thread
                sensorThread = null
                sensorHandler = null
                usesRawAccelerometerFallback = false
                isRunning = false
                registered = false
            } else {
                sensorThread = thread
                sensorHandler = handler
                usesRawAccelerometerFallback = !linearRegistered && rawRegistered
                val gyroRegistered = gyroscopeSensor?.let { gyro ->
                    runCatching {
                        manager.registerListener(this, gyro, SENSOR_SAMPLING_PERIOD_US, handler)
                    }.getOrDefault(false)
                } ?: false
                signalProcessor.gyroscopeEnabled = gyroRegistered
                isRunning = true
                registered = true
            }
        }
        pendingToCancel?.let { mainHandler.removeCallbacks(it) }
        threadToQuitOnFailure?.quitSafely()
        return registered
    }

    /**
     * Unregisters all sensor listeners, shuts down the sensor thread, and clears any pending state.
     */
    fun stop() {
        val pendingToCancel: Runnable?
        val threadToQuit: HandlerThread?
        val handlerToClear: Handler?
        synchronized(stateLock) {
            if (isRunning) {
                runCatching { sensorManager?.unregisterListener(this) }
                isRunning = false
            }
            threadToQuit = sensorThread
            handlerToClear = sensorHandler
            sensorThread = null
            sensorHandler = null
            pendingToCancel = resetStateLocked()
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
        if (!x.isFinite() || !y.isFinite() || !z.isFinite()) {
            return
        }
        when (event.sensor?.type) {
            Sensor.TYPE_GYROSCOPE -> {
                synchronized(stateLock) {
                    signalProcessor.onGyroscopeSample(
                        timestampNs = event.timestamp,
                        gx = x,
                        gy = y,
                        gz = z,
                    )
                }
            }
            Sensor.TYPE_LINEAR_ACCELERATION -> {
                if (!usesRawAccelerometerFallback) {
                    handleAccelerationSample(
                        timestampNs = event.timestamp,
                        ax = x,
                        ay = y,
                        az = z,
                        isRawAccelerometer = false,
                    )
                }
            }
            Sensor.TYPE_ACCELEROMETER -> {
                if (usesRawAccelerometerFallback) {
                    handleAccelerationSample(
                        timestampNs = event.timestamp,
                        ax = x,
                        ay = y,
                        az = z,
                        isRawAccelerometer = true,
                    )
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }

    private fun handleAccelerationSample(
        timestampNs: Long,
        ax: Float,
        ay: Float,
        az: Float,
        isRawAccelerometer: Boolean,
    ) {
        val result: BackTapSignalProcessor.SampleResult
        var runnableToCancel: Runnable? = null
        var scheduledToken = 0L
        var scheduleDoubleTapWait = false
        var waitWindowMs = 500L

        synchronized(stateLock) {
            val latestTouchMs = Companion.lastScreenTouchMs
            if (latestTouchMs > signalProcessor.lastScreenTouchMs) {
                signalProcessor.lastScreenTouchMs = latestTouchMs
            }
            result = if (isRawAccelerometer) {
                signalProcessor.onRawAccelerometerSample(timestampNs, ax, ay, az)
            } else {
                signalProcessor.onLinearAccelerationSample(timestampNs, ax, ay, az)
            }

            if (result.cancelPendingDoubleTap ||
                result.event == BackTapSignalProcessor.TapEvent.TRIPLE_TAP ||
                result.event == BackTapSignalProcessor.TapEvent.DOUBLE_TAP
            ) {
                runnableToCancel = pendingDoubleTapRunnable
                pendingDoubleTapRunnable = null
                pendingDoubleTapToken += 1L
            } else if (result.event == BackTapSignalProcessor.TapEvent.PENDING_DOUBLE_TAP) {
                runnableToCancel = pendingDoubleTapRunnable
                pendingDoubleTapRunnable = null
                pendingDoubleTapToken += 1L
                scheduledToken = pendingDoubleTapToken
                waitWindowMs = signalProcessor.currentTripleWaitWindowMs()
                scheduleDoubleTapWait = true
            }
        }

        runnableToCancel?.let { mainHandler.removeCallbacks(it) }

        if (enableDebugLogging && ENABLE_BACK_TAP_DEBUG) {
            result.debugRejection?.let { rec ->
                BackTapDebugLog.record(
                    peakMagMps2 = rec.telemetry.peakMagMps2,
                    minPeakFloorMps2 = rec.telemetry.minPeakFloorMps2,
                    intervalMs = rec.telemetry.intervalMs,
                    peakGyroRadPerSec = rec.telemetry.peakGyroRadPerSec,
                    tolerance = rec.telemetry.tolerance,
                    gesture = rec.telemetry.gesture,
                    verdict = rec.verdict,
                    reason = rec.reason,
                    zRatio = rec.telemetry.zRatio,
                    pulseWidthMs = rec.telemetry.pulseWidthMs,
                )
            }
            if (result.event == BackTapSignalProcessor.TapEvent.PENDING_DOUBLE_TAP) {
                result.telemetry?.let { t ->
                    BackTapDebugLog.record(
                        peakMagMps2 = t.peakMagMps2,
                        minPeakFloorMps2 = t.minPeakFloorMps2,
                        intervalMs = t.intervalMs,
                        peakGyroRadPerSec = t.peakGyroRadPerSec,
                        tolerance = t.tolerance,
                        gesture = BackTapDebugGesture.DOUBLE,
                        verdict = BackTapDebugVerdict.WAIT,
                        reason = "Waiting for 3rd tap",
                        zRatio = t.zRatio,
                        pulseWidthMs = t.pulseWidthMs,
                    )
                }
            }
        }

        if (scheduleDoubleTapWait) {
            val runnable = Runnable {
                var expiredTelemetry: BackTapEvalTelemetry? = null
                synchronized(stateLock) {
                    if (pendingDoubleTapToken == scheduledToken) {
                        pendingDoubleTapRunnable = null
                        pendingDoubleTapToken += 1L
                        expiredTelemetry = signalProcessor.forceExpirePendingDoubleTapWithTelemetry()
                    }
                }
                expiredTelemetry?.let { telemetry ->
                    onDoubleTapTelemetry?.invoke(telemetry)
                    onDoubleTap()
                }
            }
            val shouldPost = synchronized(stateLock) {
                if (pendingDoubleTapToken == scheduledToken) {
                    pendingDoubleTapRunnable = runnable
                    true
                } else {
                    false
                }
            }
            if (shouldPost) {
                val delayMs = waitWindowMs + BackTapSignalProcessor.TRIPLE_TAP_CONFIRM_GRACE_MS
                mainHandler.postDelayed(runnable, delayMs)
            }
        }

        when (result.event) {
            BackTapSignalProcessor.TapEvent.TRIPLE_TAP -> dispatchOnMain {
                result.telemetry?.let { onTripleTapTelemetry?.invoke(it) }
                onTripleTap()
            }
            BackTapSignalProcessor.TapEvent.DOUBLE_TAP -> dispatchOnMain {
                result.telemetry?.let { onDoubleTapTelemetry?.invoke(it) }
                onDoubleTap()
            }
            else -> Unit
        }
    }

    private fun dispatchOnMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action()
        } else {
            mainHandler.post(action)
        }
    }

    private fun resetStateLocked(): Runnable? {
        signalProcessor.reset()
        pendingDoubleTapToken += 1L
        val pending = pendingDoubleTapRunnable
        pendingDoubleTapRunnable = null
        return pending
    }
}

/**
 * Shared API-safe haptic helper used for back-tap confirmation and registration feedback.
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
