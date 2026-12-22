package com.example

import com.example.model.BackTapCalibrationProfile
import com.example.model.BackTapTolerance
import com.example.service.BackTapCalibrationAverager
import com.example.service.BackTapRecordedSample
import com.example.service.BackTapSignalProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class BackTapDetectorTest {

    private companion object {
        const val SAMPLE_PERIOD_MS = 5L // 200 Hz
        const val NS_PER_MS = 1_000_000L
    }

    private data class StreamOutcome(
        val doubleTaps: Int,
        val tripleTaps: Int,
        val pendingDoubleTaps: Int,
    )

    private class SyntheticStreamRunner(
        private val processor: BackTapSignalProcessor,
        private val useRawAccelerometerWithGravity: Boolean = false,
    ) {
        var nowMs: Long = 0L
            private set
        var doubleTaps: Int = 0
            private set
        var tripleTaps: Int = 0
            private set
        var pendingDoubleTaps: Int = 0
            private set

        fun feedQuiet(
            durationMs: Long,
            gx: Float = 0.05f,
            gy: Float = 0.03f,
            gz: Float = 0.02f,
            ax: Float = 0f,
            ay: Float = 0f,
        ) {
            val steps = (durationMs / SAMPLE_PERIOD_MS).toInt()
            repeat(steps) {
                stepSample(ax = ax, ay = ay, az = 0f, gx = gx, gy = gy, gz = gz)
            }
        }

        fun feedHalfSineImpulse(
            widthMs: Long,
            peakZ: Float,
            peakX: Float = 0.2f,
            peakY: Float = 0.15f,
            gyroX: Float = 0.15f,
            gyroY: Float = 0.10f,
            gyroZ: Float = 0.05f,
        ) {
            val steps = (widthMs / SAMPLE_PERIOD_MS).toInt().coerceAtLeast(1)
            for (i in 1..steps) {
                val phase = i.toDouble() / steps.toDouble()
                val envelope = sin(PI * phase).toFloat().coerceAtLeast(0f)
                stepSample(
                    ax = peakX * envelope,
                    ay = peakY * envelope,
                    az = peakZ * envelope,
                    gx = gyroX,
                    gy = gyroY,
                    gz = gyroZ,
                )
            }
        }

        fun stepSample(
            ax: Float,
            ay: Float,
            az: Float,
            gx: Float = 0f,
            gy: Float = 0f,
            gz: Float = 0f,
        ) {
            nowMs += SAMPLE_PERIOD_MS
            val tsNs = nowMs * NS_PER_MS
            processor.onGyroscopeSample(tsNs, gx, gy, gz)
            val result = if (useRawAccelerometerWithGravity) {
                processor.onRawAccelerometerSample(tsNs, ax, ay, az + 9.81f)
            } else {
                processor.onLinearAccelerationSample(tsNs, ax, ay, az)
            }
            when (result.event) {
                BackTapSignalProcessor.TapEvent.PENDING_DOUBLE_TAP -> pendingDoubleTaps += 1
                BackTapSignalProcessor.TapEvent.DOUBLE_TAP -> doubleTaps += 1
                BackTapSignalProcessor.TapEvent.TRIPLE_TAP -> tripleTaps += 1
                BackTapSignalProcessor.TapEvent.NONE -> Unit
            }
        }

        fun outcome(): StreamOutcome = StreamOutcome(
            doubleTaps = doubleTaps,
            tripleTaps = tripleTaps,
            pendingDoubleTaps = pendingDoubleTaps,
        )
    }

    @Test
    fun crispDoubleTapTriggersImmediatelyWhenTripleTapDisabled() {
        val processor = BackTapSignalProcessor(
            initialTolerance = BackTapTolerance.BALANCED,
            initialWaitForTripleTap = false,
        )
        val runner = SyntheticStreamRunner(processor)

        runner.feedQuiet(durationMs = 100L)
        runner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.5f)
        runner.feedQuiet(durationMs = 195L) // ~220 ms peak-to-peak
        runner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.2f)
        runner.feedQuiet(durationMs = 80L)

        val outcome = runner.outcome()
        assertEquals(1, outcome.doubleTaps)
        assertEquals(0, outcome.tripleTaps)
    }

    @Test
    fun crispTripleTapTriggersTripleAndSuppressesDoubleWhenWaitEnabled() {
        val processor = BackTapSignalProcessor(
            initialTolerance = BackTapTolerance.BALANCED,
            initialWaitForTripleTap = true,
        )
        val runner = SyntheticStreamRunner(processor)

        runner.feedQuiet(durationMs = 100L)
        runner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.6f)
        runner.feedQuiet(durationMs = 185L) // ~210 ms peak-to-peak
        runner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.4f)
        runner.feedQuiet(durationMs = 185L) // ~210 ms peak-to-peak
        runner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.8f)
        runner.feedQuiet(durationMs = 600L)

        val outcome = runner.outcome()
        assertEquals(0, outcome.doubleTaps)
        assertEquals(1, outcome.tripleTaps)
        assertEquals(1, outcome.pendingDoubleTaps)
    }

    @Test
    fun crispDoubleTapFiresAfterWaitWindowWhenNoThirdTapArrives() {
        val processor = BackTapSignalProcessor(
            initialTolerance = BackTapTolerance.BALANCED,
            initialWaitForTripleTap = true,
        )
        val runner = SyntheticStreamRunner(processor)

        runner.feedQuiet(durationMs = 100L)
        runner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.5f)
        runner.feedQuiet(durationMs = 200L)
        runner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.3f)
        runner.feedQuiet(durationMs = 580L)

        val outcome = runner.outcome()
        assertEquals(1, outcome.doubleTaps)
        assertEquals(0, outcome.tripleTaps)
    }

    @Test
    fun handHeldCasedDoubleTapWithWobbleAndLateralRingRegistersReliably() {
        val processor = BackTapSignalProcessor(
            initialTolerance = BackTapTolerance.BALANCED,
            initialWaitForTripleTap = false,
        )
        val runner = SyntheticStreamRunner(processor)

        runner.feedQuiet(durationMs = 100L)
        // Wider 85 ms damped pulse through a phone case with realistic hand wobble (1.8 rad/s)
        runner.feedHalfSineImpulse(
            widthMs = 85L,
            peakZ = 3.8f,
            peakX = 2.0f,
            peakY = 1.6f,
            gyroX = 1.8f,
            gyroY = 0.4f,
            gyroZ = 0.2f,
        )
        // Residual lateral vibration during valley (Z is quiet, X/Y still vibrating) + 460 ms cadence
        runner.feedQuiet(durationMs = 375L, ax = 1.5f, ay = 1.2f, gx = 0.9f, gy = 0.3f, gz = 0.1f)
        runner.feedHalfSineImpulse(
            widthMs = 85L,
            peakZ = 3.6f,
            peakX = 1.8f,
            peakY = 1.5f,
            gyroX = 1.7f,
            gyroY = 0.4f,
            gyroZ = 0.2f,
        )
        runner.feedQuiet(durationMs = 100L)

        val outcome = runner.outcome()
        assertEquals(1, outcome.doubleTaps)
        assertEquals(0, outcome.tripleTaps)
    }

    @Test
    fun broadPulseBetweenTapsDoesNotWipeFirstTap() {
        val processor = BackTapSignalProcessor(
            initialTolerance = BackTapTolerance.BALANCED,
            initialWaitForTripleTap = false,
        )
        val runner = SyntheticStreamRunner(processor)

        runner.feedQuiet(durationMs = 100L)
        // First crisp tap at ~115 ms
        runner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.5f)
        runner.feedQuiet(durationMs = 30L)
        // Broad 160 ms shift in the middle (rejected as too broad, must not wipe firstTapPeakNs)
        runner.feedHalfSineImpulse(widthMs = 160L, peakZ = 3.2f, gyroX = 0.05f, gyroY = 0.05f, gyroZ = 0f)
        runner.feedQuiet(durationMs = 45L)
        // Second crisp tap (~285 ms after first tap peak, within 500 ms window)
        runner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.4f)
        runner.feedQuiet(durationMs = 100L)

        val outcome = runner.outcome()
        assertEquals(1, outcome.doubleTaps)
    }

    @Test
    fun liftingOrTiltingWithHighGyroscopeRotationIsRejectedAcrossAllTolerances() {
        for (tolerance in BackTapTolerance.entries) {
            val processor = BackTapSignalProcessor(
                initialTolerance = tolerance,
                initialWaitForTripleTap = false,
            )
            val runner = SyntheticStreamRunner(processor)

            // Phone rotates briskly at 4.0 rad/s (exceeding max 3.5 rad/s ceiling) before & during spikes
            runner.feedQuiet(durationMs = 100L, gx = 4.0f, gy = 0f, gz = 0f)
            runner.feedHalfSineImpulse(
                widthMs = 25L,
                peakZ = 6.5f,
                gyroX = 4.0f,
                gyroY = 0f,
                gyroZ = 0f,
            )
            runner.feedQuiet(durationMs = 195L, gx = 4.0f, gy = 0f, gz = 0f)
            runner.feedHalfSineImpulse(
                widthMs = 25L,
                peakZ = 6.5f,
                gyroX = 4.0f,
                gyroY = 0f,
                gyroZ = 0f,
            )
            runner.feedQuiet(durationMs = 100L, gx = 4.0f, gy = 0f, gz = 0f)

            val outcome = runner.outcome()
            assertEquals("Lift/tilt should not trigger double-tap at tolerance=$tolerance", 0, outcome.doubleTaps)
            assertEquals("Lift/tilt should not trigger triple-tap at tolerance=$tolerance", 0, outcome.tripleTaps)
        }
    }

    @Test
    fun settingPhoneDownBroad170msZWavesAreRejected() {
        val processor = BackTapSignalProcessor(
            initialTolerance = BackTapTolerance.BALANCED,
            initialWaitForTripleTap = false,
        )
        val runner = SyntheticStreamRunner(processor)

        runner.feedQuiet(durationMs = 100L)
        // Two slow 170 ms waves (> 130 ms default maxPulseWidth) mimicking setting phone down on a desk
        runner.feedHalfSineImpulse(widthMs = 170L, peakZ = 5.5f, gyroX = 0.05f, gyroY = 0.05f, gyroZ = 0f)
        runner.feedQuiet(durationMs = 150L)
        runner.feedHalfSineImpulse(widthMs = 170L, peakZ = 5.5f, gyroX = 0.05f, gyroY = 0.05f, gyroZ = 0f)
        runner.feedQuiet(durationMs = 150L)

        val outcome = runner.outcome()
        assertEquals(0, outcome.doubleTaps)
        assertEquals(0, outcome.tripleTaps)
    }

    @Test
    fun heavyLateralXYMotionOrSideBumpsAreRejected() {
        val processor = BackTapSignalProcessor(
            initialTolerance = BackTapTolerance.BALANCED,
            initialWaitForTripleTap = false,
        )
        val runner = SyntheticStreamRunner(processor)

        runner.feedQuiet(durationMs = 100L)
        // Crisp 25 ms pulses, but lateral hypot(3.5, 2.5) = 4.30 violates |dZ| >= 1.05 * lateral
        runner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.0f, peakX = 3.5f, peakY = 2.5f)
        runner.feedQuiet(durationMs = 195L)
        runner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.0f, peakX = 3.5f, peakY = 2.5f)
        runner.feedQuiet(durationMs = 100L)

        val outcome = runner.outcome()
        assertEquals(0, outcome.doubleTaps)
        assertEquals(0, outcome.tripleTaps)
    }

    @Test
    fun bumpyHandlingWithoutQuietValleyBetweenSpikesIsRejected() {
        val processor = BackTapSignalProcessor(
            initialTolerance = BackTapTolerance.BALANCED,
            initialWaitForTripleTap = false,
        )
        val runner = SyntheticStreamRunner(processor)

        runner.feedQuiet(durationMs = 100L)
        // First crisp spike
        runner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.2f)
        // Immediate bounce 80 ms after first spike (< 130 ms balanced min interval)
        runner.feedQuiet(durationMs = 55L)
        runner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.2f)
        runner.feedQuiet(durationMs = 100L)

        val outcome = runner.outcome()
        assertEquals(0, outcome.doubleTaps)
        assertEquals(0, outcome.tripleTaps)
    }

    @Test
    fun toleranceDynamicallyScalesCalibratedBaselineWithoutReregistering() {
        val calibratedProfile = BackTapCalibrationProfile(
            tapCount = 2,
            tapPeaksMps2 = listOf(6.0f, 6.0f),
            avgPeakMps2 = 6.0f,
            minPeakMps2 = 6.0f,
            avgIntervalMs = 250f,
            avgPulseWidthMs = 45f,
            avgQuietGapMs = 30f,
            avgJerkMps3 = 180f,
            calibratedAtMs = 1_000L,
        )

        val processor = BackTapSignalProcessor(
            initialDoubleProfile = calibratedProfile,
            initialTolerance = BackTapTolerance.STRICT,
            initialWaitForTripleTap = false,
        )

        // Strict minPeak = 6.0 * 0.88 = 5.28 -> lighter 4.5 m/s^2 tap is rejected
        val strictLightRunner = SyntheticStreamRunner(processor)
        strictLightRunner.feedQuiet(durationMs = 100L)
        strictLightRunner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.5f)
        strictLightRunner.feedQuiet(durationMs = 225L) // ~250 ms peak-to-peak
        strictLightRunner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.5f)
        strictLightRunner.feedQuiet(durationMs = 80L)
        assertEquals(0, strictLightRunner.outcome().doubleTaps)

        // Switching Tolerance dynamically to RELAXED (minPeak = 6.0 * 0.68 = 4.08) accepts same 4.5 m/s^2 tap
        processor.tolerance = BackTapTolerance.RELAXED
        processor.reset()
        val relaxedLightRunner = SyntheticStreamRunner(processor)
        relaxedLightRunner.feedQuiet(durationMs = 100L)
        relaxedLightRunner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.5f)
        relaxedLightRunner.feedQuiet(durationMs = 225L)
        relaxedLightRunner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.5f)
        relaxedLightRunner.feedQuiet(durationMs = 80L)
        assertEquals(1, relaxedLightRunner.outcome().doubleTaps)

        // Timing margin: 325 ms interval exceeds STRICT (+15% -> 287.5 ms) but passes RELAXED (+35% -> 337.5 ms)
        processor.tolerance = BackTapTolerance.STRICT
        processor.reset()
        val strictSlowRunner = SyntheticStreamRunner(processor)
        strictSlowRunner.feedQuiet(durationMs = 100L)
        strictSlowRunner.feedHalfSineImpulse(widthMs = 25L, peakZ = 6.2f)
        strictSlowRunner.feedQuiet(durationMs = 300L) // ~325 ms peak-to-peak
        strictSlowRunner.feedHalfSineImpulse(widthMs = 25L, peakZ = 6.2f)
        strictSlowRunner.feedQuiet(durationMs = 80L)
        assertEquals(0, strictSlowRunner.outcome().doubleTaps)

        processor.tolerance = BackTapTolerance.RELAXED
        processor.reset()
        val relaxedSlowRunner = SyntheticStreamRunner(processor)
        relaxedSlowRunner.feedQuiet(durationMs = 100L)
        relaxedSlowRunner.feedHalfSineImpulse(widthMs = 25L, peakZ = 6.2f)
        relaxedSlowRunner.feedQuiet(durationMs = 300L)
        relaxedSlowRunner.feedHalfSineImpulse(widthMs = 25L, peakZ = 6.2f)
        relaxedSlowRunner.feedQuiet(durationMs = 80L)
        assertEquals(1, relaxedSlowRunner.outcome().doubleTaps)
    }

    @Test
    fun calibrationAveragerComputesTwoSampleAverageAndOverwritesProfile() {
        val sample1 = BackTapRecordedSample(
            tapPeaksMps2 = listOf(4.0f, 4.4f),
            intervalsMs = listOf(220f),
            pulseWidthsMs = listOf(30f, 34f),
            quietGapsMs = listOf(28f),
            maxJerksMps3 = listOf(140f, 160f),
        )
        val sample2 = BackTapRecordedSample(
            tapPeaksMps2 = listOf(5.0f, 4.6f),
            intervalsMs = listOf(260f),
            pulseWidthsMs = listOf(36f, 40f),
            quietGapsMs = listOf(32f),
            maxJerksMps3 = listOf(180f, 200f),
        )

        val averaged = BackTapCalibrationAverager.averageSamples(
            targetTapCount = 2,
            sample1 = sample1,
            sample2 = sample2,
            calibratedAtMs = 42_000L,
        )

        assertTrue(averaged.isValidFor(2))
        assertEquals(listOf(4.5f, 4.5f), averaged.tapPeaksMps2)
        assertEquals(4.5f, averaged.avgPeakMps2, 0.01f)
        assertEquals(4.5f, averaged.minPeakMps2, 0.01f)
        assertEquals(240f, averaged.avgIntervalMs, 0.01f)
        assertEquals(35f, averaged.avgPulseWidthMs, 0.01f)
        assertEquals(30f, averaged.avgQuietGapMs, 0.01f)
        assertEquals(170f, averaged.avgJerkMps3, 0.01f)
        assertEquals(42_000L, averaged.calibratedAtMs)

        // Overwriting an existing heavier profile with a newly registered lighter profile takes effect immediately
        val heavyProfile = averaged.copy(
            tapPeaksMps2 = listOf(8.5f, 8.5f),
            avgPeakMps2 = 8.5f,
            minPeakMps2 = 8.5f,
            calibratedAtMs = 10_000L,
        )
        val processor = BackTapSignalProcessor(
            initialDoubleProfile = heavyProfile,
            initialTolerance = BackTapTolerance.BALANCED,
            initialWaitForTripleTap = false,
        )

        val beforeOverwrite = SyntheticStreamRunner(processor)
        beforeOverwrite.feedQuiet(durationMs = 100L)
        beforeOverwrite.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.4f)
        beforeOverwrite.feedQuiet(durationMs = 215L)
        beforeOverwrite.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.4f)
        beforeOverwrite.feedQuiet(durationMs = 80L)
        assertEquals(0, beforeOverwrite.outcome().doubleTaps)

        processor.doubleTapProfile = averaged
        processor.reset()

        val afterOverwrite = SyntheticStreamRunner(processor)
        afterOverwrite.feedQuiet(durationMs = 100L)
        afterOverwrite.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.4f)
        afterOverwrite.feedQuiet(durationMs = 215L)
        afterOverwrite.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.4f)
        afterOverwrite.feedQuiet(durationMs = 80L)
        assertEquals(1, afterOverwrite.outcome().doubleTaps)
    }

    @Test
    fun rawAccelerometerFallbackHighPassFilterDetectsCrispDoubleTap() {
        val processor = BackTapSignalProcessor(
            initialTolerance = BackTapTolerance.BALANCED,
            initialWaitForTripleTap = false,
        )
        val runner = SyntheticStreamRunner(
            processor = processor,
            useRawAccelerometerWithGravity = true,
        )

        runner.feedQuiet(durationMs = 150L)
        runner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.8f)
        runner.feedQuiet(durationMs = 195L)
        runner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.6f)
        runner.feedQuiet(durationMs = 100L)

        assertEquals(1, runner.outcome().doubleTaps)
    }
}
