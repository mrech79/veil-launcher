package com.example.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.MediaMetadata
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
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
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val packageManager = appContext.packageManager
    private val mediaSessionManager =
        appContext.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager

    fun observePlaybackState(): Flow<MusicPlaybackState> = callbackFlow {
        fun readActiveMediaSession(): Triple<String?, Boolean, Pair<String?, String?>>? {
            val controllers = runCatching {
                mediaSessionManager?.getActiveSessions(null)
            }.getOrNull().orEmpty()
            if (controllers.isEmpty()) return null

            val prioritized = controllers.firstOrNull { controller ->
                val state = controller.playbackState?.state
                state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
            } ?: controllers.firstOrNull { controller ->
                controller.playbackState?.state == PlaybackState.STATE_PAUSED
            } ?: controllers.firstOrNull()
                ?: return null

            val pkg = prioritized.packageName?.takeIf { it.isNotBlank() }
            val pbState = prioritized.playbackState?.state
            val isPlaying = pbState == PlaybackState.STATE_PLAYING || pbState == PlaybackState.STATE_BUFFERING
            val title = prioritized.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?.trim()?.takeIf { it.isNotEmpty() }
            val artist = prioritized.metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?.trim()?.takeIf { it.isNotEmpty() }
            return Triple(pkg, isPlaying, title to artist)
        }

        fun resolveAudioConfigPackage(configs: List<AudioPlaybackConfiguration>): String? {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
            for (cfg in configs) {
                val usage = cfg.audioAttributes.usage
                if (usage != AudioAttributes.USAGE_MEDIA && usage != AudioAttributes.USAGE_GAME) continue

                val reflectedPkg = runCatching {
                    val m = cfg.javaClass.getMethod("getClientPackageName")
                    (m.invoke(cfg) as? String)?.trim()?.takeIf { it.isNotEmpty() }
                }.getOrNull()
                if (reflectedPkg != null && reflectedPkg != appContext.packageName) {
                    return reflectedPkg
                }

                val uid = runCatching {
                    val m = cfg.javaClass.getMethod("getClientUid")
                    m.invoke(cfg) as? Int
                }.getOrNull()
                if (uid != null && uid > 1000) {
                    val pkgs = runCatching { packageManager.getPackagesForUid(uid) }.getOrNull()
                    val candidate = pkgs?.firstOrNull { it != appContext.packageName }
                    if (!candidate.isNullOrBlank()) return candidate
                }
            }
            return null
        }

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
            val audioPlaying = audioManager.isMusicActive || hasMediaAudio
            val session = readActiveMediaSession()
            val broadcastEvent = MediaUpdateReceiver.latestEvent.value
                ?.takeIf { !it.cleared }

            val activePackage = session?.first
                ?: resolveAudioConfigPackage(activeConfigs)
                ?: broadcastEvent?.packageName

            val isPlaying = audioPlaying ||
                (session?.second == true) ||
                (broadcastEvent?.isPlaying == true)

            val hasActiveSession = isPlaying || session != null || broadcastEvent != null

            return MusicPlaybackState(
                isPlaying = isPlaying,
                hasActiveSession = hasActiveSession,
                activePackageName = if (hasActiveSession) activePackage else null,
                mediaTitle = session?.third?.first ?: broadcastEvent?.title,
                mediaArtist = session?.third?.second ?: broadcastEvent?.artist,
            )
        }

        trySend(readState())

        val dynamicMediaFilter = IntentFilter().apply {
            addAction(MediaUpdateReceiver.ACTION_UPDATE_MEDIA)
            addAction(MediaUpdateReceiver.ACTION_UPDATE_MEDIA_SHORT)
            addAction("com.android.music.metachanged")
            addAction("com.android.music.playstatechanged")
            addAction("com.spotify.music.playbackstatechanged")
            addAction("com.spotify.music.metadatachanged")
            addAction("com.google.android.music.metachanged")
        }
        val dynamicReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                MediaUpdateReceiver.updateFromExternalBroadcast(intent)
                trySend(readState())
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(dynamicReceiver, dynamicMediaFilter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            appContext.registerReceiver(dynamicReceiver, dynamicMediaFilter)
        }

        val mediaSignalJob = launch {
            MediaUpdateReceiver.latestEvent.collect {
                trySend(readState())
            }
        }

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
                mediaSignalJob.cancel()
                runCatching { appContext.unregisterReceiver(dynamicReceiver) }
                runCatching { audioManager.unregisterAudioPlaybackCallback(callback) }
            }
        } else {
            val poller = launch {
                while (true) {
                    delay(2_000L)
                    trySend(readState())
                }
            }
            awaitClose {
                poller.cancel()
                mediaSignalJob.cancel()
                runCatching { appContext.unregisterReceiver(dynamicReceiver) }
            }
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
