package com.example.service

import android.content.Context
import android.media.AudioManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.view.KeyEvent
import com.example.data.MediaPlaybackRepository

internal enum class SkipForwardStrategy {
    CUSTOM_ACTION,
    TRANSPORT_FAST_FORWARD,
    TRANSPORT_SKIP_TO_NEXT,
    MEDIA_KEY_FAST_FORWARD,
}

internal data class SkipForwardResolution(
    val strategy: SkipForwardStrategy,
    val customAction: PlaybackState.CustomAction? = null,
)

/**
 * Media playback control helpers for Back Tap gestures, backed by [MediaSessionManager]
 * active sessions (via [VeilNotificationListener]) with [AudioManager] media-key fallbacks.
 */
object BackTapMediaHelper {

    private val EXCLUDED_CUSTOM_ACTION_TERMS = listOf(
        "back",
        "prev",
        "rewind",
        "replay",
        "thumb",
        "heart",
        "like",
        "shuffle",
        "repeat",
        "speed",
        "sleep",
        "bookmark",
        "favorite",
    )

    private val PRIORITY_FORWARD_TERMS = listOf(
        "skip_forward",
        "skipforward",
        "jump_forward",
        "jumpforward",
        "seek_forward",
        "seekforward",
        "fast_forward",
        "fastforward",
        "forward_15",
        "forward_30",
        "forward15",
        "forward30",
        "skip_ahead",
        "ffwd",
        "forward",
        "ahead",
        "+15",
        "+30",
        "15s",
        "30s",
        "15 sec",
        "30 sec",
    )

    internal fun findSkipForwardCustomAction(
        customActions: List<PlaybackState.CustomAction>?,
    ): PlaybackState.CustomAction? {
        if (customActions.isNullOrEmpty()) return null
        val candidates = customActions.mapNotNull { custom ->
            val actionId = custom.action.orEmpty().lowercase()
            val label = custom.name?.toString().orEmpty().lowercase()
            val combined = "$actionId $label"
            if (combined.isBlank()) return@mapNotNull null
            if (EXCLUDED_CUSTOM_ACTION_TERMS.any { combined.contains(it) }) {
                return@mapNotNull null
            }
            custom to combined
        }
        if (candidates.isEmpty()) return null

        for (term in PRIORITY_FORWARD_TERMS) {
            val match = candidates.firstOrNull { (_, combined) -> combined.contains(term) }
            if (match != null) return match.first
        }
        return candidates.firstOrNull { (_, combined) -> combined.contains("skip") }?.first
    }

    internal fun resolveSkipForwardStrategy(
        playbackState: PlaybackState?,
    ): SkipForwardResolution {
        val custom = findSkipForwardCustomAction(playbackState?.customActions)
        if (custom != null) {
            return SkipForwardResolution(
                strategy = SkipForwardStrategy.CUSTOM_ACTION,
                customAction = custom,
            )
        }
        val actions = playbackState?.actions ?: 0L
        if ((actions and PlaybackState.ACTION_FAST_FORWARD) != 0L) {
            return SkipForwardResolution(SkipForwardStrategy.TRANSPORT_FAST_FORWARD)
        }
        if ((actions and PlaybackState.ACTION_SKIP_TO_NEXT) != 0L) {
            return SkipForwardResolution(SkipForwardStrategy.TRANSPORT_SKIP_TO_NEXT)
        }
        return SkipForwardResolution(SkipForwardStrategy.MEDIA_KEY_FAST_FORWARD)
    }

    fun playPauseActiveMedia(context: Context): Boolean {
        val appContext = context.applicationContext
        val controller = findPrimaryController(appContext)
        if (controller != null) {
            val state = controller.playbackState?.state
            val handled = when {
                MediaPlaybackRepository.isPlayingPlaybackState(state) -> {
                    runCatching {
                        controller.transportControls.pause()
                        true
                    }.getOrDefault(false)
                }
                state == PlaybackState.STATE_PAUSED || state == PlaybackState.STATE_STOPPED -> {
                    runCatching {
                        controller.transportControls.play()
                        true
                    }.getOrDefault(false)
                }
                else -> false
            }
            if (handled) return true
            if (dispatchMediaKeyToController(controller, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)) {
                return true
            }
        }
        return dispatchMediaKeyToAudioManager(appContext, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
    }

    fun skipForwardActiveMedia(context: Context): Boolean {
        val appContext = context.applicationContext
        val controller = findPrimaryController(appContext)
        if (controller != null) {
            val resolution = resolveSkipForwardStrategy(controller.playbackState)
            when (resolution.strategy) {
                SkipForwardStrategy.CUSTOM_ACTION -> {
                    val custom = resolution.customAction
                    if (custom != null && runCatching {
                            controller.transportControls.sendCustomAction(custom, custom.extras)
                            true
                        }.getOrDefault(false)
                    ) {
                        return true
                    }
                }
                SkipForwardStrategy.TRANSPORT_FAST_FORWARD -> {
                    if (runCatching {
                            controller.transportControls.fastForward()
                            true
                        }.getOrDefault(false)
                    ) {
                        return true
                    }
                }
                SkipForwardStrategy.TRANSPORT_SKIP_TO_NEXT -> {
                    if (runCatching {
                            controller.transportControls.skipToNext()
                            true
                        }.getOrDefault(false)
                    ) {
                        return true
                    }
                }
                SkipForwardStrategy.MEDIA_KEY_FAST_FORWARD -> {
                    // Try fastForward() and media key dispatch below
                    if (dispatchMediaKeyToController(controller, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)) {
                        return true
                    }
                    runCatching { controller.transportControls.fastForward() }
                }
            }
            if (dispatchMediaKeyToController(controller, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)) {
                return true
            }
        }
        return dispatchMediaKeyToAudioManager(appContext, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)
    }

    private fun findPrimaryController(appContext: Context): MediaController? {
        if (!VeilNotificationListener.hasNotificationAccess(appContext)) return null
        val manager = appContext.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            ?: return null
        val controllers = runCatching {
            manager.getActiveSessions(VeilNotificationListener.componentName(appContext))
        }.getOrNull()
            .orEmpty()
            .filter { ctrl ->
                val pkg = ctrl.packageName
                !pkg.isNullOrBlank() && pkg != appContext.packageName
            }
        if (controllers.isEmpty()) return null

        return controllers.firstOrNull { MediaPlaybackRepository.isPlayingPlaybackState(it.playbackState?.state) }
            ?: controllers.firstOrNull { MediaPlaybackRepository.isEligibleSessionState(it.playbackState?.state) }
            ?: controllers.firstOrNull()
    }

    private fun dispatchMediaKeyToController(controller: MediaController, keyCode: Int): Boolean {
        val now = SystemClock.uptimeMillis()
        val down = KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0)
        val up = KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0)
        return runCatching {
            val downOk = controller.dispatchMediaButtonEvent(down)
            val upOk = controller.dispatchMediaButtonEvent(up)
            downOk || upOk
        }.getOrDefault(false)
    }

    private fun dispatchMediaKeyToAudioManager(appContext: Context, keyCode: Int): Boolean {
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        val now = SystemClock.uptimeMillis()
        return runCatching {
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
            true
        }.getOrDefault(false)
    }
}
