package com.example.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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

        fun updateFromExternalBroadcast(intent: Intent?) {
            val action = intent?.action ?: return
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
                return
            }

            val prev = _latestEvent.value
            _latestEvent.value = MediaBroadcastEvent(
                packageName = if (cleared) null else (inferredPkg ?: prev?.packageName),
                isPlaying = if (cleared) false else (playing ?: prev?.isPlaying),
                title = if (cleared) null else (title ?: prev?.title),
                artist = if (cleared) null else (artist ?: prev?.artist),
                cleared = cleared,
                timestampMs = System.currentTimeMillis(),
            )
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
        updateFromExternalBroadcast(intent)
    }
}
