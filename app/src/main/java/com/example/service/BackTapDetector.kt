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
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.model.BackTapCalibrationProfile
import com.example.model.BackTapDefaults
import com.example.model.BackTapTolerance
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Pure, timestamp-driven signal processor for back-of-phone double-tap and triple-tap detection.
 *
 * Operates directly on nanosecond-stamped linear acceleration `(timestampNs, ax, ay, az)` (or
 * raw accelerometer samples via an internal high-pass gravity estimator) and gyroscope
 * `(timestampNs, gx, gy, gz)` streams without Android [SensorEvent] coupling.
 *
 * Reads dynamically from the user's calibrated [BackTapCalibrationProfile]s (falling back to safe
 * defaults when uncalibrated) combined with the shared [BackTapTolerance] multiplier at detection
 * time, while enforcing four false-positive rejection guards:
 * 1. **Gyroscope Rotation Guard:** Rejects impulses when peak 3D angular velocity over the
 *    trailing 120 ms window exceeds the tolerance-scaled ceiling.
 * 2. **Z-Axis Dominance:** Requires perpendicular back-of-phone impact
 *    (`|ΔZ| >= ratio * hypot(ΔX, ΔY)`), rejecting side bumps and lateral jostling.
 * 3. **Sharp Jerk & Narrow Pulse Width:** Requires steep sample-to-sample Z-axis jerk (`|ΔZ/Δt|`)
 *    and decay back near baseline within a narrow tap pulse window.
 * 4. **Quiet Valley & Rhythm Window:** Requires acceleration to settle into a quiet gap between
 *    consecutive taps within the calibrated (or default) inter-tap timing window.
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
    )

    companion object {
        const val GYRO_WINDOW_NS = 120_000_000L

        const val MIN_PULSE_WIDTH_NS = 10_000_000L
        const val PULSE_DECAY_SETTLE_NS = 15_000_000L
        const val TRIPLE_TAP_CONFIRM_GRACE_MS = 80L
        const val COOLDOWN_MS = 800L

        private const val COOLDOWN_NS = COOLDOWN_MS * 1_000_000L
        private const val GYRO_BUFFER_CAPACITY = 64
        private const val BASELINE_EMA_TAU_SEC = 0.25f
        private const val GRAVITY_LPF_TAU_SEC = 0.18f
        private const val MAX_SAMPLE_GAP_NS = 250_000_000L
        private const val MAX_PREV_QUIET_BACKTRACK_NS = 25_000_000L
        private const val BROAD_BASELINE_RESUME_NS = 150_000_000L

        /**
         * Resolves effective runtime thresholds by applying [tolerance] dynamically on top of
         * a calibrated [profile], or falling back to safe built-in defaults if uncalibrated.
         */
        fun resolveSpec(
            profile: BackTapCalibrationProfile?,
            tolerance: BackTapTolerance,
            expectedTapCount: Int,
        ): EffectiveGestureSpec {
            val validProfile = profile?.takeIf { it.isValidFor(expectedTapCount) }
            if (validProfile != null) {
                val minPeak = (validProfile.minPeakMps2 * tolerance.peakFloorFactor)
                    .coerceIn(1.05f, 16.0f)
                val minJerk = (validProfile.avgJerkMps3 * tolerance.jerkFloorFactor)
                    .coerceIn(30f, 320f)
                val maxPulseWidthMs = (validProfile.avgPulseWidthMs * tolerance.pulseWidthMarginFactor)
                    .coerceIn(90f, 185f)
                val minQuietValleyMs = (validProfile.avgQuietGapMs * tolerance.quietGapMarginFactor)
                    .coerceIn(10f, 55f)
                val margin = tolerance.timingMarginFraction
                val minIntervalMs = (validProfile.avgIntervalMs * (1f - margin))
                    .coerceIn(85f, 520f)
                val maxIntervalMs = (validProfile.avgIntervalMs * (1f + margin))
                    .coerceIn(minIntervalMs + 60f, 700f)

                return EffectiveGestureSpec(
                    minPeakMps2 = minPeak,
                    minJerkMps3 = minJerk,
                    maxPulseWidthNs = (maxPulseWidthMs * 1_000_000f).toLong(),
                    minQuietValleyNs = (minQuietValleyMs * 1_000_000f).toLong(),
                    minIntervalNs = (minIntervalMs * 1_000_000f).toLong(),
                    maxIntervalNs = (maxIntervalMs * 1_000_000f).toLong(),
                )
            }

            // Safe built-in fallback when no custom calibration is registered
            val defaultPeak = (BackTapDefaults.DEFAULT_PEAK_BASELINE_MPS2 * tolerance.peakFloorFactor)
                .coerceIn(1.8f, 6.0f)
            val defaultJerk = (BackTapDefaults.DEFAULT_JERK_MPS3 * tolerance.jerkFloorFactor)
                .coerceIn(45f, 180f)
            val defaultPulseWidthMs = when (tolerance) {
                BackTapTolerance.STRICT -> 115L
                BackTapTolerance.BALANCED -> 130L
                BackTapTolerance.RELAXED -> 150L
            }
            val defaultQuietValleyMs = when (tolerance) {
                BackTapTolerance.STRICT -> 20L
                BackTapTolerance.BALANCED -> 15L
                BackTapTolerance.RELAXED -> 12L
            }
            val defaultMinIntervalMs = when (tolerance) {
                BackTapTolerance.STRICT -> 145L
                BackTapTolerance.BALANCED -> 130L
                BackTapTolerance.RELAXED -> 110L
            }
            val defaultMaxIntervalMs = when (tolerance) {
                BackTapTolerance.STRICT -> 420L
                BackTapTolerance.BALANCED -> 500L
                BackTapTolerance.RELAXED -> 580L
            }
            return EffectiveGestureSpec(
                minPeakMps2 = defaultPeak,
                minJerkMps3 = defaultJerk,
                maxPulseWidthNs = defaultPulseWidthMs * 1_000_000L,
                minQuietValleyNs = defaultQuietValleyMs * 1_000_000L,
                minIntervalNs = defaultMinIntervalMs * 1_000_000L,
                maxIntervalNs = defaultMaxIntervalMs * 1_000_000L,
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

    // Rolling gyroscope ring buffer (zero per-sample allocations)
    private val gyroTimestampsNs = LongArray(GYRO_BUFFER_CAPACITY)
    private val gyroMagnitudes = FloatArray(GYRO_BUFFER_CAPACITY)
    private var gyroWriteIndex: Int = 0
    private var gyroCount: Int = 0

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

    // Candidate pulse state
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
    private var maxQuietRunSinceLastTapNs: Long = 0L
    private var lastTapDecayNs: Long = -1L

    // Multi-tap rhythm state (primitive fields to avoid per-sample allocations)
    private var firstTapPeakNs: Long = -1L
    private var firstTapPeakZ: Float = 0f
    private var firstTapJerk: Float = 0f
    private var firstTapPulseWidthNs: Long = 0L

    private var secondTapPeakNs: Long = -1L
    private var secondTapPeakZ: Float = 0f
    private var secondTapJerk: Float = 0f
    private var secondTapPulseWidthNs: Long = 0L
    private var secondTapIntervalFromFirstNs: Long = 0L
    private var secondTapQuietGapNs: Long = 0L
    private var pendingDoubleTapQualified: Boolean = false

    private var cooldownUntilNs: Long = -1L

    fun currentTripleWaitWindowMs(): Long {
        val tripleSpec = resolveSpec(tripleTapProfile, tolerance, expectedTapCount = 3)
        return tripleSpec.maxIntervalMs
    }

    fun reset() {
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

        resetPulseState()
        clearSequenceState()
        cooldownUntilNs = -1L
    }

    fun onGyroscopeSample(timestampNs: Long, gx: Float, gy: Float, gz: Float) {
        if (gx.isNaN() || gx.isInfinite() || gy.isNaN() || gy.isInfinite() || gz.isNaN() || gz.isInfinite()) {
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
        if (ax.isNaN() || ax.isInfinite() || ay.isNaN() || ay.isInfinite() || az.isNaN() || az.isInfinite()) {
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
        if (ax.isNaN() || ax.isInfinite() || ay.isNaN() || ay.isInfinite() || az.isNaN() || az.isInfinite()) {
            return SampleResult(event = TapEvent.NONE)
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
            resetPulseState()
            lastQuietSampleNs = timestampNs
            quietRunStartNs = timestampNs
            val expiredEvent = checkPendingDoubleTapExpiry(timestampNs, tripleSpec)
            return SampleResult(
                event = expiredEvent,
                cancelPendingDoubleTap = expiredEvent == TapEvent.DOUBLE_TAP,
            )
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
        val zDominanceRatio = activeTolerance.zDominanceRatio
        val onsetThreshold = (candidatePeakFloor * 0.25f).coerceIn(0.40f, 1.15f)

        val dx = ax - baseX
        val dy = ay - baseY
        val dz = az - baseZ
        val absDz = abs(dz)
        val lateral = hypot(dx, dy)

        val dtSec = dtNs / 1_000_000_000f
        val instantJerk = if (dtSec <= 0.05f) abs(dz - prevDz) / dtSec else 0f
        prevDz = dz

        val currentPeakGyro = if (gyroscopeEnabled) peakGyroInWindow(timestampNs) else 0f
        val isGyroGated = gyroscopeEnabled && currentPeakGyro > gyroCeiling

        // High rotation clears a lone pending 1st tap so lifting/walking never pairs with a prior tap,
        // without discarding an already earned double-tap awaiting a possible 3rd tap.
        if (isGyroGated && secondTapPeakNs < 0L) {
            firstTapPeakNs = -1L
        }

        val isQuietSample = absDz <= onsetThreshold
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

        var confirmedTapPeakZ = 0f
        var confirmedTapPeakNs = -1L
        var confirmedTapDecayNs = -1L
        var confirmedTapJerk = 0f
        var confirmedTapPulseWidthNs = 0L
        var confirmedPrecedingQuietNs = 0L

        if (!pulseActive) {
            if (absDz > onsetThreshold) {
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
                pulsePrecedingQuietNs = maxQuietRunSinceLastTapNs
            }
        } else {
            val decayThreshold = max(onsetThreshold, pulsePeakAbsZ * 0.25f).coerceAtMost(1.5f)
            if (pulseRejectedBroad) {
                pulseMaxGyro = max(pulseMaxGyro, currentPeakGyro)
                if (absDz > pulsePeakAbsZ) {
                    pulsePeakAbsZ = absDz
                }
                if (absDz <= decayThreshold) {
                    if (pulseDecayStartNs < 0L) {
                        pulseDecayStartNs = timestampNs
                    } else if ((timestampNs - pulseDecayStartNs) >= PULSE_DECAY_SETTLE_NS) {
                        resetPulseState()
                    }
                } else {
                    pulseDecayStartNs = -1L
                }
            } else {
                pulseMaxGyro = max(pulseMaxGyro, currentPeakGyro)
                pulseMaxJerk = max(pulseMaxJerk, instantJerk)
                if (absDz > decayThreshold) {
                    pulseDecayStartNs = -1L
                    if (absDz > pulsePeakAbsZ) {
                        pulsePeakAbsZ = absDz
                        pulsePeakNs = timestampNs
                    }
                    if (lateral > pulsePeakLateral) {
                        pulsePeakLateral = lateral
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
                        val pulseWidthNs = pulseDecayStartNs - pulseBaseStartNs
                        val passesGyro = !gyroscopeEnabled || pulseMaxGyro <= gyroCeiling
                        val passesZDominance = pulsePeakAbsZ >= zDominanceRatio * pulsePeakLateral
                        val matchesDoubleSpike = spikeMatchesSpec(
                            peakZ = pulsePeakAbsZ,
                            jerk = pulseMaxJerk,
                            pulseWidthNs = pulseWidthNs,
                            spec = doubleSpec,
                        )
                        val matchesTripleSpike = tripleSpec != null && spikeMatchesSpec(
                            peakZ = pulsePeakAbsZ,
                            jerk = pulseMaxJerk,
                            pulseWidthNs = pulseWidthNs,
                            spec = tripleSpec,
                        )

                        if (passesGyro && passesZDominance && (matchesDoubleSpike || matchesTripleSpike)) {
                            confirmedTapPeakZ = pulsePeakAbsZ
                            confirmedTapPeakNs = pulsePeakNs
                            confirmedTapDecayNs = pulseDecayStartNs
                            confirmedTapJerk = pulseMaxJerk
                            confirmedTapPulseWidthNs = pulseWidthNs
                            confirmedPrecedingQuietNs = pulsePrecedingQuietNs
                        }
                        resetPulseState()
                    }
                }
            }
        }

        // Handle pending double-tap expiry while waiting for a possible 3rd tap
        if (confirmedTapPeakNs < 0L) {
            val expiredEvent = if (!pulseActive) {
                checkPendingDoubleTapExpiry(timestampNs, tripleSpec)
            } else {
                TapEvent.NONE
            }
            if (expiredEvent == TapEvent.DOUBLE_TAP) {
                return SampleResult(
                    event = TapEvent.DOUBLE_TAP,
                    cancelPendingDoubleTap = true,
                )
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
            return SampleResult(event = TapEvent.NONE)
        }

        return processConfirmedTap(
            confirmTimestampNs = timestampNs,
            tapPeakNs = confirmedTapPeakNs,
            tapDecayNs = confirmedTapDecayNs,
            tapPeakZ = confirmedTapPeakZ,
            tapJerk = confirmedTapJerk,
            tapPulseWidthNs = confirmedTapPulseWidthNs,
            precedingQuietNs = confirmedPrecedingQuietNs,
            doubleSpec = doubleSpec,
            tripleSpec = tripleSpec,
        )
    }

    /**
     * Expires a pending double-tap when the platform fallback timer fires without further samples.
     * Returns true if a qualified pending double-tap was active and should now fire.
     */
    fun forceExpirePendingDoubleTap(): Boolean {
        if (secondTapPeakNs < 0L) return false
        val shouldFireDouble = pendingDoubleTapQualified
        val tripleSpec = resolveSpec(tripleTapProfile, tolerance, expectedTapCount = 3)
        val expiredEndNs = max(prevAccelTimestampNs, secondTapPeakNs + tripleSpec.maxIntervalNs)
        clearSequenceState()
        if (shouldFireDouble) {
            cooldownUntilNs = expiredEndNs + COOLDOWN_NS
        }
        return shouldFireDouble
    }

    private fun spikeMatchesSpec(
        peakZ: Float,
        jerk: Float,
        pulseWidthNs: Long,
        spec: EffectiveGestureSpec,
    ): Boolean {
        return peakZ >= spec.minPeakMps2 &&
            jerk >= spec.minJerkMps3 &&
            pulseWidthNs in MIN_PULSE_WIDTH_NS..spec.maxPulseWidthNs
    }

    private fun processConfirmedTap(
        confirmTimestampNs: Long,
        tapPeakNs: Long,
        tapDecayNs: Long,
        tapPeakZ: Float,
        tapJerk: Float,
        tapPulseWidthNs: Long,
        precedingQuietNs: Long,
        doubleSpec: EffectiveGestureSpec,
        tripleSpec: EffectiveGestureSpec?,
    ): SampleResult {
        // First check if an existing pending double-tap expired before this tap's peak
        if (secondTapPeakNs >= 0L && tripleSpec != null &&
            (tapPeakNs - secondTapPeakNs) > tripleSpec.maxIntervalNs
        ) {
            val shouldFireDouble = pendingDoubleTapQualified
            val expiredEndNs = secondTapPeakNs + tripleSpec.maxIntervalNs
            clearSequenceState()
            if (shouldFireDouble) {
                cooldownUntilNs = expiredEndNs + COOLDOWN_NS
                return SampleResult(event = TapEvent.DOUBLE_TAP, cancelPendingDoubleTap = true)
            }
        }

        if (cooldownUntilNs >= 0L && confirmTimestampNs < cooldownUntilNs) {
            return SampleResult(event = TapEvent.NONE)
        }

        val initialQuietAfterTapNs = if (quietRunStartNs >= 0L) {
            (confirmTimestampNs - max(quietRunStartNs, tapDecayNs)).coerceAtLeast(0L)
        } else {
            0L
        }

        // Case 1: Already have 2 taps and waiting for a 3rd tap
        if (secondTapPeakNs >= 0L && tripleSpec != null) {
            val deltaFromSecondNs = tapPeakNs - secondTapPeakNs
            if (deltaFromSecondNs < tripleSpec.minIntervalNs) {
                // Bounce floor: ignore without cancelling pending double-tap
                return SampleResult(event = TapEvent.NONE)
            }
            val tap1MatchesTriple = spikeMatchesSpec(firstTapPeakZ, firstTapJerk, firstTapPulseWidthNs, tripleSpec)
            val tap2MatchesTriple = spikeMatchesSpec(secondTapPeakZ, secondTapJerk, secondTapPulseWidthNs, tripleSpec)
            val tap3MatchesTriple = spikeMatchesSpec(tapPeakZ, tapJerk, tapPulseWidthNs, tripleSpec)
            val interval12Valid = secondTapIntervalFromFirstNs in tripleSpec.minIntervalNs..tripleSpec.maxIntervalNs &&
                secondTapQuietGapNs >= tripleSpec.minQuietValleyNs
            val interval23Valid = deltaFromSecondNs in tripleSpec.minIntervalNs..tripleSpec.maxIntervalNs &&
                precedingQuietNs >= tripleSpec.minQuietValleyNs

            if (tap1MatchesTriple && tap2MatchesTriple && tap3MatchesTriple && interval12Valid && interval23Valid) {
                clearSequenceState()
                cooldownUntilNs = confirmTimestampNs + COOLDOWN_NS
                return SampleResult(event = TapEvent.TRIPLE_TAP, cancelPendingDoubleTap = true)
            }
            return SampleResult(event = TapEvent.NONE)
        }

        // Case 2: No active first tap yet
        if (firstTapPeakNs < 0L) {
            recordFirstTap(
                tapPeakNs = tapPeakNs,
                tapDecayNs = tapDecayNs,
                tapPeakZ = tapPeakZ,
                tapJerk = tapJerk,
                tapPulseWidthNs = tapPulseWidthNs,
                initialQuietAfterTapNs = initialQuietAfterTapNs,
            )
            return SampleResult(event = TapEvent.NONE)
        }

        // Case 3: Have 1st tap, evaluating 2nd tap
        val deltaFromFirstNs = tapPeakNs - firstTapPeakNs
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
            return SampleResult(event = TapEvent.NONE)
        }

        if (deltaFromFirstNs > maxAllowedIntervalNs) {
            // Previous tap expired; promote this tap to the new first tap
            recordFirstTap(
                tapPeakNs = tapPeakNs,
                tapDecayNs = tapDecayNs,
                tapPeakZ = tapPeakZ,
                tapJerk = tapJerk,
                tapPulseWidthNs = tapPulseWidthNs,
                initialQuietAfterTapNs = initialQuietAfterTapNs,
            )
            return SampleResult(event = TapEvent.NONE)
        }

        val matchesDouble = spikeMatchesSpec(firstTapPeakZ, firstTapJerk, firstTapPulseWidthNs, doubleSpec) &&
            spikeMatchesSpec(tapPeakZ, tapJerk, tapPulseWidthNs, doubleSpec) &&
            deltaFromFirstNs in doubleSpec.minIntervalNs..doubleSpec.maxIntervalNs &&
            precedingQuietNs >= doubleSpec.minQuietValleyNs

        val matchesTriplePrefix = tripleSpec != null &&
            spikeMatchesSpec(firstTapPeakZ, firstTapJerk, firstTapPulseWidthNs, tripleSpec) &&
            spikeMatchesSpec(tapPeakZ, tapJerk, tapPulseWidthNs, tripleSpec) &&
            deltaFromFirstNs in tripleSpec.minIntervalNs..tripleSpec.maxIntervalNs &&
            precedingQuietNs >= tripleSpec.minQuietValleyNs

        return when {
            matchesDouble && tripleSpec == null -> {
                clearSequenceState()
                cooldownUntilNs = confirmTimestampNs + COOLDOWN_NS
                SampleResult(event = TapEvent.DOUBLE_TAP)
            }
            tripleSpec != null && (matchesDouble || matchesTriplePrefix) -> {
                secondTapPeakNs = tapPeakNs
                secondTapPeakZ = tapPeakZ
                secondTapJerk = tapJerk
                secondTapPulseWidthNs = tapPulseWidthNs
                secondTapIntervalFromFirstNs = deltaFromFirstNs
                secondTapQuietGapNs = precedingQuietNs
                pendingDoubleTapQualified = matchesDouble
                lastTapDecayNs = tapDecayNs
                maxQuietRunSinceLastTapNs = initialQuietAfterTapNs
                SampleResult(event = TapEvent.PENDING_DOUBLE_TAP)
            }
            else -> {
                // Did not satisfy quiet valley or paired profile criteria: promote to fresh first tap
                recordFirstTap(
                    tapPeakNs = tapPeakNs,
                    tapDecayNs = tapDecayNs,
                    tapPeakZ = tapPeakZ,
                    tapJerk = tapJerk,
                    tapPulseWidthNs = tapPulseWidthNs,
                    initialQuietAfterTapNs = initialQuietAfterTapNs,
                )
                SampleResult(event = TapEvent.NONE)
            }
        }
    }

    private fun recordFirstTap(
        tapPeakNs: Long,
        tapDecayNs: Long,
        tapPeakZ: Float,
        tapJerk: Float,
        tapPulseWidthNs: Long,
        initialQuietAfterTapNs: Long,
    ) {
        firstTapPeakNs = tapPeakNs
        firstTapPeakZ = tapPeakZ
        firstTapJerk = tapJerk
        firstTapPulseWidthNs = tapPulseWidthNs
        secondTapPeakNs = -1L
        pendingDoubleTapQualified = false
        lastTapDecayNs = tapDecayNs
        maxQuietRunSinceLastTapNs = initialQuietAfterTapNs
    }

    private fun checkPendingDoubleTapExpiry(
        timestampNs: Long,
        tripleSpec: EffectiveGestureSpec?,
    ): TapEvent {
        if (secondTapPeakNs < 0L) return TapEvent.NONE
        val waitWindowNs = tripleSpec?.maxIntervalNs
            ?: resolveSpec(tripleTapProfile, tolerance, expectedTapCount = 3).maxIntervalNs
        if ((timestampNs - secondTapPeakNs) > waitWindowNs) {
            val shouldFireDouble = pendingDoubleTapQualified
            val expiredEndNs = secondTapPeakNs + waitWindowNs
            clearSequenceState()
            if (shouldFireDouble) {
                cooldownUntilNs = expiredEndNs + COOLDOWN_NS
                return TapEvent.DOUBLE_TAP
            }
        }
        return TapEvent.NONE
    }

    private fun peakGyroInWindow(nowNs: Long): Float {
        if (gyroCount == 0) return 0f
        var peak = 0f
        val minTimestampNs = nowNs - GYRO_WINDOW_NS
        for (i in 0 until gyroCount) {
            val ts = gyroTimestampsNs[i]
            if (ts in minTimestampNs..nowNs) {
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
        pulsePeakAbsZ = 0f
        pulsePeakLateral = 0f
        pulseMaxJerk = 0f
        pulseMaxGyro = 0f
        pulseDecayStartNs = -1L
        pulsePrecedingQuietNs = 0L
    }

    private fun clearSequenceState() {
        firstTapPeakNs = -1L
        firstTapPeakZ = 0f
        firstTapJerk = 0f
        firstTapPulseWidthNs = 0L
        secondTapPeakNs = -1L
        secondTapPeakZ = 0f
        secondTapJerk = 0f
        secondTapPulseWidthNs = 0L
        secondTapIntervalFromFirstNs = 0L
        secondTapQuietGapNs = 0L
        pendingDoubleTapQualified = false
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
    private val onDoubleTap: () -> Unit,
    private val onTripleTap: () -> Unit = {},
) : SensorEventListener {

    companion object {
        const val SENSOR_SAMPLING_PERIOD_US = 5_000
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

    private val mainHandler = Handler(Looper.getMainLooper())

    private val signalProcessor = BackTapSignalProcessor(
        initialDoubleProfile = initialDoubleProfile,
        initialTripleProfile = initialTripleProfile,
        initialTolerance = initialTolerance,
        initialWaitForTripleTap = initialWaitForTripleTap,
        initialGyroscopeEnabled = gyroscopeSensor != null,
    )

    @Volatile
    var doubleTapProfile: BackTapCalibrationProfile? = initialDoubleProfile
        set(value) {
            field = value
            signalProcessor.doubleTapProfile = value
        }

    @Volatile
    var tripleTapProfile: BackTapCalibrationProfile? = initialTripleProfile
        set(value) {
            field = value
            signalProcessor.tripleTapProfile = value
        }

    @Volatile
    var tolerance: BackTapTolerance = initialTolerance
        set(value) {
            field = value
            signalProcessor.tolerance = value
        }

    @Volatile
    var waitForTripleTap: Boolean = initialWaitForTripleTap
        set(value) {
            field = value
            signalProcessor.waitForTripleTap = value
        }

    @Volatile
    var isRunning: Boolean = false
        private set

    val isSensorAvailable: Boolean
        get() = activeAccelerationSensor != null

    private val stateLock = Any()
    private var sensorThread: HandlerThread? = null
    private var sensorHandler: Handler? = null
    private var pendingDoubleTapToken: Long = 0L
    private var pendingDoubleTapRunnable: Runnable? = null

    /**
     * Registers high-rate (~200 Hz / 5000 us) acceleration and gyroscope listeners on a
     * dedicated background [HandlerThread].
     * Gracefully skips gyro gating only if the device has no gyroscope.
     * Idempotent: calling when already started returns true without re-registering.
     */
    fun start(): Boolean {
        val manager = sensorManager ?: return false
        val accelSensor = activeAccelerationSensor ?: return false
        val pendingToCancel: Runnable?
        var threadToQuitOnFailure: HandlerThread? = null
        val registered: Boolean
        synchronized(stateLock) {
            if (isRunning) return true
            pendingToCancel = resetStateLocked()
            val thread = HandlerThread("BackTapSensorThread").apply { start() }
            val handler = Handler(thread.looper)
            val accelRegistered = runCatching {
                manager.registerListener(this, accelSensor, SENSOR_SAMPLING_PERIOD_US, handler)
            }.getOrDefault(false)
            if (!accelRegistered) {
                threadToQuitOnFailure = thread
                sensorThread = null
                sensorHandler = null
                isRunning = false
                registered = false
            } else {
                sensorThread = thread
                sensorHandler = handler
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
        if (x.isNaN() || x.isInfinite() || y.isNaN() || y.isInfinite() || z.isNaN() || z.isInfinite()) {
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
                handleAccelerationSample(
                    timestampNs = event.timestamp,
                    ax = x,
                    ay = y,
                    az = z,
                    isRawAccelerometer = false,
                )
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

        if (scheduleDoubleTapWait) {
            val runnable = Runnable {
                var shouldFire = false
                synchronized(stateLock) {
                    if (pendingDoubleTapToken == scheduledToken) {
                        pendingDoubleTapRunnable = null
                        pendingDoubleTapToken += 1L
                        shouldFire = signalProcessor.forceExpirePendingDoubleTap()
                    }
                }
                if (shouldFire) {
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
            BackTapSignalProcessor.TapEvent.TRIPLE_TAP -> dispatchOnMain(onTripleTap)
            BackTapSignalProcessor.TapEvent.DOUBLE_TAP -> dispatchOnMain(onDoubleTap)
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
