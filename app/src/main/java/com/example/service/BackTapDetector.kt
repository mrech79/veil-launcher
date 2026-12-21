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
import com.example.model.BackTapDefaults
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Pure, timestamp-driven signal processor for back-of-phone double-tap and triple-tap detection.
 *
 * Operates directly on nanosecond-stamped linear acceleration `(timestampNs, ax, ay, az)` (or
 * raw accelerometer samples via an internal high-pass gravity estimator) and gyroscope
 * `(timestampNs, gx, gy, gz)` streams without Android [SensorEvent] coupling.
 *
 * Enforces four false-positive rejection gates:
 * 1. **Gyroscope Rotation Gate:** Rejects impulses when peak 3D angular velocity over the
 *    trailing 120 ms window exceeds a firmness-scaled ceiling (3.5 rad/s at minimum firmness
 *    tightening down to 2.0 rad/s at maximum firmness).
 * 2. **Z-Axis Dominance:** Requires perpendicular back-of-phone impact
 *    (`|ΔZ| >= 1.05f * hypot(ΔX, ΔY)`), rejecting side bumps and lateral jostling.
 * 3. **Sharp Jerk & Narrow Pulse Width:** Requires steep sample-to-sample Z-axis jerk (`|ΔZ/Δt|`)
 *    and decay back near baseline within a tap pulse window (<= 130 ms), rejecting slow/broad lift
 *    or set-down waves.
 * 4. **Quiet Valley & Rhythm Window:** Requires acceleration to settle back near baseline between
 *    consecutive taps (>= 15 ms) within a 130–500 ms inter-tap window.
 */
class BackTapSignalProcessor(
    initialThreshold: Float = BackTapDefaults.DEFAULT_THRESHOLD,
    initialWaitForTripleTap: Boolean = false,
    initialGyroscopeEnabled: Boolean = true,
) {
    enum class TapEvent {
        NONE,
        PENDING_DOUBLE_TAP,
        DOUBLE_TAP,
        TRIPLE_TAP,
    }

    data class SampleResult(
        val filteredZ: Float,
        val tapConfirmed: Boolean,
        val event: TapEvent,
        val cancelPendingDoubleTap: Boolean = false,
        val rejectionReason: String? = null,
    )

    companion object {
        const val GYRO_WINDOW_NS = 120_000_000L
        const val GYRO_MAX_CEILING_RAD_S = 3.5f
        const val GYRO_MIN_CEILING_RAD_S = 2.0f

        const val Z_DOMINANCE_RATIO = 1.05f

        const val MIN_JERK_AT_LOW_FIRMNESS = 45f
        const val MIN_JERK_AT_MAX_FIRMNESS = 260f

        const val MIN_PULSE_WIDTH_NS = 10_000_000L
        const val MAX_PULSE_WIDTH_NS = 130_000_000L
        const val PULSE_DECAY_SETTLE_NS = 15_000_000L

        const val MIN_QUIET_VALLEY_NS = 15_000_000L
        const val MIN_INTER_TAP_INTERVAL_MS = 130L
        const val MAX_INTER_TAP_INTERVAL_MS = 500L
        const val TRIPLE_TAP_WAIT_WINDOW_MS = 500L
        const val TRIPLE_TAP_CONFIRM_GRACE_MS = 80L
        const val COOLDOWN_MS = 800L

        const val REJECTION_PHONE_ROTATED = "Phone rotated"
        const val REJECTION_SIDE_BUMP = "Side bump"
        const val REJECTION_TOO_SOFT_SLOW = "Too soft/slow"
        const val REJECTION_TOO_BROAD = "Too broad"
        const val REJECTION_TOO_CLOSE_NO_VALLEY = "Too close/no valley"

        private const val MIN_INTER_TAP_INTERVAL_NS = MIN_INTER_TAP_INTERVAL_MS * 1_000_000L
        private const val MAX_INTER_TAP_INTERVAL_NS = MAX_INTER_TAP_INTERVAL_MS * 1_000_000L
        private const val TRIPLE_TAP_WAIT_WINDOW_NS = TRIPLE_TAP_WAIT_WINDOW_MS * 1_000_000L
        private const val COOLDOWN_NS = COOLDOWN_MS * 1_000_000L

        private const val GYRO_BUFFER_CAPACITY = 64
        private const val BASELINE_EMA_TAU_SEC = 0.25f
        private const val GRAVITY_LPF_TAU_SEC = 0.18f
        private const val MAX_SAMPLE_GAP_NS = 250_000_000L
        private const val MAX_PREV_QUIET_BACKTRACK_NS = 25_000_000L
        private const val BROAD_BASELINE_RESUME_NS = 150_000_000L

        fun firmnessFraction(threshold: Float): Float {
            val span = (BackTapDefaults.MAX_THRESHOLD - BackTapDefaults.MIN_THRESHOLD)
                .coerceAtLeast(0.1f)
            return ((threshold - BackTapDefaults.MIN_THRESHOLD) / span).coerceIn(0f, 1f)
        }

        fun gyroCeilingRadPerSec(threshold: Float): Float {
            val f = firmnessFraction(threshold)
            return GYRO_MAX_CEILING_RAD_S - f * (GYRO_MAX_CEILING_RAD_S - GYRO_MIN_CEILING_RAD_S)
        }

        fun minJerkThresholdMps3(threshold: Float): Float {
            val f = firmnessFraction(threshold)
            return MIN_JERK_AT_LOW_FIRMNESS + f * (MIN_JERK_AT_MAX_FIRMNESS - MIN_JERK_AT_LOW_FIRMNESS)
        }

        fun sanitizeThreshold(value: Float): Float = value.coerceAtLeast(0.1f)
    }

    @Volatile
    var tapThreshold: Float = sanitizeThreshold(initialThreshold)
        set(value) {
            if (!value.isNaN() && !value.isInfinite()) {
                field = sanitizeThreshold(value)
            }
        }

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
    private var pulseReportedBroadRejection: Boolean = false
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

    // Multi-tap rhythm state
    private var firstTapPeakNs: Long = -1L
    private var secondTapPeakNs: Long = -1L
    private var cooldownUntilNs: Long = -1L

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

        lastQuietSampleNs = -1L
        quietRunStartNs = -1L
        maxQuietRunSinceLastTapNs = 0L
        lastTapDecayNs = -1L

        firstTapPeakNs = -1L
        secondTapPeakNs = -1L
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
            return SampleResult(filteredZ = 0f, tapConfirmed = false, event = TapEvent.NONE)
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
            return SampleResult(filteredZ = 0f, tapConfirmed = false, event = TapEvent.NONE)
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
            return SampleResult(filteredZ = 0f, tapConfirmed = false, event = TapEvent.NONE)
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
            return SampleResult(filteredZ = 0f, tapConfirmed = false, event = TapEvent.NONE)
        }

        val dtNs = timestampNs - prevAccelTimestampNs
        if (dtNs <= 0L) {
            return SampleResult(filteredZ = 0f, tapConfirmed = false, event = TapEvent.NONE)
        }
        prevAccelTimestampNs = timestampNs

        if (dtNs > MAX_SAMPLE_GAP_NS) {
            baseX = ax
            baseY = ay
            baseZ = az
            prevDz = 0f
            resetPulseState()
            lastQuietSampleNs = timestampNs
            quietRunStartNs = timestampNs
            val expiredEvent = checkPendingDoubleTapExpiry(timestampNs)
            return SampleResult(
                filteredZ = 0f,
                tapConfirmed = false,
                event = expiredEvent,
                cancelPendingDoubleTap = expiredEvent == TapEvent.DOUBLE_TAP,
            )
        }

        val threshold = tapThreshold
        val gyroCeiling = gyroCeilingRadPerSec(threshold)
        val minJerk = minJerkThresholdMps3(threshold)
        val onsetThreshold = (threshold * 0.25f).coerceIn(0.45f, 1.2f)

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

        // High rotation clears a lone pending 1st tap so a lift never pairs with a prior tap,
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
                val valleyStart = if (lastTapDecayNs >= 0L) max(quietRunStartNs, lastTapDecayNs) else quietRunStartNs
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
        var confirmedPrecedingQuietNs = 0L
        var pulseRejectionReason: String? = null

        if (!pulseActive) {
            if (absDz > onsetThreshold) {
                pulseActive = true
                pulseRejectedBroad = false
                pulseReportedBroadRejection = false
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
                if (!pulseReportedBroadRejection && pulsePeakAbsZ >= threshold) {
                    pulseReportedBroadRejection = true
                    pulseRejectionReason = if (gyroscopeEnabled && pulseMaxGyro > gyroCeiling) {
                        REJECTION_PHONE_ROTATED
                    } else {
                        REJECTION_TOO_BROAD
                    }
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
                    if ((timestampNs - pulseBaseStartNs) > MAX_PULSE_WIDTH_NS) {
                        pulseRejectedBroad = true
                        if (!pulseReportedBroadRejection && pulsePeakAbsZ >= threshold) {
                            pulseReportedBroadRejection = true
                            pulseRejectionReason = if (gyroscopeEnabled && pulseMaxGyro > gyroCeiling) {
                                REJECTION_PHONE_ROTATED
                            } else {
                                REJECTION_TOO_BROAD
                            }
                        }
                    }
                } else {
                    if (pulseDecayStartNs < 0L) {
                        pulseDecayStartNs = timestampNs
                        if ((pulseDecayStartNs - pulseBaseStartNs) > MAX_PULSE_WIDTH_NS) {
                            pulseRejectedBroad = true
                            if (!pulseReportedBroadRejection && pulsePeakAbsZ >= threshold) {
                                pulseReportedBroadRejection = true
                                pulseRejectionReason = if (gyroscopeEnabled && pulseMaxGyro > gyroCeiling) {
                                    REJECTION_PHONE_ROTATED
                                } else {
                                    REJECTION_TOO_BROAD
                                }
                            }
                        }
                    } else if ((timestampNs - pulseDecayStartNs) >= PULSE_DECAY_SETTLE_NS) {
                        val pulseWidthNs = pulseDecayStartNs - pulseBaseStartNs
                        val passesPeak = pulsePeakAbsZ >= threshold
                        val passesGyro = !gyroscopeEnabled || pulseMaxGyro <= gyroCeiling
                        val passesZDominance = pulsePeakAbsZ >= Z_DOMINANCE_RATIO * pulsePeakLateral
                        val passesJerk = pulseMaxJerk >= minJerk
                        val passesWidth = pulseWidthNs in MIN_PULSE_WIDTH_NS..MAX_PULSE_WIDTH_NS

                        if (passesPeak && passesGyro && passesZDominance && passesJerk && passesWidth) {
                            confirmedTapPeakZ = pulsePeakAbsZ
                            confirmedTapPeakNs = pulsePeakNs
                            confirmedTapDecayNs = pulseDecayStartNs
                            confirmedPrecedingQuietNs = pulsePrecedingQuietNs
                        } else if (passesPeak) {
                            pulseRejectionReason = when {
                                !passesGyro -> REJECTION_PHONE_ROTATED
                                !passesZDominance -> REJECTION_SIDE_BUMP
                                !passesJerk -> REJECTION_TOO_SOFT_SLOW
                                pulseWidthNs > MAX_PULSE_WIDTH_NS -> REJECTION_TOO_BROAD
                                else -> null
                            }
                        }
                        resetPulseState()
                    }
                }
            }
        }

        // Compute filtered Z-impulse magnitude for the live calibration bar
        val isZDominantSample = absDz >= Z_DOMINANCE_RATIO * lateral
        val liveFilteredZ = when {
            confirmedTapPeakNs >= 0L -> confirmedTapPeakZ
            isGyroGated || pulseRejectedBroad || !isZDominantSample -> 0f
            else -> {
                val effectiveJerk = if (pulseActive) max(instantJerk, pulseMaxJerk) else instantJerk
                val jerkFactor = (effectiveJerk / minJerk).coerceIn(0f, 1f)
                absDz * jerkFactor
            }
        }

        // Handle pending double-tap expiry (wait while a late candidate pulse is mid-flight)
        if (confirmedTapPeakNs < 0L) {
            val expiredEvent = if (!pulseActive) checkPendingDoubleTapExpiry(timestampNs) else TapEvent.NONE
            if (expiredEvent == TapEvent.DOUBLE_TAP) {
                return SampleResult(
                    filteredZ = liveFilteredZ,
                    tapConfirmed = false,
                    event = TapEvent.DOUBLE_TAP,
                    cancelPendingDoubleTap = true,
                    rejectionReason = pulseRejectionReason,
                )
            }
            if (secondTapPeakNs < 0L &&
                firstTapPeakNs >= 0L &&
                !pulseActive &&
                (timestampNs - firstTapPeakNs) > MAX_INTER_TAP_INTERVAL_NS
            ) {
                firstTapPeakNs = -1L
            }
            return SampleResult(
                filteredZ = liveFilteredZ,
                tapConfirmed = false,
                event = TapEvent.NONE,
                rejectionReason = pulseRejectionReason,
            )
        }

        // A valid crisp tap passed all 4 signal gates! Now evaluate cooldown + rhythm + quiet valley.
        val decision = processConfirmedTap(
            confirmTimestampNs = timestampNs,
            tapPeakNs = confirmedTapPeakNs,
            tapDecayNs = confirmedTapDecayNs,
            precedingQuietNs = confirmedPrecedingQuietNs,
        )
        return SampleResult(
            filteredZ = liveFilteredZ,
            tapConfirmed = decision.rejectionReason == null,
            event = decision.event,
            cancelPendingDoubleTap = decision.cancelPendingDoubleTap,
            rejectionReason = decision.rejectionReason,
        )
    }

    /**
     * Expires a pending double-tap when the platform fallback timer fires without further samples.
     * Returns true if a pending double-tap was active and should now fire.
     */
    fun forceExpirePendingDoubleTap(): Boolean {
        if (secondTapPeakNs < 0L) return false
        val expiredEndNs = max(prevAccelTimestampNs, secondTapPeakNs + TRIPLE_TAP_WAIT_WINDOW_NS)
        firstTapPeakNs = -1L
        secondTapPeakNs = -1L
        cooldownUntilNs = expiredEndNs + COOLDOWN_NS
        return true
    }

    private data class ConfirmedTapDecision(
        val event: TapEvent,
        val cancelPendingDoubleTap: Boolean,
        val rejectionReason: String? = null,
    )

    private fun processConfirmedTap(
        confirmTimestampNs: Long,
        tapPeakNs: Long,
        tapDecayNs: Long,
        precedingQuietNs: Long,
    ): ConfirmedTapDecision {
        // First check if an existing pending double-tap expired before this tap's peak
        if (secondTapPeakNs >= 0L && (tapPeakNs - secondTapPeakNs) > TRIPLE_TAP_WAIT_WINDOW_NS) {
            val expiredEndNs = secondTapPeakNs + TRIPLE_TAP_WAIT_WINDOW_NS
            firstTapPeakNs = -1L
            secondTapPeakNs = -1L
            cooldownUntilNs = expiredEndNs + COOLDOWN_NS
            return ConfirmedTapDecision(TapEvent.DOUBLE_TAP, cancelPendingDoubleTap = true)
        }

        if (cooldownUntilNs >= 0L && confirmTimestampNs < cooldownUntilNs) {
            return ConfirmedTapDecision(TapEvent.NONE, cancelPendingDoubleTap = false)
        }

        val initialQuietAfterTapNs = if (quietRunStartNs >= 0L) {
            (confirmTimestampNs - max(quietRunStartNs, tapDecayNs)).coerceAtLeast(0L)
        } else {
            0L
        }

        if (secondTapPeakNs >= 0L) {
            val deltaFromSecondNs = tapPeakNs - secondTapPeakNs
            if (deltaFromSecondNs in MIN_INTER_TAP_INTERVAL_NS..TRIPLE_TAP_WAIT_WINDOW_NS &&
                precedingQuietNs >= MIN_QUIET_VALLEY_NS
            ) {
                firstTapPeakNs = -1L
                secondTapPeakNs = -1L
                lastTapDecayNs = -1L
                maxQuietRunSinceLastTapNs = 0L
                cooldownUntilNs = confirmTimestampNs + COOLDOWN_NS
                return ConfirmedTapDecision(TapEvent.TRIPLE_TAP, cancelPendingDoubleTap = true)
            }
            return ConfirmedTapDecision(
                event = TapEvent.NONE,
                cancelPendingDoubleTap = false,
                rejectionReason = REJECTION_TOO_CLOSE_NO_VALLEY,
            )
        }

        if (firstTapPeakNs < 0L) {
            firstTapPeakNs = tapPeakNs
            lastTapDecayNs = tapDecayNs
            maxQuietRunSinceLastTapNs = initialQuietAfterTapNs
            return ConfirmedTapDecision(TapEvent.NONE, cancelPendingDoubleTap = false)
        }

        val deltaFromFirstNs = tapPeakNs - firstTapPeakNs
        return when {
            deltaFromFirstNs < MIN_INTER_TAP_INTERVAL_NS -> {
                // Bounce floor: ignore too-close tap without advancing firstTapPeakNs
                ConfirmedTapDecision(
                    event = TapEvent.NONE,
                    cancelPendingDoubleTap = false,
                    rejectionReason = REJECTION_TOO_CLOSE_NO_VALLEY,
                )
            }
            deltaFromFirstNs <= MAX_INTER_TAP_INTERVAL_NS -> {
                if (precedingQuietNs < MIN_QUIET_VALLEY_NS) {
                    // Acceleration did not settle into a quiet valley between peaks: reject pair
                    firstTapPeakNs = tapPeakNs
                    lastTapDecayNs = tapDecayNs
                    maxQuietRunSinceLastTapNs = initialQuietAfterTapNs
                    ConfirmedTapDecision(
                        event = TapEvent.NONE,
                        cancelPendingDoubleTap = false,
                        rejectionReason = REJECTION_TOO_CLOSE_NO_VALLEY,
                    )
                } else if (!waitForTripleTap) {
                    firstTapPeakNs = -1L
                    secondTapPeakNs = -1L
                    lastTapDecayNs = -1L
                    maxQuietRunSinceLastTapNs = 0L
                    cooldownUntilNs = confirmTimestampNs + COOLDOWN_NS
                    ConfirmedTapDecision(TapEvent.DOUBLE_TAP, cancelPendingDoubleTap = false)
                } else {
                    secondTapPeakNs = tapPeakNs
                    lastTapDecayNs = tapDecayNs
                    maxQuietRunSinceLastTapNs = initialQuietAfterTapNs
                    ConfirmedTapDecision(TapEvent.PENDING_DOUBLE_TAP, cancelPendingDoubleTap = false)
                }
            }
            else -> {
                // Previous tap expired; promote this tap to the new first tap
                firstTapPeakNs = tapPeakNs
                lastTapDecayNs = tapDecayNs
                maxQuietRunSinceLastTapNs = initialQuietAfterTapNs
                ConfirmedTapDecision(TapEvent.NONE, cancelPendingDoubleTap = false)
            }
        }
    }

    private fun checkPendingDoubleTapExpiry(timestampNs: Long): TapEvent {
        if (secondTapPeakNs >= 0L && (timestampNs - secondTapPeakNs) > TRIPLE_TAP_WAIT_WINDOW_NS) {
            val expiredEndNs = secondTapPeakNs + TRIPLE_TAP_WAIT_WINDOW_NS
            firstTapPeakNs = -1L
            secondTapPeakNs = -1L
            lastTapDecayNs = -1L
            maxQuietRunSinceLastTapNs = 0L
            cooldownUntilNs = expiredEndNs + COOLDOWN_NS
            return TapEvent.DOUBLE_TAP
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
        pulseReportedBroadRejection = false
        pulseBaseStartNs = -1L
        pulsePeakNs = -1L
        pulsePeakAbsZ = 0f
        pulsePeakLateral = 0f
        pulseMaxJerk = 0f
        pulseMaxGyro = 0f
        pulseDecayStartNs = -1L
        pulsePrecedingQuietNs = 0L
    }
}

/**
 * Custom back-of-phone double-tap and triple-tap detector backed by high-rate (200 Hz)
 * [Sensor.TYPE_LINEAR_ACCELERATION] (falling back to high-pass filtered [Sensor.TYPE_ACCELEROMETER])
 * paired with [Sensor.TYPE_GYROSCOPE] rotation gating via [BackTapSignalProcessor].
 */
class BackTapDetector(
    context: Context,
    initialThreshold: Float = BackTapDefaults.DEFAULT_THRESHOLD,
    initialWaitForTripleTap: Boolean = false,
    private val clockMs: () -> Long = { SystemClock.elapsedRealtime() },
    private val onZSample: ((absZ: Float, exceededThreshold: Boolean, rejectionReason: String?) -> Unit)? = null,
    private val onDoubleTap: () -> Unit,
    private val onTripleTap: () -> Unit = {},
) : SensorEventListener {

    constructor(
        context: Context,
        initialThreshold: Float = BackTapDefaults.DEFAULT_THRESHOLD,
        initialWaitForTripleTap: Boolean = false,
        clockMs: () -> Long = { SystemClock.elapsedRealtime() },
        onZSample: (absZ: Float, exceededThreshold: Boolean) -> Unit,
        onDoubleTap: () -> Unit,
        onTripleTap: () -> Unit = {},
    ) : this(
        context = context,
        initialThreshold = initialThreshold,
        initialWaitForTripleTap = initialWaitForTripleTap,
        clockMs = clockMs,
        onZSample = { absZ, exceeded, _ -> onZSample(absZ, exceeded) },
        onDoubleTap = onDoubleTap,
        onTripleTap = onTripleTap,
    )

    companion object {
        const val SENSOR_SAMPLING_PERIOD_US = 5_000
        const val MIN_DOUBLE_TAP_INTERVAL_MS = 120L
        const val MAX_DOUBLE_TAP_INTERVAL_MS = 450L
        const val TRIPLE_TAP_WAIT_WINDOW_MS = 450L
        const val COOLDOWN_MS = 800L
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
        initialThreshold = initialThreshold,
        initialWaitForTripleTap = initialWaitForTripleTap,
        initialGyroscopeEnabled = gyroscopeSensor != null,
    )

    /**
     * Live-updatable Z-axis acceleration threshold (m/s^2).
     * Changes take effect immediately on the next sensor sample without restarting.
     */
    @Volatile
    var tapThreshold: Float = BackTapSignalProcessor.sanitizeThreshold(initialThreshold)
        set(value) {
            if (!value.isNaN() && !value.isInfinite()) {
                val sanitized = BackTapSignalProcessor.sanitizeThreshold(value)
                field = sanitized
                signalProcessor.tapThreshold = sanitized
            }
        }

    /**
     * Live-updatable flag indicating whether double-taps should wait for a potential 3rd tap
     * before firing.
     */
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

    val isGyroscopeAvailable: Boolean
        get() = gyroscopeSensor != null

    private val stateLock = Any()
    private var sensorThread: HandlerThread? = null
    private var sensorHandler: Handler? = null
    private var firstTapTimestampMs: Long = -1L
    private var secondTapTimestampMs: Long = -1L
    private var pendingDoubleTapToken: Long = 0L
    private var pendingDoubleTapRunnable: Runnable? = null
    private var cooldownUntilMs: Long = -1L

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
                scheduleDoubleTapWait = true
            }
        }

        runnableToCancel?.let { mainHandler.removeCallbacks(it) }

        onZSample?.invoke(result.filteredZ, result.tapConfirmed, result.rejectionReason)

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
                val delayMs = BackTapSignalProcessor.TRIPLE_TAP_WAIT_WINDOW_MS +
                    BackTapSignalProcessor.TRIPLE_TAP_CONFIRM_GRACE_MS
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

    /**
     * Evaluates a single pre-extracted Z-axis impulse spike at [timestampMs].
     * Kept for backwards compatibility with legacy direct-spike rhythm tests.
     */
    internal fun processZSample(absZ: Float, timestampMs: Long): Boolean {
        val threshold = tapThreshold
        val exceeded = absZ > threshold

        onZSample?.invoke(absZ, exceeded, null)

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
                            // Bounce/ringing floor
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
        signalProcessor.reset()
        firstTapTimestampMs = -1L
        secondTapTimestampMs = -1L
        cooldownUntilMs = -1L
        pendingDoubleTapToken += 1L
        val pending = pendingDoubleTapRunnable
        pendingDoubleTapRunnable = null
        return pending
    }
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
