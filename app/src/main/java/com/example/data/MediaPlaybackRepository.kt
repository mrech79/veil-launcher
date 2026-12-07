package com.example.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import com.example.model.MusicPlaybackState
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class MediaPlaybackRepository(
    context: Context,
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    fun observePlaybackState(): Flow<MusicPlaybackState> = callbackFlow {
        fun readState(configs: List<AudioPlaybackConfiguration>? = null): MusicPlaybackState {
            val activeConfigs = configs ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { audioManager.activePlaybackConfigurations }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            val hasMediaAudio = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                activeConfigs.any { cfg ->
                    val usage = cfg.audioAttributes.usage
                    usage == AudioAttributes.USAGE_MEDIA || usage == AudioAttributes.USAGE_GAME
                }
            } else {
                false
            }
            val playing = audioManager.isMusicActive || hasMediaAudio
            return MusicPlaybackState(
                isPlaying = playing,
                hasActiveSession = playing,
            )
        }

        trySend(readState())

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val callback = object : AudioManager.AudioPlaybackCallback() {
                override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>) {
                    trySend(readState(configs))
                }
            }
            audioManager.registerAudioPlaybackCallback(callback, Handler(Looper.getMainLooper()))

            // Light fallback poll while active to ensure UI reflects external stops promptly
            val poller = launch {
                while (true) {
                    delay(2_500L)
                    trySend(readState())
                }
            }

            awaitClose {
                poller.cancel()
                runCatching { audioManager.unregisterAudioPlaybackCallback(callback) }
            }
        } else {
            val poller = launch {
                while (true) {
                    delay(2_000L)
                    trySend(readState())
                }
            }
            awaitClose { poller.cancel() }
        }
    }.distinctUntilChanged()

    fun togglePlayPause() {
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
    }

    fun skipNext() {
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
    }

    fun skipPrevious() {
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }

    private fun dispatchMediaKey(keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        runCatching {
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        }
    }
}
