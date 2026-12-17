package com.example.service

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BackTapDetectorTest {

    @Test
    fun singleHardTapBounceWithin120msDoesNotTrigger() {
        var triggerCount = 0
        val detector = BackTapDetector(
            context = ApplicationProvider.getApplicationContext(),
            initialThreshold = 2.8f,
            onDoubleTap = { triggerCount += 1 },
        )

        assertFalse(detector.processZSample(absZ = 5.2f, timestampMs = 1_000L))
        assertFalse(detector.processZSample(absZ = 4.1f, timestampMs = 1_020L))
        assertFalse(detector.processZSample(absZ = 3.5f, timestampMs = 1_060L))
        assertFalse(detector.processZSample(absZ = 3.1f, timestampMs = 1_119L))
        assertEquals(0, triggerCount)
    }

    @Test
    fun twoSpikesWithin120To450msTriggersAndRespects800msCooldown() {
        var triggerCount = 0
        val detector = BackTapDetector(
            context = ApplicationProvider.getApplicationContext(),
            initialThreshold = 2.8f,
            onDoubleTap = { triggerCount += 1 },
        )

        // First pair: 200 ms apart -> triggers
        assertFalse(detector.processZSample(absZ = 3.4f, timestampMs = 1_000L))
        assertTrue(detector.processZSample(absZ = 3.2f, timestampMs = 1_200L))
        assertEquals(1, triggerCount)

        // Within 800 ms cooldown (until 2_000L): must ignore even valid pairs
        assertFalse(detector.processZSample(absZ = 4.0f, timestampMs = 1_400L))
        assertFalse(detector.processZSample(absZ = 4.0f, timestampMs = 1_650L))
        assertFalse(detector.processZSample(absZ = 4.0f, timestampMs = 1_999L))
        assertEquals(1, triggerCount)

        // After 800 ms cooldown expires (>= 2_000L): next pair triggers cleanly
        assertFalse(detector.processZSample(absZ = 3.1f, timestampMs = 2_000L))
        assertTrue(detector.processZSample(absZ = 3.0f, timestampMs = 2_450L))
        assertEquals(2, triggerCount)
    }

    @Test
    fun gapOver450msPromotesSecondSpikeToNewFirstTap() {
        var triggerCount = 0
        val detector = BackTapDetector(
            context = ApplicationProvider.getApplicationContext(),
            initialThreshold = 2.8f,
            onDoubleTap = { triggerCount += 1 },
        )

        assertFalse(detector.processZSample(absZ = 3.5f, timestampMs = 1_000L))
        // 451 ms later -> too late for pair, becomes new first tap
        assertFalse(detector.processZSample(absZ = 3.5f, timestampMs = 1_451L))
        assertEquals(0, triggerCount)

        // 150 ms after promoted first tap -> triggers
        assertTrue(detector.processZSample(absZ = 3.5f, timestampMs = 1_601L))
        assertEquals(1, triggerCount)
    }

    @Test
    fun liveThresholdUpdateAppliesImmediatelyWithoutRestart() {
        var triggerCount = 0
        val exceededEvents = mutableListOf<Pair<Float, Boolean>>()
        val detector = BackTapDetector(
            context = ApplicationProvider.getApplicationContext(),
            initialThreshold = 5.0f,
            onZSample = { absZ, exceeded -> exceededEvents.add(absZ to exceeded) },
            onDoubleTap = { triggerCount += 1 },
        )

        // Below initial threshold of 5.0f -> does not trigger
        assertFalse(detector.processZSample(absZ = 3.2f, timestampMs = 1_000L))
        assertFalse(detector.processZSample(absZ = 3.2f, timestampMs = 1_200L))
        assertEquals(0, triggerCount)
        assertEquals(listOf(3.2f to false, 3.2f to false), exceededEvents)

        // Lower threshold live to 2.5f -> same 3.2f spikes now trigger immediately
        detector.tapThreshold = 2.5f
        assertFalse(detector.processZSample(absZ = 3.2f, timestampMs = 2_000L))
        assertTrue(detector.processZSample(absZ = 3.2f, timestampMs = 2_180L))
        assertEquals(1, triggerCount)
        assertTrue(exceededEvents.last().second)
    }
}
