package com.example.data

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.model.MusicPlaybackState
import com.example.service.VeilNotificationListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

data class NativeSessionSnapshot(
    val hasBoundController: Boolean = false,
    val packageName: String? = null,
    val isPlaying: Boolean = false,
    val isStrictlyPlaying: Boolean = false,
    val hasValidAudioPlayback: Boolean = false,
    val playbackStateCode: Int? = null,
    val title: String? = null,
    val artist: String? = null,
    val artwork: ImageBitmap? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val positionUpdateElapsedMs: Long = 0L,
    val updatedAt: Long = 0L,
) {
    fun toMusicPlaybackState(): MusicPlaybackState {
        if (!hasBoundController || packageName.isNullOrBlank() || !hasValidAudioPlayback) {
            return MusicPlaybackState()
        }
        return MusicPlaybackState(
            isPlaying = isPlaying,
            hasActiveSession = true,
            activePackageName = packageName,
            mediaTitle = title,
            mediaArtist = artist,
            artwork = artwork,
            positionMs = positionMs,
            durationMs = durationMs,
            playbackSpeed = playbackSpeed,
            positionUpdateElapsedMs = positionUpdateElapsedMs,
            updatedAt = updatedAt,
        )
    }
}

data class SessionSelectionCandidate(
    val index: Int,
    val packageName: String,
    val playbackStateCode: Int?,
    val lastActiveTimestampMs: Long,
    val hasValidAudioPlayback: Boolean = true,
)

class MediaPlaybackRepository(
    context: Context,
) {
    companion object {
        const val SEEK_STEP_MS = 15_000L
        private const val MAX_ARTWORK_DIM_PX = 512

        val HOME_ALLOWED_MEDIA_PACKAGES: Set<String> = setOf(
            "com.spotify.music",
            "com.audible.application",
        )

        val NON_MEDIA_EXCLUDED_PACKAGES: Set<String> = setOf(
            "android",
            "com.android.systemui",
            "com.google.android.apps.maps",
            "com.waze",
            "com.google.android.projection.gearhead",
            "com.android.phone",
            "com.android.server.telecom",
        )

        private val EXCLUDED_NON_MEDIA_AUDIO_USAGES: Set<Int> = setOf(
            AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE,
            AudioAttributes.USAGE_ASSISTANCE_SONIFICATION,
            AudioAttributes.USAGE_ALARM,
            AudioAttributes.USAGE_NOTIFICATION,
            AudioAttributes.USAGE_NOTIFICATION_RINGTONE,
            AudioAttributes.USAGE_NOTIFICATION_EVENT,
            AudioAttributes.USAGE_VOICE_COMMUNICATION,
            AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING,
            AudioAttributes.USAGE_ASSISTANT,
        )

        /**
         * Strictly checks for active [PlaybackState.STATE_PLAYING].
         * Used as the sole playback state allowed to auto-open/expand the Veil Media Player.
         */
        fun isStrictPlayingState(state: Int?): Boolean =
            state == PlaybackState.STATE_PLAYING

        /**
         * Transitional states emitted briefly while skipping/seeking inside an already-open session.
         * Never allowed to auto-open the Veil Media Player on their own.
         */
        fun isTransitionalPlayingState(state: Int?): Boolean {
            return state == PlaybackState.STATE_BUFFERING ||
                state == PlaybackState.STATE_FAST_FORWARDING ||
                state == PlaybackState.STATE_REWINDING ||
                state == PlaybackState.STATE_SKIPPING_TO_NEXT ||
                state == PlaybackState.STATE_SKIPPING_TO_PREVIOUS
        }

        fun isPlayingPlaybackState(state: Int?): Boolean {
            return isStrictPlayingState(state) || isTransitionalPlayingState(state)
        }

        fun isEligibleSessionState(state: Int?): Boolean {
            return isPlayingPlaybackState(state) ||
                state == PlaybackState.STATE_PAUSED
        }

        /**
         * Returns true ONLY when a session is actively playing ([PlaybackState.STATE_PLAYING])
         * with verified audio/media playback and is permitted to auto-open the Veil Media Player.
         */
        fun isAutoOpenPlayingSession(
            packageName: String?,
            playbackStateCode: Int?,
            hasValidAudioPlayback: Boolean,
        ): Boolean {
            val pkg = packageName?.takeIf { it.isNotBlank() } ?: return false
            if (pkg in NON_MEDIA_EXCLUDED_PACKAGES) return false
            if (pkg !in HOME_ALLOWED_MEDIA_PACKAGES) return false
            return isStrictPlayingState(playbackStateCode) && hasValidAudioPlayback
        }

        /**
         * Determines whether a media session qualifies to remain bound on Home (either actively
         * playing or paused/transitioning while a genuine media-style notification is active).
         * Stale, stopped ([PlaybackState.STATE_STOPPED]), empty ([PlaybackState.STATE_NONE]),
         * error, connecting, or non-media sessions are always rejected.
         */
        fun isQualifyingHomeMediaSession(
            packageName: String?,
            playbackStateCode: Int?,
            activeMediaNotificationPackages: Set<String>,
            hasValidAudioPlayback: Boolean = true,
        ): Boolean {
            val pkg = packageName?.takeIf { it.isNotBlank() } ?: return false
            if (pkg in NON_MEDIA_EXCLUDED_PACKAGES) return false
            if (pkg !in HOME_ALLOWED_MEDIA_PACKAGES) return false
            if (!hasValidAudioPlayback) return false
            if (isStrictPlayingState(playbackStateCode)) return true
            if (playbackStateCode == PlaybackState.STATE_PAUSED ||
                isTransitionalPlayingState(playbackStateCode)
            ) {
                return pkg in activeMediaNotificationPackages
            }
            return false
        }

        fun hasValidAudioAttributesUsage(audioUsage: Int?): Boolean {
            if (audioUsage == null) return true
            return audioUsage !in EXCLUDED_NON_MEDIA_AUDIO_USAGES
        }

        fun hasValidMediaContent(
            title: String?,
            artist: String?,
            durationMs: Long,
        ): Boolean {
            return !title.isNullOrBlank() || !artist.isNullOrBlank() || durationMs > 0L
        }

        fun selectBestCandidateIndex(candidates: List<SessionSelectionCandidate>): Int? {
            val eligible = candidates.filter {
                it.packageName.isNotBlank() &&
                    it.packageName !in NON_MEDIA_EXCLUDED_PACKAGES &&
                    it.hasValidAudioPlayback &&
                    isEligibleSessionState(it.playbackStateCode)
            }
            if (eligible.isEmpty()) return null

            val strictlyPlaying = eligible
                .filter { isStrictPlayingState(it.playbackStateCode) }
                .sortedWith(
                    compareByDescending<SessionSelectionCandidate> { it.lastActiveTimestampMs }
                        .thenBy { it.index },
                )
            if (strictlyPlaying.isNotEmpty()) {
                return strictlyPlaying.first().index
            }

            val playing = eligible
                .filter { isPlayingPlaybackState(it.playbackStateCode) }
                .sortedWith(
                    compareByDescending<SessionSelectionCandidate> { it.lastActiveTimestampMs }
                        .thenBy { it.index },
                )
            if (playing.isNotEmpty()) {
                return playing.first().index
            }

            return eligible
                .sortedWith(
                    compareByDescending<SessionSelectionCandidate> { it.lastActiveTimestampMs }
                        .thenBy { it.index },
                )
                .firstOrNull()
                ?.index
        }

        fun selectBestHomeCandidateIndex(
            candidates: List<SessionSelectionCandidate>,
            activeMediaNotificationPackages: Set<String>,
        ): Int? {
            val eligible = candidates.filter {
                isQualifyingHomeMediaSession(
                    packageName = it.packageName,
                    playbackStateCode = it.playbackStateCode,
                    activeMediaNotificationPackages = activeMediaNotificationPackages,
                    hasValidAudioPlayback = it.hasValidAudioPlayback,
                )
            }
            if (eligible.isEmpty()) return null

            val strictlyPlaying = eligible
                .filter { isStrictPlayingState(it.playbackStateCode) }
                .sortedWith(
                    compareByDescending<SessionSelectionCandidate> { it.lastActiveTimestampMs }
                        .thenBy { it.index },
                )
            if (strictlyPlaying.isNotEmpty()) {
                return strictlyPlaying.first().index
            }

            val playing = eligible
                .filter { isPlayingPlaybackState(it.playbackStateCode) }
                .sortedWith(
                    compareByDescending<SessionSelectionCandidate> { it.lastActiveTimestampMs }
                        .thenBy { it.index },
                )
            if (playing.isNotEmpty()) {
                return playing.first().index
            }

            return eligible
                .sortedWith(
                    compareByDescending<SessionSelectionCandidate> { it.lastActiveTimestampMs }
                        .thenBy { it.index },
                )
                .firstOrNull()
                ?.index
        }

        fun computeLivePositionMs(
            positionMs: Long,
            durationMs: Long,
            isPlaying: Boolean,
            playbackSpeed: Float,
            positionUpdateElapsedMs: Long,
            currentElapsedMs: Long = SystemClock.elapsedRealtime(),
        ): Long {
            val safeBase = positionMs.coerceAtLeast(0L)
            val raw = if (isPlaying && positionUpdateElapsedMs > 0L && currentElapsedMs > positionUpdateElapsedMs) {
                val safeSpeed = if (playbackSpeed > 0f) playbackSpeed else 1f
                safeBase + ((currentElapsedMs - positionUpdateElapsedMs) * safeSpeed).toLong()
            } else {
                safeBase
            }
            return if (durationMs > 0L) {
                raw.coerceIn(0L, durationMs)
            } else {
                raw.coerceAtLeast(0L)
            }
        }

        fun computeSeekTargetMs(
            currentPositionMs: Long,
            deltaMs: Long,
            durationMs: Long,
        ): Long {
            val raw = currentPositionMs + deltaMs
            return if (durationMs > 0L) {
                raw.coerceIn(0L, durationMs)
            } else {
                raw.coerceAtLeast(0L)
            }
        }
    }

    private val appContext = context.applicationContext
    private val mediaSessionManager =
        appContext.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
    private val listenerComponent: ComponentName = VeilNotificationListener.componentName(appContext)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val refreshTriggerFlow = MutableStateFlow(0)

    private val sessionActivityLock = Any()
    private val lastActiveMsByToken = mutableMapOf<MediaSession.Token, Long>()
    private var cachedArtworkKey: String? = null
    private var cachedArtworkBitmap: ImageBitmap? = null

    fun refreshSessions() {
        refreshTriggerFlow.value += 1
    }

    private fun isValidAudioMediaController(controller: MediaController): Boolean {
        val pkg = controller.packageName?.takeIf { it.isNotBlank() } ?: return false
        if (pkg == appContext.packageName || pkg in NON_MEDIA_EXCLUDED_PACKAGES) return false

        val playbackInfo = runCatching { controller.playbackInfo }.getOrNull()
        val isRemote = playbackInfo?.playbackType == MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE
        val audioUsage = playbackInfo?.audioAttributes?.usage
        if (!isRemote && !hasValidAudioAttributesUsage(audioUsage)) {
            return false
        }

        val metadata = runCatching { controller.metadata }.getOrNull()
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        val artist = (
            metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM)
            )?.trim()?.takeIf { it.isNotEmpty() }
        val durationMs = (metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
        return hasValidMediaContent(title = title, artist = artist, durationMs = durationMs)
    }

    private fun readActiveSessionsSafely(): List<MediaController> {
        val manager = mediaSessionManager ?: return emptyList()
        if (!VeilNotificationListener.hasNotificationAccess(appContext)) return emptyList()
        return runCatching {
            manager.getActiveSessions(listenerComponent)
        }.getOrNull()
            .orEmpty()
            .filter { controller ->
                val pkg = controller.packageName
                !pkg.isNullOrBlank() &&
                    pkg != appContext.packageName &&
                    pkg !in NON_MEDIA_EXCLUDED_PACKAGES
            }
    }

    fun findActiveMediaController(
        targetPackageName: String? = null,
        controllersOverride: List<MediaController>? = null,
        homeScopedOnly: Boolean = true,
        activeMediaNotificationPackages: Set<String> =
            VeilNotificationListener.snapshotFlow.value.activeMediaNotificationPackages,
    ): MediaController? {
        val controllers = (controllersOverride ?: readActiveSessionsSafely()).filter { controller ->
            val pkg = controller.packageName
            !pkg.isNullOrBlank() &&
                pkg != appContext.packageName &&
                pkg !in NON_MEDIA_EXCLUDED_PACKAGES
        }
        if (controllers.isEmpty()) return null

        val packageFiltered = if (homeScopedOnly) {
            controllers.filter { it.packageName in HOME_ALLOWED_MEDIA_PACKAGES }
        } else {
            controllers
        }
        if (packageFiltered.isEmpty()) return null

        val scoped = if (!targetPackageName.isNullOrBlank()) {
            val matching = packageFiltered.filter { it.packageName == targetPackageName }
            if (matching.isNotEmpty()) matching else packageFiltered
        } else {
            packageFiltered
        }

        val nowElapsed = SystemClock.elapsedRealtime()
        val candidates = synchronized(sessionActivityLock) {
            val activeTokens = scoped.map { it.sessionToken }.toSet()
            lastActiveMsByToken.keys.retainAll(activeTokens)
            scoped.mapIndexed { index, controller ->
                val pbState = controller.playbackState
                val stateCode = pbState?.state
                val validAudio = isValidAudioMediaController(controller)
                val isPlayingNow = isStrictPlayingState(stateCode) && validAudio
                val token = controller.sessionToken
                if (isPlayingNow) {
                    lastActiveMsByToken[token] = nowElapsed
                } else if (token !in lastActiveMsByToken) {
                    val lastUpdate = pbState?.lastPositionUpdateTime?.takeIf { it > 0L } ?: 0L
                    lastActiveMsByToken[token] = lastUpdate
                }
                SessionSelectionCandidate(
                    index = index,
                    packageName = controller.packageName.orEmpty(),
                    playbackStateCode = stateCode,
                    lastActiveTimestampMs = lastActiveMsByToken[token] ?: 0L,
                    hasValidAudioPlayback = validAudio,
                )
            }
        }

        val selectedIdx = if (homeScopedOnly) {
            selectBestHomeCandidateIndex(candidates, activeMediaNotificationPackages)
        } else {
            selectBestCandidateIndex(candidates)
        } ?: return null
        return scoped.getOrNull(selectedIdx)
    }

    private fun extractArtwork(
        packageName: String,
        title: String?,
        artist: String?,
        metadata: MediaMetadata?,
    ): ImageBitmap? {
        if (metadata == null) {
            cachedArtworkKey = null
            cachedArtworkBitmap = null
            return null
        }
        val rawBitmap = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        if (rawBitmap == null || rawBitmap.isRecycled) {
            cachedArtworkKey = null
            cachedArtworkBitmap = null
            return null
        }
        val sig = "$packageName|${title.orEmpty()}|${artist.orEmpty()}|${rawBitmap.width}x${rawBitmap.height}|${rawBitmap.generationId}"
        cachedArtworkBitmap?.let { cached ->
            if (cachedArtworkKey == sig) return cached
        }
        val scaled = scaleArtworkIfNeeded(rawBitmap)
        val imageBitmap = runCatching { scaled.asImageBitmap() }.getOrNull()
        cachedArtworkKey = sig
        cachedArtworkBitmap = imageBitmap
        return imageBitmap
    }

    fun trimMemory() {
        cachedArtworkKey = null
        cachedArtworkBitmap = null
    }

    private fun scaleArtworkIfNeeded(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= 0 || h <= 0) return source
        val maxDim = maxOf(w, h)
        val capDim = minOf(MAX_ARTWORK_DIM_PX, 256)
        val scaled = if (maxDim <= capDim) {
            source
        } else {
            val scale = capDim.toFloat() / maxDim.toFloat()
            val targetW = (w * scale).toInt().coerceAtLeast(1)
            val targetH = (h * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(source, targetW, targetH, true)
        }
        if (scaled.config != Bitmap.Config.RGB_565) {
            val rgb565 = runCatching { scaled.copy(Bitmap.Config.RGB_565, false) }.getOrNull()
            if (rgb565 != null) {
                if (scaled !== source && !scaled.isRecycled) {
                    scaled.recycle()
                }
                return rgb565
            }
        }
        return if (scaled === source) {
            runCatching { source.copy(Bitmap.Config.RGB_565, false) }.getOrNull() ?: source
        } else {
            scaled
        }
    }

    private fun readNativeSessionSnapshot(
        controllersOverride: List<MediaController>? = null,
        activeMediaNotificationPackages: Set<String> =
            VeilNotificationListener.snapshotFlow.value.activeMediaNotificationPackages,
    ): NativeSessionSnapshot {
        val controller = findActiveMediaController(
            targetPackageName = null,
            controllersOverride = controllersOverride,
            homeScopedOnly = true,
            activeMediaNotificationPackages = activeMediaNotificationPackages,
        ) ?: return NativeSessionSnapshot()

        val pkg = controller.packageName?.takeIf { it.isNotBlank() }
            ?: return NativeSessionSnapshot()
        val pbState = controller.playbackState
        val stateCode = pbState?.state
        val validAudioPlayback = isValidAudioMediaController(controller)
        if (!isQualifyingHomeMediaSession(
                packageName = pkg,
                playbackStateCode = stateCode,
                activeMediaNotificationPackages = activeMediaNotificationPackages,
                hasValidAudioPlayback = validAudioPlayback,
            )
        ) {
            return NativeSessionSnapshot()
        }
        val isStrictPlaying = isStrictPlayingState(stateCode) && validAudioPlayback
        val isPlaying = isPlayingPlaybackState(stateCode) && validAudioPlayback
        val metadata = controller.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        val artist = (
            metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM)
            )?.trim()?.takeIf { it.isNotEmpty() }
        val durationMs = (metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
        val rawPositionMs = (pbState?.position ?: 0L).coerceAtLeast(0L)
        val positionMs = if (durationMs > 0L) rawPositionMs.coerceIn(0L, durationMs) else rawPositionMs
        val playbackSpeed = (pbState?.playbackSpeed ?: 1f).let { if (it > 0f) it else 1f }
        val updateElapsed = pbState?.lastPositionUpdateTime?.takeIf { it > 0L }
            ?: SystemClock.elapsedRealtime()
        val artwork = extractArtwork(pkg, title, artist, metadata)

        return NativeSessionSnapshot(
            hasBoundController = true,
            packageName = pkg,
            isPlaying = isPlaying,
            isStrictlyPlaying = isStrictPlaying,
            hasValidAudioPlayback = validAudioPlayback,
            playbackStateCode = stateCode,
            title = title,
            artist = artist,
            artwork = artwork,
            positionMs = positionMs,
            durationMs = durationMs,
            playbackSpeed = playbackSpeed,
            positionUpdateElapsedMs = updateElapsed,
            updatedAt = System.currentTimeMillis(),
        )
    }

    fun observeNativeSession(): Flow<NativeSessionSnapshot> = callbackFlow {
        val registeredControllers = linkedMapOf<MediaSession.Token, Pair<MediaController, MediaController.Callback>>()
        var activeSessionListener: MediaSessionManager.OnActiveSessionsChangedListener? = null

        fun unregisterAllControllerCallbacks() {
            registeredControllers.values.forEach { (ctrl, cb) ->
                runCatching { ctrl.unregisterCallback(cb) }
            }
            registeredControllers.clear()
        }

        fun syncAndEmit(controllersOverride: List<MediaController>? = null) {
            val controllers = (controllersOverride ?: readActiveSessionsSafely()).filter {
                val pkg = it.packageName
                !pkg.isNullOrBlank() &&
                    pkg != appContext.packageName &&
                    pkg !in NON_MEDIA_EXCLUDED_PACKAGES &&
                    pkg in HOME_ALLOWED_MEDIA_PACKAGES
            }
            val currentTokens = controllers.map { it.sessionToken }.toSet()

            val staleTokens = registeredControllers.keys.filter { it !in currentTokens }
            staleTokens.forEach { token ->
                registeredControllers.remove(token)?.let { (ctrl, cb) ->
                    runCatching { ctrl.unregisterCallback(cb) }
                }
            }

            controllers.forEach { controller ->
                val token = controller.sessionToken
                if (token !in registeredControllers) {
                    val cb = object : MediaController.Callback() {
                        override fun onPlaybackStateChanged(state: PlaybackState?) {
                            syncAndEmit()
                        }

                        override fun onMetadataChanged(metadata: MediaMetadata?) {
                            syncAndEmit()
                        }

                        override fun onSessionDestroyed() {
                            synchronized(sessionActivityLock) {
                                lastActiveMsByToken.remove(token)
                            }
                            registeredControllers.remove(token)
                            syncAndEmit()
                        }
                    }
                    val registered = runCatching {
                        controller.registerCallback(cb, mainHandler)
                        true
                    }.getOrDefault(false)
                    if (registered) {
                        registeredControllers[token] = controller to cb
                    }
                }
            }

            trySend(readNativeSessionSnapshot(controllers))
        }

        fun ensureSessionListenerBound() {
            val manager = mediaSessionManager ?: return
            activeSessionListener?.let { prev ->
                runCatching { manager.removeOnActiveSessionsChangedListener(prev) }
                activeSessionListener = null
            }
            if (!VeilNotificationListener.hasNotificationAccess(appContext)) {
                unregisterAllControllerCallbacks()
                trySend(NativeSessionSnapshot())
                return
            }
            val listener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
                syncAndEmit(controllers)
            }
            val added = runCatching {
                manager.addOnActiveSessionsChangedListener(
                    listener,
                    listenerComponent,
                    mainHandler,
                )
                true
            }.getOrDefault(false)
            if (added) {
                activeSessionListener = listener
            }
            syncAndEmit()
        }

        ensureSessionListenerBound()

        val rebindCollector = launch {
            VeilNotificationListener.listenerConnectionTick.collect {
                ensureSessionListenerBound()
            }
        }
        val refreshCollector = launch {
            refreshTriggerFlow.collect {
                ensureSessionListenerBound()
            }
        }
        val mediaNotifCollector = launch {
            VeilNotificationListener.snapshotFlow
                .map { it.activeMediaNotificationPackages }
                .distinctUntilChanged()
                .collect {
                    syncAndEmit()
                }
        }

        awaitClose {
            rebindCollector.cancel()
            refreshCollector.cancel()
            mediaNotifCollector.cancel()
            activeSessionListener?.let { listener ->
                runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(listener) }
            }
            unregisterAllControllerCallbacks()
        }
    }.distinctUntilChanged()

    fun observePlaybackState(): Flow<MusicPlaybackState> = callbackFlow {
        val collector = launch {
            observeNativeSession().collect { snapshot ->
                trySend(snapshot.toMusicPlaybackState())
            }
        }
        awaitClose { collector.cancel() }
    }.distinctUntilChanged()

    fun togglePlayPause(targetPackageName: String? = null) {
        val controller = findActiveMediaController(targetPackageName) ?: return
        val pbState = controller.playbackState?.state
        if (isPlayingPlaybackState(pbState)) {
            runCatching { controller.transportControls.pause() }
        } else {
            runCatching { controller.transportControls.play() }
        }
    }

    fun rewind15s(targetPackageName: String? = null) {
        val controller = findActiveMediaController(targetPackageName) ?: return
        val pb = controller.playbackState
        val durationMs = (controller.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
        val livePos = computeLivePositionMs(
            positionMs = pb?.position ?: 0L,
            durationMs = durationMs,
            isPlaying = isPlayingPlaybackState(pb?.state),
            playbackSpeed = pb?.playbackSpeed ?: 1f,
            positionUpdateElapsedMs = pb?.lastPositionUpdateTime ?: 0L,
        )
        val target = computeSeekTargetMs(livePos, -SEEK_STEP_MS, durationMs)
        runCatching { controller.transportControls.seekTo(target) }
    }

    fun fastForward15s(targetPackageName: String? = null) {
        val controller = findActiveMediaController(targetPackageName) ?: return
        val pb = controller.playbackState
        val durationMs = (controller.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
        val livePos = computeLivePositionMs(
            positionMs = pb?.position ?: 0L,
            durationMs = durationMs,
            isPlaying = isPlayingPlaybackState(pb?.state),
            playbackSpeed = pb?.playbackSpeed ?: 1f,
            positionUpdateElapsedMs = pb?.lastPositionUpdateTime ?: 0L,
        )
        val target = computeSeekTargetMs(livePos, SEEK_STEP_MS, durationMs)
        runCatching { controller.transportControls.seekTo(target) }
    }

    fun seekTo(targetPackageName: String? = null, positionMs: Long) {
        val controller = findActiveMediaController(targetPackageName) ?: return
        val durationMs = (controller.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
        val clamped = if (durationMs > 0L) positionMs.coerceIn(0L, durationMs) else positionMs.coerceAtLeast(0L)
        runCatching { controller.transportControls.seekTo(clamped) }
    }

    fun skipNext(targetPackageName: String? = null) {
        val controller = findActiveMediaController(targetPackageName) ?: return
        runCatching { controller.transportControls.skipToNext() }
    }

    fun skipPrevious(targetPackageName: String? = null) {
        val controller = findActiveMediaController(targetPackageName) ?: return
        runCatching { controller.transportControls.skipToPrevious() }
    }

    fun stopAndCloseSession(targetPackageName: String? = null) {
        val controller = findActiveMediaController(targetPackageName)
        val resolvedPkg = controller?.packageName?.takeIf { it.isNotBlank() }
            ?: targetPackageName?.takeIf { it.isNotBlank() }
        if (controller != null) {
            val pbState = controller.playbackState?.state
            val actions = controller.playbackState?.actions ?: 0L
            if (isPlayingPlaybackState(pbState) || (actions and PlaybackState.ACTION_PAUSE) != 0L) {
                runCatching { controller.transportControls.pause() }
            }
            if ((actions and PlaybackState.ACTION_STOP) != 0L || !isPlayingPlaybackState(pbState)) {
                runCatching { controller.transportControls.stop() }
            }
        }
        if (resolvedPkg != null) {
            VeilNotificationListener.dismissMediaNotificationsForPackage(resolvedPkg)
            mainHandler.postDelayed({
                val current = findActiveMediaController(resolvedPkg)
                val stillPlaying = isStrictPlayingState(current?.playbackState?.state)
                if (!stillPlaying) {
                    VeilNotificationListener.dismissMediaNotificationsForPackage(resolvedPkg)
                }
                refreshSessions()
            }, 250L)
        }
        refreshSessions()
    }
}
