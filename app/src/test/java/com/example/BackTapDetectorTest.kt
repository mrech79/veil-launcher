package com.example

import com.example.model.BackTapDefaults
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
        val confirmedTapCount: Int,
        val maxFilteredZ: Float,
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
        var confirmedTapCount: Int = 0
            private set
        var maxFilteredZ: Float = 0f
            private set

        fun feedQuiet(
            durationMs: Long,
            gx: Float = 0.05f,
            gy: Float = 0.03f,
            gz: Float = 0.02f,
        ) {
            val steps = (durationMs / SAMPLE_PERIOD_MS).toInt()
            repeat(steps) {
                stepSample(ax = 0f, ay = 0f, az = 0f, gx = gx, gy = gy, gz = gz)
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
            if (result.filteredZ > maxFilteredZ) {
                maxFilteredZ = result.filteredZ
            }
            if (result.tapConfirmed) {
                confirmedTapCount += 1
            }
            when (result.event) {
                BackTapSignalProcessor.TapEvent.DOUBLE_TAP -> doubleTaps += 1
                BackTapSignalProcessor.TapEvent.TRIPLE_TAP -> tripleTaps += 1
                else -> Unit
            }
        }

        fun outcome(): StreamOutcome = StreamOutcome(
            doubleTaps = doubleTaps,
            tripleTaps = tripleTaps,
            confirmedTapCount = confirmedTapCount,
            maxFilteredZ = maxFilteredZ,
        )
    }

    @Test
    fun crispDoubleTapTriggersImmediatelyWhenTripleTapDisabled() {
        val processor = BackTapSignalProcessor(
            initialThreshold = BackTapDefaults.DEFAULT_THRESHOLD,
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
        assertEquals(2, outcome.confirmedTapCount)
        assertTrue(outcome.maxFilteredZ >= BackTapDefaults.DEFAULT_THRESHOLD)
    }

    @Test
    fun crispTripleTapTriggersTripleAndSuppressesDoubleWhenWaitEnabled() {
        val processor = BackTapSignalProcessor(
            initialThreshold = BackTapDefaults.DEFAULT_THRESHOLD,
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
        assertEquals(3, outcome.confirmedTapCount)
    }

    @Test
    fun crispDoubleTapFiresAfterWaitWindowWhenNoThirdTapArrives() {
        val processor = BackTapSignalProcessor(
            initialThreshold = BackTapDefaults.DEFAULT_THRESHOLD,
            initialWaitForTripleTap = true,
        )
        val runner = SyntheticStreamRunner(processor)

        runner.feedQuiet(durationMs = 100L)
        runner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.5f)
        runner.feedQuiet(durationMs = 200L)
        runner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.3f)
        runner.feedQuiet(durationMs = 520L)

        val outcome = runner.outcome()
        assertEquals(1, outcome.doubleTaps)
        assertEquals(0, outcome.tripleTaps)
    }

    @Test
    fun liftingOrTiltingWithHighGyroscopeRotationIsRejectedAtDefaultAndMaxFirmness() {
        val thresholds = listOf(BackTapDefaults.DEFAULT_THRESHOLD, BackTapDefaults.MAX_THRESHOLD)
        for (threshold in thresholds) {
            val processor = BackTapSignalProcessor(
                initialThreshold = threshold,
                initialWaitForTripleTap = false,
            )
            val runner = SyntheticStreamRunner(processor)

            // Phone begins rotating at 2.0 rad/s before and during strong Z spikes
            runner.feedQuiet(durationMs = 100L, gx = 2.0f, gy = 0f, gz = 0f)
            runner.feedHalfSineImpulse(
                widthMs = 25L,
                peakZ = threshold + 2.5f,
                gyroX = 2.0f,
                gyroY = 0f,
                gyroZ = 0f,
            )
            runner.feedQuiet(durationMs = 195L, gx = 2.0f, gy = 0f, gz = 0f)
            runner.feedHalfSineImpulse(
                widthMs = 25L,
                peakZ = threshold + 2.5f,
                gyroX = 2.0f,
                gyroY = 0f,
                gyroZ = 0f,
            )
            runner.feedQuiet(durationMs = 100L, gx = 2.0f, gy = 0f, gz = 0f)

            val outcome = runner.outcome()
            assertEquals("Lift/tilt should not trigger double-tap at threshold=$threshold", 0, outcome.doubleTaps)
            assertEquals("Lift/tilt should not trigger triple-tap at threshold=$threshold", 0, outcome.tripleTaps)
            assertEquals("Lift/tilt should not confirm taps at threshold=$threshold", 0, outcome.confirmedTapCount)
            assertEquals("Filtered Z bar should stay suppressed under high rotation", 0f, outcome.maxFilteredZ, 0.001f)
        }
    }

    @Test
    fun settingPhoneDownBroad100msZWavesAreRejected() {
        val processor = BackTapSignalProcessor(
            initialThreshold = BackTapDefaults.DEFAULT_THRESHOLD,
            initialWaitForTripleTap = false,
        )
        val runner = SyntheticStreamRunner(processor)

        runner.feedQuiet(durationMs = 100L)
        // Two slow 100 ms waves mimicking setting phone down & settling on a desk
        runner.feedHalfSineImpulse(widthMs = 100L, peakZ = 5.5f, gyroX = 0.05f, gyroY = 0.05f, gyroZ = 0f)
        runner.feedQuiet(durationMs = 150L)
        runner.feedHalfSineImpulse(widthMs = 100L, peakZ = 5.5f, gyroX = 0.05f, gyroY = 0.05f, gyroZ = 0f)
        runner.feedQuiet(durationMs = 150L)

        val outcome = runner.outcome()
        assertEquals(0, outcome.doubleTaps)
        assertEquals(0, outcome.tripleTaps)
        assertEquals(0, outcome.confirmedTapCount)
    }

    @Test
    fun heavyLateralXYMotionOrSideBumpsAreRejected() {
        val processor = BackTapSignalProcessor(
            initialThreshold = BackTapDefaults.DEFAULT_THRESHOLD,
            initialWaitForTripleTap = false,
        )
        val runner = SyntheticStreamRunner(processor)

        runner.feedQuiet(durationMs = 100L)
        // Crisp 25 ms pulses, but lateral hypot(3.5, 2.0) = 4.03 violates |dZ| >= 1.5 * lateral
        runner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.5f, peakX = 3.5f, peakY = 2.0f)
        runner.feedQuiet(durationMs = 195L)
        runner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.5f, peakX = 3.5f, peakY = 2.0f)
        runner.feedQuiet(durationMs = 100L)

        val outcome = runner.outcome()
        assertEquals(0, outcome.doubleTaps)
        assertEquals(0, outcome.tripleTaps)
        assertEquals(0, outcome.confirmedTapCount)
    }

    @Test
    fun bumpyHandlingWithoutQuietValleyBetweenSpikesIsRejected() {
        val processor = BackTapSignalProcessor(
            initialThreshold = BackTapDefaults.DEFAULT_THRESHOLD,
            initialWaitForTripleTap = false,
        )
        val runner = SyntheticStreamRunner(processor)

        runner.feedQuiet(durationMs = 100L)
        // First crisp spike
        runner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.2f)
        // Only 20 ms quiet (enough to settle Tap 1, NOT enough for 45 ms quiet valley)
        runner.feedQuiet(durationMs = 20L)
        // Continuous bumpy vibration (1.6 m/s^2) preventing a quiet valley
        repeat(28) { idx ->
            val bumpZ = if (idx % 2 == 0) 1.6f else -1.5f
            runner.stepSample(ax = 0.1f, ay = 0.1f, az = bumpZ, gx = 0.1f, gy = 0.1f, gz = 0f)
        }
        // Only 20 ms quiet before second spike
        runner.feedQuiet(durationMs = 20L)
        runner.feedHalfSineImpulse(widthMs = 25L, peakZ = 4.2f)
        runner.feedQuiet(durationMs = 100L)

        val outcome = runner.outcome()
        assertEquals(0, outcome.doubleTaps)
        assertEquals(0, outcome.tripleTaps)
    }

    @Test
    fun maxFirmnessRejectsLightBorderlineTapsThatPassAtLowFirmness() {
        // Light crisp double-tap (~2.6 m/s^2, 25 ms)
        val lowFirmnessProcessor = BackTapSignalProcessor(
            initialThreshold = BackTapDefaults.MIN_THRESHOLD,
            initialWaitForTripleTap = false,
        )
        val lowRunner = SyntheticStreamRunner(lowFirmnessProcessor)
        lowRunner.feedQuiet(durationMs = 100L)
        lowRunner.feedHalfSineImpulse(widthMs = 25L, peakZ = 2.6f)
        lowRunner.feedQuiet(durationMs = 195L)
        lowRunner.feedHalfSineImpulse(widthMs = 25L, peakZ = 2.6f)
        lowRunner.feedQuiet(durationMs = 80L)

        assertEquals(1, lowRunner.outcome().doubleTaps)

        // Same light double-tap at max firmness (8.0 m/s^2) -> strictly rejected
        val maxFirmnessProcessor = BackTapSignalProcessor(
            initialThreshold = BackTapDefaults.MAX_THRESHOLD,
            initialWaitForTripleTap = false,
        )
        val maxLightRunner = SyntheticStreamRunner(maxFirmnessProcessor)
        maxLightRunner.feedQuiet(durationMs = 100L)
        maxLightRunner.feedHalfSineImpulse(widthMs = 25L, peakZ = 2.6f)
        maxLightRunner.feedQuiet(durationMs = 195L)
        maxLightRunner.feedHalfSineImpulse(widthMs = 25L, peakZ = 2.6f)
        maxLightRunner.feedQuiet(durationMs = 80L)

        assertEquals(0, maxLightRunner.outcome().doubleTaps)
        assertEquals(0, maxLightRunner.outcome().confirmedTapCount)

        // Deliberate, firm crisp double-tap (~9.4 m/s^2, 25 ms, low gyro) passes at max firmness
        maxFirmnessProcessor.reset()
        val maxFirmRunner = SyntheticStreamRunner(maxFirmnessProcessor)
        maxFirmRunner.feedQuiet(durationMs = 100L)
        maxFirmRunner.feedHalfSineImpulse(widthMs = 25L, peakZ = 9.4f, gyroX = 0.2f, gyroY = 0.1f, gyroZ = 0.1f)
        maxFirmRunner.feedQuiet(durationMs = 195L)
        maxFirmRunner.feedHalfSineImpulse(widthMs = 25L, peakZ = 9.4f, gyroX = 0.2f, gyroY = 0.1f, gyroZ = 0.1f)
        maxFirmRunner.feedQuiet(durationMs = 80L)

        assertEquals(1, maxFirmRunner.outcome().doubleTaps)
    }

    @Test
    fun rawAccelerometerFallbackHighPassFilterDetectsCrispDoubleTap() {
        val processor = BackTapSignalProcessor(
            initialThreshold = BackTapDefaults.DEFAULT_THRESHOLD,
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
