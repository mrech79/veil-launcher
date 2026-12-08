package com.example.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.MediaMetadata
import android.media.session.MediaController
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

data class NativeSessionSnapshot(
    val hasBoundController: Boolean = false,
    val packageName: String? = null,
    val isPlaying: Boolean = false,
    val title: String? = null,
    val artist: String? = null,
    val isAudioFallbackPlaying: Boolean = false,
    val audioFallbackPackageName: String? = null,
)

class MediaPlaybackRepository(
    context: Context,
) {
    companion object {
        fun isNativeMediaSessionPlaying(context: Context): Boolean {
            val manager = context.applicationContext
                .getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
                ?: return false
            val controllers = runCatching { manager.getActiveSessions(null) }.getOrNull().orEmpty()
            return controllers.any { controller ->
                val state = controller.playbackState?.state
                state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
            }
        }
    }

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val packageManager = appContext.packageManager
    private val mediaSessionManager =
        appContext.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager

    fun findActiveMediaController(targetPackageName: String? = null): MediaController? {
        val controllers = runCatching {
            mediaSessionManager?.getActiveSessions(null)
        }.getOrNull().orEmpty()
        if (controllers.isEmpty()) return null

        val scoped = if (!targetPackageName.isNullOrBlank()) {
            controllers.filter { it.packageName == targetPackageName }
        } else {
            controllers
        }
        if (scoped.isEmpty()) return null

        return scoped.firstOrNull { controller ->
            val state = controller.playbackState?.state
            state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
        } ?: scoped.firstOrNull { controller ->
            controller.playbackState?.state == PlaybackState.STATE_PAUSED
        } ?: scoped.firstOrNull()
    }

    private fun readNativeSessionSnapshot(
        configs: List<AudioPlaybackConfiguration>? = null,
    ): NativeSessionSnapshot {
        val controller = findActiveMediaController(targetPackageName = null)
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
        val audioFallbackPlaying = audioManager.isMusicActive || hasMediaAudio
        val audioFallbackPkg = resolveAudioConfigPackage(activeConfigs)

        if (controller != null) {
            val pkg = controller.packageName?.takeIf { it.isNotBlank() }
            val pbState = controller.playbackState?.state
            val isPlaying = pbState == PlaybackState.STATE_PLAYING || pbState == PlaybackState.STATE_BUFFERING
            val title = controller.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?.trim()?.takeIf { it.isNotEmpty() }
            val artist = controller.metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?.trim()?.takeIf { it.isNotEmpty() }
            return NativeSessionSnapshot(
                hasBoundController = true,
                packageName = pkg,
                isPlaying = isPlaying,
                title = title,
                artist = artist,
                isAudioFallbackPlaying = audioFallbackPlaying,
                audioFallbackPackageName = audioFallbackPkg,
            )
        }

        return NativeSessionSnapshot(
            hasBoundController = false,
            packageName = null,
            isPlaying = false,
            title = null,
            artist = null,
            isAudioFallbackPlaying = audioFallbackPlaying,
            audioFallbackPackageName = audioFallbackPkg,
        )
    }

    private fun resolveAudioConfigPackage(configs: List<AudioPlaybackConfiguration>): String? {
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

    fun observeNativeSession(): Flow<NativeSessionSnapshot> = callbackFlow {
        var observedController: MediaController? = null
        val controllerCallback = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) {
                trySend(readNativeSessionSnapshot())
            }

            override fun onMetadataChanged(metadata: MediaMetadata?) {
                trySend(readNativeSessionSnapshot())
            }

            override fun onSessionDestroyed() {
                trySend(readNativeSessionSnapshot())
            }
        }

        fun syncControllerCallback() {
            val top = findActiveMediaController(targetPackageName = null)
            if (top?.sessionToken != observedController?.sessionToken) {
                observedController?.let { prev ->
                    runCatching { prev.unregisterCallback(controllerCallback) }
                }
                observedController = top
                if (top != null) {
                    runCatching {
                        top.registerCallback(controllerCallback, Handler(Looper.getMainLooper()))
                    }
                }
            }
        }

        fun emitSnapshot(configs: List<AudioPlaybackConfiguration>? = null) {
            syncControllerCallback()
            trySend(readNativeSessionSnapshot(configs))
        }

        emitSnapshot()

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
                MediaUpdateReceiver.handleBroadcast(appContext, intent)
                emitSnapshot()
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(dynamicReceiver, dynamicMediaFilter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            appContext.registerReceiver(dynamicReceiver, dynamicMediaFilter)
        }

        val sessionListener = MediaSessionManager.OnActiveSessionsChangedListener {
            emitSnapshot()
        }
        val sessionListenerRegistered = runCatching {
            mediaSessionManager?.addOnActiveSessionsChangedListener(
                sessionListener,
                null,
                Handler(Looper.getMainLooper()),
            )
            true
        }.getOrDefault(false)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val callback = object : AudioManager.AudioPlaybackCallback() {
                override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>) {
                    emitSnapshot(configs)
                }
            }
            audioManager.registerAudioPlaybackCallback(callback, Handler(Looper.getMainLooper()))

            val poller = launch {
                while (true) {
                    delay(2_500L)
                    emitSnapshot()
                }
            }

            awaitClose {
                poller.cancel()
                observedController?.let { prev ->
                    runCatching { prev.unregisterCallback(controllerCallback) }
                }
                if (sessionListenerRegistered) {
                    runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionListener) }
                }
                runCatching { appContext.unregisterReceiver(dynamicReceiver) }
                runCatching { audioManager.unregisterAudioPlaybackCallback(callback) }
            }
        } else {
            val poller = launch {
                while (true) {
                    delay(2_000L)
                    emitSnapshot()
                }
            }
            awaitClose {
                poller.cancel()
                observedController?.let { prev ->
                    runCatching { prev.unregisterCallback(controllerCallback) }
                }
                if (sessionListenerRegistered) {
                    runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionListener) }
                }
                runCatching { appContext.unregisterReceiver(dynamicReceiver) }
            }
        }
    }.distinctUntilChanged()

    fun observePlaybackState(): Flow<MusicPlaybackState> = callbackFlow {
        fun buildMusicState(snapshot: NativeSessionSnapshot): MusicPlaybackState {
            val broadcastEvent = MediaUpdateReceiver.latestEvent.value?.takeIf { !it.cleared }
            if (snapshot.hasBoundController && snapshot.isPlaying) {
                return MusicPlaybackState(
                    isPlaying = true,
                    hasActiveSession = true,
                    activePackageName = snapshot.packageName,
                    mediaTitle = snapshot.title,
                    mediaArtist = snapshot.artist,
                    isExternalSource = false,
                    updatedAt = System.currentTimeMillis(),
                )
            }
            if (broadcastEvent != null) {
                return MusicPlaybackState(
                    isPlaying = broadcastEvent.isPlaying == true || snapshot.isAudioFallbackPlaying,
                    hasActiveSession = true,
                    activePackageName = broadcastEvent.packageName ?: snapshot.audioFallbackPackageName,
                    mediaTitle = broadcastEvent.title,
                    mediaArtist = broadcastEvent.artist,
                    isExternalSource = true,
                    updatedAt = broadcastEvent.timestampMs,
                )
            }
            if (snapshot.hasBoundController) {
                return MusicPlaybackState(
                    isPlaying = snapshot.isPlaying,
                    hasActiveSession = true,
                    activePackageName = snapshot.packageName,
                    mediaTitle = snapshot.title,
                    mediaArtist = snapshot.artist,
                    isExternalSource = false,
                    updatedAt = System.currentTimeMillis(),
                )
            }
            return MusicPlaybackState(
                isPlaying = snapshot.isAudioFallbackPlaying,
                hasActiveSession = snapshot.isAudioFallbackPlaying,
                activePackageName = if (snapshot.isAudioFallbackPlaying) snapshot.audioFallbackPackageName else null,
            )
        }

        val collector = launch {
            observeNativeSession().collect { snapshot ->
                trySend(buildMusicState(snapshot))
            }
        }
        val broadcastCollector = launch {
            MediaUpdateReceiver.latestEvent.collect {
                trySend(buildMusicState(readNativeSessionSnapshot()))
            }
        }

        awaitClose {
            collector.cancel()
            broadcastCollector.cancel()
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

    fun dispatchMediaKey(keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        runCatching {
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        }
    }
}
