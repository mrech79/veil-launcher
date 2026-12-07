package com.example.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MediaBroadcastEvent(
    val packageName: String?,
    val isPlaying: Boolean?,
    val title: String?,
    val artist: String?,
    val cleared: Boolean,
    val timestampMs: Long,
)

/**
 * Play Creator Program-compliant receiver for optional media session tracking
 * from automation apps (MacroDroid / Tasker) or player state broadcasts.
 */
class MediaUpdateReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_UPDATE_MEDIA = "com.example.ACTION_UPDATE_MEDIA"
        const val ACTION_UPDATE_MEDIA_SHORT = "ACTION_UPDATE_MEDIA"

        private val _latestEvent = MutableStateFlow<MediaBroadcastEvent?>(null)
        val latestEvent: StateFlow<MediaBroadcastEvent?> = _latestEvent.asStateFlow()

        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun clearExternalState() {
            _latestEvent.value = MediaBroadcastEvent(
                packageName = null,
                isPlaying = false,
                title = null,
                artist = null,
                cleared = true,
                timestampMs = System.currentTimeMillis(),
            )
        }

        fun syncOptimisticPlayState(packageName: String, isPlaying: Boolean) {
            val prev = _latestEvent.value
            _latestEvent.value = MediaBroadcastEvent(
                packageName = packageName,
                isPlaying = isPlaying,
                title = prev?.takeIf { !it.cleared && it.packageName == packageName }?.title,
                artist = prev?.takeIf { !it.cleared && it.packageName == packageName }?.artist,
                cleared = false,
                timestampMs = System.currentTimeMillis(),
            )
        }

        fun handleBroadcast(
            context: Context,
            intent: Intent?,
            onFinished: (() -> Unit)? = null,
        ) {
            val action = intent?.action
            if (action == null) {
                onFinished?.invoke()
                return
            }

            val explicitPkg = (intent.getStringExtra("package_name")
                ?: intent.getStringExtra("packageName")
                ?: intent.getStringExtra("app_package"))
                ?.trim()
                ?.takeIf { isValidPackageName(it) }

            val inferredPkg = explicitPkg ?: when {
                action.startsWith("com.spotify.music.") -> "com.spotify.music"
                action.startsWith("com.google.android.music.") -> "com.google.android.music"
                else -> null
            }

            val title = (intent.getStringExtra("title")
                ?: intent.getStringExtra("track")
                ?: intent.getStringExtra("media_title"))
                ?.trim()
                ?.take(120)
                ?.takeIf { it.isNotEmpty() }

            val artist = (intent.getStringExtra("artist")
                ?: intent.getStringExtra("media_artist"))
                ?.trim()
                ?.take(120)
                ?.takeIf { it.isNotEmpty() }

            val playing = parseOptionalBoolean(intent, "playing", "is_playing", "playingState")
            val cleared = parseOptionalBoolean(intent, "cleared") == true

            if (inferredPkg == null && title == null && playing == null && !cleared) {
                onFinished?.invoke()
                return
            }

            val appContext = context.applicationContext
            val lastExternalPkg = _latestEvent.value?.takeIf { !it.cleared }?.packageName
                ?: LauncherPreferencesRepository.latestActiveMediaSnapshot()
                    ?.takeIf { it.isExternalSource }
                    ?.packageName

            val isNativePlayingSync = LauncherPreferencesRepository.isNativeMediaSessionPlayingSync() ||
                MediaPlaybackRepository.isNativeMediaSessionPlaying(appContext)

            if (isNativePlayingSync) {
                // Ignore external broadcasts while a native MediaSession is actively playing,
                // unless clearing that previously tracked external package.
                if (cleared && inferredPkg != null && inferredPkg == lastExternalPkg) {
                    clearExternalState()
                }
                onFinished?.invoke()
                return
            }

            receiverScope.launch {
                try {
                    val prefsRepo = LauncherPreferencesRepository(appContext)
                    val isNativePlayingPersisted = prefsRepo.isNativeMediaSessionPlaying() ||
                        MediaPlaybackRepository.isNativeMediaSessionPlaying(appContext)

                    if (isNativePlayingPersisted) {
                        if (cleared && inferredPkg != null && inferredPkg == lastExternalPkg) {
                            clearExternalState()
                        }
                        return@launch
                    }

                    val applied = prefsRepo.updateActiveMediaFromBroadcast(
                        packageName = inferredPkg,
                        title = title,
                        artist = artist,
                        isPlaying = playing,
                        cleared = cleared,
                        lastExternalPackage = lastExternalPkg,
                    )

                    if (applied) {
                        if (cleared) {
                            clearExternalState()
                        } else {
                            val prev = _latestEvent.value?.takeIf { !it.cleared }
                            val targetPkg = inferredPkg ?: prev?.packageName
                            val samePkg = targetPkg != null && prev?.packageName == targetPkg
                            _latestEvent.value = MediaBroadcastEvent(
                                packageName = targetPkg,
                                isPlaying = playing ?: (if (samePkg) prev?.isPlaying else null) ?: true,
                                title = title ?: if (samePkg) prev?.title else null,
                                artist = artist ?: if (samePkg) prev?.artist else null,
                                cleared = false,
                                timestampMs = System.currentTimeMillis(),
                            )
                        }
                    }
                } finally {
                    onFinished?.invoke()
                }
            }
        }

        private fun isValidPackageName(pkg: String): Boolean {
            if (pkg.isEmpty() || pkg.length > 256) return false
            return pkg.all { ch ->
                ch.isLetterOrDigit() || ch == '.' || ch == '_' || ch == '-'
            }
        }

        private fun parseOptionalBoolean(intent: Intent, vararg keys: String): Boolean? {
            val extras = intent.extras ?: return null
            for (key in keys) {
                if (!extras.containsKey(key)) continue
                return when (val raw = extras.get(key)) {
                    is Boolean -> raw
                    is String -> raw.equals("true", ignoreCase = true) || raw == "1"
                    is Number -> raw.toInt() != 0
                    else -> null
                }
            }
            return null
        }
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        handleBroadcast(context, intent) {
            pendingResult.finish()
        }
    }
}
