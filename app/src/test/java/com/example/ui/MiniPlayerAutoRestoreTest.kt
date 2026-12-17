package com.example.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MiniPlayerAutoRestoreTest {

    @Test
    fun staysDismissed_whileSameTrackContinuesPlayingWithoutResume() {
        val sig = buildMediaSessionSignature("com.spotify.music", "Song A", "Artist A")
        val result = resolveMiniPlayerAutoRestore(
            isCurrentlyDismissed = true,
            dismissedSignature = sig,
            dismissedGraceUntilElapsedMs = 0L,
            wasPlaying = true,
            isQualifyingSession = true,
            isPlaying = true,
            currentSignature = sig,
            nowElapsedMs = 5_000L,
        )
        assertTrue(result.isMiniPlayerDismissed)
        assertFalse(result.clearDismissedState)
    }

    @Test
    fun restores_whenPlaybackTransitionsFromPausedToPlaying() {
        val sig = buildMediaSessionSignature("com.spotify.music", "Song A", "Artist A")
        val result = resolveMiniPlayerAutoRestore(
            isCurrentlyDismissed = true,
            dismissedSignature = sig,
            dismissedGraceUntilElapsedMs = 0L,
            wasPlaying = false,
            isQualifyingSession = true,
            isPlaying = true,
            currentSignature = sig,
            nowElapsedMs = 5_000L,
        )
        assertFalse(result.isMiniPlayerDismissed)
        assertTrue(result.clearDismissedState)
    }

    @Test
    fun staysDismissed_duringSwipeRightPauseGraceWindowForSameTrack() {
        val sig = buildMediaSessionSignature("com.spotify.music", "Song A", "Artist A")
        val result = resolveMiniPlayerAutoRestore(
            isCurrentlyDismissed = true,
            dismissedSignature = sig,
            dismissedGraceUntilElapsedMs = 10_000L,
            wasPlaying = false,
            isQualifyingSession = true,
            isPlaying = true,
            currentSignature = sig,
            nowElapsedMs = 9_500L,
        )
        assertTrue(result.isMiniPlayerDismissed)
    }

    @Test
    fun restores_whenTrackChangesWhilePlaying() {
        val sigA = buildMediaSessionSignature("com.spotify.music", "Song A", "Artist A")
        val sigB = buildMediaSessionSignature("com.spotify.music", "Song B", "Artist A")
        val result = resolveMiniPlayerAutoRestore(
            isCurrentlyDismissed = true,
            dismissedSignature = sigA,
            dismissedGraceUntilElapsedMs = 0L,
            wasPlaying = true,
            isQualifyingSession = true,
            isPlaying = true,
            currentSignature = sigB,
            nowElapsedMs = 5_000L,
        )
        assertFalse(result.isMiniPlayerDismissed)
        assertTrue(result.clearDismissedState)
    }

    @Test
    fun restores_whenMediaSourceAppChangesAndStartsPlaying() {
        val spotifySig = buildMediaSessionSignature("com.spotify.music", "Song A", "Artist A")
        val audibleSig = buildMediaSessionSignature("com.audible.application", "Chapter 1", "Author")
        val result = resolveMiniPlayerAutoRestore(
            isCurrentlyDismissed = true,
            dismissedSignature = spotifySig,
            dismissedGraceUntilElapsedMs = 10_000L,
            wasPlaying = true,
            isQualifyingSession = true,
            isPlaying = true,
            currentSignature = audibleSig,
            nowElapsedMs = 9_500L,
        )
        assertFalse(result.isMiniPlayerDismissed)
        assertTrue(result.clearDismissedState)
    }

    @Test
    fun restoresOnResume_whenDismissedAndActiveSessionIsPlaying() {
        val sig = buildMediaSessionSignature("com.spotify.music", "Song A", "Artist A")
        assertTrue(
            shouldRestoreMiniPlayerOnResume(
                isCurrentlyDismissed = true,
                dismissedSignature = sig,
                dismissedGraceUntilElapsedMs = 0L,
                isQualifyingPlaying = true,
                currentSignature = sig,
                nowElapsedMs = 5_000L,
            ),
        )
    }

    @Test
    fun staysDismissedOnResume_whenSessionIsPaused() {
        val sig = buildMediaSessionSignature("com.spotify.music", "Song A", "Artist A")
        assertFalse(
            shouldRestoreMiniPlayerOnResume(
                isCurrentlyDismissed = true,
                dismissedSignature = sig,
                dismissedGraceUntilElapsedMs = 0L,
                isQualifyingPlaying = false,
                currentSignature = sig,
                nowElapsedMs = 5_000L,
            ),
        )
    }
}
