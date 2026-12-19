package com.example

import android.content.Context
import android.os.VibrationEffect
import androidx.test.core.app.ApplicationProvider
import com.example.data.LauncherPreferencesRepository
import com.example.ui.components.ActionButtonChargeTracker
import com.example.ui.components.ActionButtonHapticController
import com.example.ui.components.ActionButtonHapticPerformer
import com.example.ui.components.ChargeHapticSample
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ActionButtonHapticsTest {

    private class FakeHapticPerformer(
        override val supportsAmplitudeControl: Boolean = true,
    ) : ActionButtonHapticPerformer {
        val chargePulses = mutableListOf<ChargeHapticSample>()
        var armDetentCount = 0
        val releaseSnaps = mutableListOf<Boolean>()
        var cancelCount = 0

        override fun performChargePulse(sample: ChargeHapticSample) {
            chargePulses.add(sample)
        }

        override fun performArmDetent() {
            armDetentCount += 1
        }

        override fun performReleaseSnap(charged: Boolean) {
            releaseSnaps.add(charged)
        }

        override fun cancel() {
            cancelCount += 1
        }
    }

    @Test
    fun `action button haptic setting defaults to true, persists in DataStore, and round-trips through backup json`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LauncherPreferencesRepository(context)

        assertTrue(repo.preferencesFlow.first().actionButtonHapticEnabled)

        repo.setActionButtonHapticEnabled(false)
        assertFalse(repo.preferencesFlow.first().actionButtonHapticEnabled)

        val backupOffJson = repo.exportBackupJson()
        assertTrue(backupOffJson.contains("actionButtonHapticEnabled"))

        repo.setActionButtonHapticEnabled(true)
        assertTrue(repo.preferencesFlow.first().actionButtonHapticEnabled)

        assertTrue(repo.importBackupJson(backupOffJson))
        assertFalse(repo.preferencesFlow.first().actionButtonHapticEnabled)

        // Legacy backup without actionButtonHapticEnabled defaults to true
        val legacyJson = """{"schemaVersion": 18, "favoriteAppKeys": []}"""
        assertTrue(repo.importBackupJson(legacyJson))
        assertTrue(repo.preferencesFlow.first().actionButtonHapticEnabled)
    }

    @Test
    fun `charge tracker ramps intensity and cadence up with drag distance and back down when returning`() {
        val tracker = ActionButtonChargeTracker()
        val fullChargePx = 144f
        val density = 2f

        val lowSample = tracker.onDragMove(
            displacementPx = 18f,
            stepDeltaPx = 10f,
            fullChargeDistancePx = fullChargePx,
            density = density,
            supportsAmplitudeControl = true,
            nowMs = 100L,
        )
        val highSample = tracker.onDragMove(
            displacementPx = 140f,
            stepDeltaPx = 20f,
            fullChargeDistancePx = fullChargePx,
            density = density,
            supportsAmplitudeControl = true,
            nowMs = 200L,
        )
        val rampDownSample = tracker.onDragMove(
            displacementPx = 20f,
            stepDeltaPx = 10f,
            fullChargeDistancePx = fullChargePx,
            density = density,
            supportsAmplitudeControl = true,
            nowMs = 300L,
        )

        assertNotNull(lowSample)
        assertNotNull(highSample)
        assertNotNull(rampDownSample)

        assertTrue(highSample!!.charge > lowSample!!.charge)
        assertTrue(highSample.amplitude > lowSample.amplitude)
        assertTrue(highSample.primitiveScale > lowSample.primitiveScale)
        assertTrue(highSample.cadenceMs < lowSample.cadenceMs)

        assertTrue(rampDownSample!!.charge < highSample.charge)
        assertTrue(rampDownSample.amplitude < highSample.amplitude)
        assertTrue(rampDownSample.cadenceMs > highSample.cadenceMs)
    }

    @Test
    fun `charge tracker throttles rapid pointer events within cadence window`() {
        val tracker = ActionButtonChargeTracker()
        val first = tracker.onDragMove(
            displacementPx = 40f,
            stepDeltaPx = 12f,
            fullChargeDistancePx = 144f,
            density = 2f,
            supportsAmplitudeControl = true,
            nowMs = 1_000L,
        )
        assertNotNull(first)

        // 8ms later is well below cadenceMs -> throttled out
        val throttled = tracker.onDragMove(
            displacementPx = 52f,
            stepDeltaPx = 12f,
            fullChargeDistancePx = 144f,
            density = 2f,
            supportsAmplitudeControl = true,
            nowMs = 1_008L,
        )
        assertNull(throttled)

        // Once cadenceMs elapses, next pulse fires cleanly
        val next = tracker.onDragMove(
            displacementPx = 64f,
            stepDeltaPx = 12f,
            fullChargeDistancePx = 144f,
            density = 2f,
            supportsAmplitudeControl = true,
            nowMs = 1_000L + first!!.cadenceMs + 2L,
        )
        assertNotNull(next)
    }

    @Test
    fun `non-amplitude fallback uses DEFAULT_AMPLITUDE and wider cadence while still ramping`() {
        val tracker = ActionButtonChargeTracker()
        val lowFallback = tracker.onDragMove(
            displacementPx = 20f,
            stepDeltaPx = 16f,
            fullChargeDistancePx = 144f,
            density = 2f,
            supportsAmplitudeControl = false,
            nowMs = 100L,
        )
        val highFallback = tracker.onDragMove(
            displacementPx = 144f,
            stepDeltaPx = 16f,
            fullChargeDistancePx = 144f,
            density = 2f,
            supportsAmplitudeControl = false,
            nowMs = 260L,
        )

        assertNotNull(lowFallback)
        assertNotNull(highFallback)
        assertEquals(VibrationEffect.DEFAULT_AMPLITUDE, lowFallback!!.amplitude)
        assertEquals(VibrationEffect.DEFAULT_AMPLITUDE, highFallback!!.amplitude)
        assertTrue(highFallback.cadenceMs < lowFallback.cadenceMs)
        assertTrue(highFallback.durationMs > lowFallback.durationMs)
    }

    @Test
    fun `controller gates all haptics when disabled and triggers charged release snap when enabled`() {
        val performer = FakeHapticPerformer(supportsAmplitudeControl = true)
        val controller = ActionButtonHapticController(
            performer = performer,
            dispatchSynchronously = true,
        )

        // Disabled -> zero pulses, detents, or release snaps
        controller.onDragMove(
            enabled = false,
            displacementPx = 90f,
            stepDeltaPx = 24f,
            fullChargeDistancePx = 144f,
            density = 2f,
            nowMs = 100L,
        )
        controller.triggerArmDetent(enabled = false)
        controller.triggerReleaseSnap(enabled = false, forceCharged = true)
        assertTrue(performer.chargePulses.isEmpty())
        assertEquals(0, performer.armDetentCount)
        assertTrue(performer.releaseSnaps.isEmpty())

        // Enabled -> emits charging pulse, arm detent, and crisp charged release snap
        controller.onDragMove(
            enabled = true,
            displacementPx = 96f,
            stepDeltaPx = 24f,
            fullChargeDistancePx = 144f,
            density = 2f,
            nowMs = 200L,
        )
        controller.triggerArmDetent(enabled = true)
        controller.triggerReleaseSnap(enabled = true)

        assertEquals(1, performer.chargePulses.size)
        assertEquals(1, performer.armDetentCount)
        assertEquals(listOf(true), performer.releaseSnaps)

        controller.release()
        assertEquals(1, performer.cancelCount)
    }
}
