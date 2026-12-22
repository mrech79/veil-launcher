package com.example.service

import androidx.test.core.app.ApplicationProvider
import com.example.model.BackTapCalibrationProfile
import com.example.model.BackTapTolerance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.PI
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
class BackTapDetectorTest {

    private companion object {
        const val SAMPLE_PERIOD_MS = 5L
        const val NS_PER_MS = 1_000_000L
    }

    private class SignalFeeder(
        private val processor: BackTapSignalProcessor,
    ) {
        var nowMs: Long = 0L
        var doubleCount: Int = 0
        var tripleCount: Int = 0

        fun quiet(durationMs: Long) {
            val steps = (durationMs / SAMPLE_PERIOD_MS).toInt()
            repeat(steps) {
                step(az = 0f)
            }
        }

        fun tap(peakZ: Float, widthMs: Long = 25L) {
            val steps = (widthMs / SAMPLE_PERIOD_MS).toInt().coerceAtLeast(1)
            for (i in 1..steps) {
                val env = sin(PI * i / steps).toFloat().coerceAtLeast(0f)
                step(az = peakZ * env)
            }
        }

        private fun step(az: Float) {
            nowMs += SAMPLE_PERIOD_MS
            val tsNs = nowMs * NS_PER_MS
            processor.onGyroscopeSample(tsNs, 0.05f, 0.05f, 0.02f)
            val result = processor.onLinearAccelerationSample(tsNs, 0.1f, 0.1f, az)
            when (result.event) {
                BackTapSignalProcessor.TapEvent.DOUBLE_TAP -> doubleCount += 1
                BackTapSignalProcessor.TapEvent.TRIPLE_TAP -> tripleCount += 1
                else -> Unit
            }
        }
    }

    @Test
    fun detectorUpdatesProfilesAndToleranceLiveWithoutRestart() {
        val initialProfile = BackTapCalibrationProfile(
            tapCount = 2,
            tapPeaksMps2 = listOf(4.2f, 4.4f),
            avgPeakMps2 = 4.3f,
            minPeakMps2 = 4.2f,
            avgIntervalMs = 230f,
            avgPulseWidthMs = 35f,
            avgQuietGapMs = 25f,
            avgJerkMps3 = 150f,
            calibratedAtMs = 1_000L,
        )
        val replacementProfile = initialProfile.copy(
            tapPeaksMps2 = listOf(5.8f, 5.6f),
            avgPeakMps2 = 5.7f,
            minPeakMps2 = 5.6f,
            avgIntervalMs = 260f,
            calibratedAtMs = 2_000L,
        )
        val tripleProfile = BackTapCalibrationProfile(
            tapCount = 3,
            tapPeaksMps2 = listOf(4.0f, 4.1f, 4.2f),
            avgPeakMps2 = 4.1f,
            minPeakMps2 = 4.0f,
            avgIntervalMs = 210f,
            avgPulseWidthMs = 32f,
            avgQuietGapMs = 24f,
            avgJerkMps3 = 140f,
            calibratedAtMs = 3_000L,
        )

        val detector = BackTapDetector(
            context = ApplicationProvider.getApplicationContext(),
            initialDoubleProfile = initialProfile,
            initialTripleProfile = null,
            initialTolerance = BackTapTolerance.BALANCED,
            initialWaitForTripleTap = false,
            onDoubleTap = {},
            onTripleTap = {},
        )

        assertEquals(initialProfile, detector.doubleTapProfile)
        assertNull(detector.tripleTapProfile)
        assertEquals(BackTapTolerance.BALANCED, detector.tolerance)
        assertFalse(detector.waitForTripleTap)

        detector.doubleTapProfile = replacementProfile
        detector.tripleTapProfile = tripleProfile
        detector.tolerance = BackTapTolerance.STRICT
        detector.waitForTripleTap = true

        assertEquals(replacementProfile, detector.doubleTapProfile)
        assertEquals(tripleProfile, detector.tripleTapProfile)
        assertEquals(BackTapTolerance.STRICT, detector.tolerance)
        assertTrue(detector.waitForTripleTap)
    }

    @Test
    fun twoCrispTapsTriggerAndRespect800msCooldown() {
        val processor = BackTapSignalProcessor(
            initialTolerance = BackTapTolerance.BALANCED,
            initialWaitForTripleTap = false,
        )
        val feeder = SignalFeeder(processor)

        // First valid pair -> triggers
        feeder.quiet(100L)
        feeder.tap(4.2f)
        feeder.quiet(195L)
        feeder.tap(4.1f)
        feeder.quiet(50L)
        assertEquals(1, feeder.doubleCount)

        // Second pair within 800 ms cooldown -> suppressed
        feeder.quiet(120L)
        feeder.tap(4.5f)
        feeder.quiet(195L)
        feeder.tap(4.5f)
        feeder.quiet(50L)
        assertEquals(1, feeder.doubleCount)

        // After 800 ms cooldown expires -> triggers cleanly
        feeder.quiet(600L)
        feeder.tap(4.3f)
        feeder.quiet(195L)
        feeder.tap(4.3f)
        feeder.quiet(50L)
        assertEquals(2, feeder.doubleCount)
    }

    @Test
    fun gapOverMaxIntervalPromotesSecondTapToNewFirstTap() {
        val processor = BackTapSignalProcessor(
            initialTolerance = BackTapTolerance.BALANCED,
            initialWaitForTripleTap = false,
        )
        val feeder = SignalFeeder(processor)

        feeder.quiet(100L)
        feeder.tap(4.2f)
        // Wait 600 ms (> 500 ms balanced max interval) -> second tap becomes new first tap
        feeder.quiet(600L)
        feeder.tap(4.2f)
        feeder.quiet(50L)
        assertEquals(0, feeder.doubleCount)

        // Third tap 220 ms after promoted first tap -> triggers double tap
        feeder.quiet(145L)
        feeder.tap(4.2f)
        feeder.quiet(50L)
        assertEquals(1, feeder.doubleCount)
    }

    @Test
    fun forceExpirePendingDoubleTapFiresOnlyWhenQualified() {
        val processor = BackTapSignalProcessor(
            initialTolerance = BackTapTolerance.BALANCED,
            initialWaitForTripleTap = true,
        )
        val feeder = SignalFeeder(processor)

        assertFalse(processor.forceExpirePendingDoubleTap())

        feeder.quiet(100L)
        feeder.tap(4.3f)
        feeder.quiet(195L)
        feeder.tap(4.3f)
        feeder.quiet(40L)

        // Still inside triple-tap wait window -> hasn't fired yet
        assertEquals(0, feeder.doubleCount)
        assertEquals(0, feeder.tripleCount)

        // Platform timer expires -> fires once, second call returns false
        assertTrue(processor.forceExpirePendingDoubleTap())
        assertFalse(processor.forceExpirePendingDoubleTap())
    }

    @Test
    fun invalidCalibrationProfileFallsBackToSafeDefaults() {
        val invalidDoubleProfile = BackTapCalibrationProfile(
            tapCount = 3, // mismatched tapCount for double-tap
            tapPeaksMps2 = listOf(5.0f, 5.0f, 5.0f),
            avgPeakMps2 = 5.0f,
            minPeakMps2 = 5.0f,
            avgIntervalMs = 220f,
            avgPulseWidthMs = 30f,
            avgQuietGapMs = 25f,
            avgJerkMps3 = 140f,
        )

        val resolved = BackTapSignalProcessor.resolveSpec(
            profile = invalidDoubleProfile,
            tolerance = BackTapTolerance.BALANCED,
            expectedTapCount = 2,
        )
        val defaultSpec = BackTapSignalProcessor.resolveSpec(
            profile = null,
            tolerance = BackTapTolerance.BALANCED,
            expectedTapCount = 2,
        )
        assertEquals(defaultSpec, resolved)
    }
}
