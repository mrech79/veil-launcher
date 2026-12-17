package com.example.service

import android.media.session.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BackTapMediaHelperTest {

    @Test
    fun prefersSkipForwardCustomActionOverRewindLikeAndTransportActions() {
        val rewindAction = PlaybackState.CustomAction.Builder(
            "SEEK_15_SECONDS_BACKWARD",
            "Rewind 15s",
            android.R.drawable.ic_media_rew,
        ).build()
        val thumbAction = PlaybackState.CustomAction.Builder(
            "THUMB_UP",
            "Like",
            android.R.drawable.btn_star,
        ).build()
        val spotifyForwardAction = PlaybackState.CustomAction.Builder(
            "SEEK_15_SECONDS_FORWARD",
            "Forward 15s",
            android.R.drawable.ic_media_ff,
        ).build()

        val state = PlaybackState.Builder()
            .setState(PlaybackState.STATE_PLAYING, 30_000L, 1f)
            .setActions(PlaybackState.ACTION_FAST_FORWARD or PlaybackState.ACTION_SKIP_TO_NEXT)
            .addCustomAction(rewindAction)
            .addCustomAction(thumbAction)
            .addCustomAction(spotifyForwardAction)
            .build()

        val resolution = BackTapMediaHelper.resolveSkipForwardStrategy(state)
        assertEquals(SkipForwardStrategy.CUSTOM_ACTION, resolution.strategy)
        assertEquals("SEEK_15_SECONDS_FORWARD", resolution.customAction?.action)
    }

    @Test
    fun detectsAudibleStylePlus30CustomAction() {
        val rewind30 = PlaybackState.CustomAction.Builder(
            "rewind_30",
            "Rewind 30 sec",
            android.R.drawable.ic_media_rew,
        ).build()
        val forward30 = PlaybackState.CustomAction.Builder(
            "audible_jump_30",
            "+30s",
            android.R.drawable.ic_media_ff,
        ).build()

        val matched = BackTapMediaHelper.findSkipForwardCustomAction(listOf(rewind30, forward30))
        assertEquals("audible_jump_30", matched?.action)
    }

    @Test
    fun ignoresNonForwardCustomActionsAndFallsBackToTransportControls() {
        val repeatAction = PlaybackState.CustomAction.Builder(
            "TOGGLE_REPEAT",
            "Repeat",
            android.R.drawable.ic_menu_rotate,
        ).build()
        val fastForwardState = PlaybackState.Builder()
            .setState(PlaybackState.STATE_PLAYING, 12_000L, 1f)
            .setActions(PlaybackState.ACTION_FAST_FORWARD or PlaybackState.ACTION_SKIP_TO_NEXT)
            .addCustomAction(repeatAction)
            .build()

        assertNull(BackTapMediaHelper.findSkipForwardCustomAction(fastForwardState.customActions))
        val ffResolution = BackTapMediaHelper.resolveSkipForwardStrategy(fastForwardState)
        assertEquals(SkipForwardStrategy.TRANSPORT_FAST_FORWARD, ffResolution.strategy)

        val skipNextOnlyState = PlaybackState.Builder()
            .setState(PlaybackState.STATE_PLAYING, 12_000L, 1f)
            .setActions(PlaybackState.ACTION_SKIP_TO_NEXT)
            .build()
        assertEquals(
            SkipForwardStrategy.TRANSPORT_SKIP_TO_NEXT,
            BackTapMediaHelper.resolveSkipForwardStrategy(skipNextOnlyState).strategy,
        )

        val noActionsState = PlaybackState.Builder()
            .setState(PlaybackState.STATE_PLAYING, 12_000L, 1f)
            .setActions(PlaybackState.ACTION_PLAY_PAUSE)
            .build()
        assertEquals(
            SkipForwardStrategy.MEDIA_KEY_FAST_FORWARD,
            BackTapMediaHelper.resolveSkipForwardStrategy(noActionsState).strategy,
        )
    }
}
