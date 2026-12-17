package com.example.service

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import java.util.concurrent.TimeUnit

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

        // First pair: 200 ms apart -> triggers immediately when triple-tap is disabled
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

    @Test
    fun thirdTapWithin120To450msCancelsDoubleTapAndFiresTripleTapWithCooldown() {
        var doubleCount = 0
        var tripleCount = 0
        var fakeNowMs = 1_000L
        val detector = BackTapDetector(
            context = ApplicationProvider.getApplicationContext(),
            initialThreshold = 2.8f,
            initialWaitForTripleTap = true,
            clockMs = { fakeNowMs },
            onDoubleTap = { doubleCount += 1 },
            onTripleTap = { tripleCount += 1 },
        )

        assertFalse(detector.processZSample(absZ = 3.5f, timestampMs = 1_000L))
        fakeNowMs = 1_200L
        // 2nd tap enters wait window rather than firing double-tap immediately
        assertFalse(detector.processZSample(absZ = 3.5f, timestampMs = 1_200L))
        assertEquals(0, doubleCount)
        assertEquals(0, tripleCount)

        // 3rd tap arrives 220ms after 2nd tap -> cancels double-tap and fires triple-tap
        fakeNowMs = 1_420L
        assertTrue(detector.processZSample(absZ = 3.5f, timestampMs = 1_420L))
        assertEquals(0, doubleCount)
        assertEquals(1, tripleCount)

        // Advancing past 450ms must NOT fire the cancelled double-tap
        fakeNowMs = 2_000L
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(600, TimeUnit.MILLISECONDS)
        assertEquals(0, doubleCount)
        assertEquals(1, tripleCount)

        // Within 800ms cooldown (1_420 + 800 = 2_220): taps are ignored
        assertFalse(detector.processZSample(absZ = 4.0f, timestampMs = 2_000L))
        assertFalse(detector.processZSample(absZ = 4.0f, timestampMs = 2_219L))
        assertEquals(0, doubleCount)
        assertEquals(1, tripleCount)

        // After cooldown expires at 2_220ms: next triple tap triggers
        assertFalse(detector.processZSample(absZ = 3.8f, timestampMs = 2_220L))
        assertFalse(detector.processZSample(absZ = 3.8f, timestampMs = 2_420L))
        assertTrue(detector.processZSample(absZ = 3.8f, timestampMs = 2_620L))
        assertEquals(0, doubleCount)
        assertEquals(2, tripleCount)
    }

    @Test
    fun doubleTapFiresWhenTripleTapWaitWindowExpiresWithNoThirdTap() {
        var doubleCount = 0
        var tripleCount = 0
        var fakeNowMs = 1_000L
        val detector = BackTapDetector(
            context = ApplicationProvider.getApplicationContext(),
            initialThreshold = 2.8f,
            initialWaitForTripleTap = true,
            clockMs = { fakeNowMs },
            onDoubleTap = { doubleCount += 1 },
            onTripleTap = { tripleCount += 1 },
        )

        assertFalse(detector.processZSample(absZ = 3.5f, timestampMs = 1_000L))
        fakeNowMs = 1_200L
        assertFalse(detector.processZSample(absZ = 3.5f, timestampMs = 1_200L))
        assertEquals(0, doubleCount)

        // Before 450ms expires -> still pending
        fakeNowMs = 1_649L
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(449, TimeUnit.MILLISECONDS)
        assertEquals(0, doubleCount)
        assertEquals(0, tripleCount)

        // At 450ms -> pending double-tap fires
        fakeNowMs = 1_650L
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.MILLISECONDS)
        assertEquals(1, doubleCount)
        assertEquals(0, tripleCount)
    }

    @Test
    fun bounceWithin120msAfterSecondTapDoesNotTriggerFalseTripleTap() {
        var doubleCount = 0
        var tripleCount = 0
        var fakeNowMs = 1_000L
        val detector = BackTapDetector(
            context = ApplicationProvider.getApplicationContext(),
            initialThreshold = 2.8f,
            initialWaitForTripleTap = true,
            clockMs = { fakeNowMs },
            onDoubleTap = { doubleCount += 1 },
            onTripleTap = { tripleCount += 1 },
        )

        assertFalse(detector.processZSample(absZ = 3.6f, timestampMs = 1_000L))
        fakeNowMs = 1_200L
        assertFalse(detector.processZSample(absZ = 3.6f, timestampMs = 1_200L))
        // Ringing bounce 90ms after 2nd tap -> ignored
        fakeNowMs = 1_290L
        assertFalse(detector.processZSample(absZ = 3.6f, timestampMs = 1_290L))
        assertEquals(0, tripleCount)

        // Window expires cleanly -> fires double-tap only
        fakeNowMs = 1_650L
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(450, TimeUnit.MILLISECONDS)
        assertEquals(1, doubleCount)
        assertEquals(0, tripleCount)
    }

    @Test
    fun disablingWaitForTripleTapLiveFiresDoubleTapImmediately() {
        var doubleCount = 0
        var tripleCount = 0
        val detector = BackTapDetector(
            context = ApplicationProvider.getApplicationContext(),
            initialThreshold = 2.8f,
            initialWaitForTripleTap = true,
            onDoubleTap = { doubleCount += 1 },
            onTripleTap = { tripleCount += 1 },
        )

        detector.waitForTripleTap = false
        assertFalse(detector.processZSample(absZ = 3.4f, timestampMs = 1_000L))
        assertTrue(detector.processZSample(absZ = 3.4f, timestampMs = 1_200L))
        assertEquals(1, doubleCount)
        assertEquals(0, tripleCount)
    }
}
