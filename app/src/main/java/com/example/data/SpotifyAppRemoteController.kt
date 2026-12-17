package com.example.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.example.R
import com.example.model.BedtimeSpotifyDefaults
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.android.appremote.api.error.AuthenticationFailedException
import com.spotify.android.appremote.api.error.CouldNotFindSpotifyApp
import com.spotify.android.appremote.api.error.NotLoggedInException
import com.spotify.android.appremote.api.error.SpotifyConnectionTerminatedException
import com.spotify.android.appremote.api.error.SpotifyDisconnectedException
import com.spotify.android.appremote.api.error.UserNotAuthorizedException

/**
 * Lifecycle-aware background controller for the Spotify App Remote Android SDK.
 *
 * Connects in the foreground using [ConnectionParams] with `showAuthView(true)` for one-time
 * authorization, guards against duplicate connections, disconnects cleanly in `onStop()`, and
 * plays playlists via `playerApi.play(spotifyUri)` without firing `ACTION_VIEW` intents that open
 * the Spotify UI.
 */
class SpotifyAppRemoteController(
    appContext: Context,
) {
    private val applicationContext = appContext.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var spotifyAppRemote: SpotifyAppRemote? = null
    private var isConnecting: Boolean = false
    private var isForegroundAllowed: Boolean = false
    private var pendingPlaylistUri: String? = null
    private var pendingPlaylistLabel: String? = null
    private var autoConnectSuppressedUntilUserAction: Boolean = false
    private var activeToast: Toast? = null

    fun isSpotifyInstalled(context: Context = applicationContext): Boolean {
        val sdkCheck = runCatching { SpotifyAppRemote.isSpotifyInstalled(context) }.getOrNull()
        if (sdkCheck == true) return true
        return runCatching {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    BedtimeSpotifyDefaults.SPOTIFY_PACKAGE_NAME,
                    PackageManager.PackageInfoFlags.of(0L),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(BedtimeSpotifyDefaults.SPOTIFY_PACKAGE_NAME, 0)
            }
            true
        }.getOrDefault(false)
    }

    /**
     * Connects to [SpotifyAppRemote] when the launcher is in the foreground and Bedtime Mode is active.
     * Safe to call repeatedly across lifecycle resumes; guards against duplicate connections.
     */
    fun connectForegroundIfNeeded(
        activityContext: Context,
        isBedtimeActive: Boolean,
    ) {
        runOnMainThread {
            isForegroundAllowed = true
            if (!isBedtimeActive || autoConnectSuppressedUntilUserAction) {
                return@runOnMainThread
            }
            if (!isSpotifyInstalled(activityContext)) {
                return@runOnMainThread
            }
            if (spotifyAppRemote?.isConnected == true || isConnecting) {
                return@runOnMainThread
            }
            connectInternal(
                activityContext = activityContext,
                showErrorToastOnFailure = false,
            )
        }
    }

    /**
     * Starts background playback of [spotifyUri] (e.g. `spotify:playlist:<id>`) without opening
     * Spotify's UI window. If not connected yet, connects with `showAuthView(true)` and plays once
     * connected.
     */
    fun playPlaylist(
        activityContext: Context,
        spotifyUri: String,
        playlistName: String? = null,
    ) {
        runOnMainThread {
            isForegroundAllowed = true
            autoConnectSuppressedUntilUserAction = false

            val normalizedUri = BedtimeSpotifyDefaults.parsePlaylistUri(spotifyUri) ?: spotifyUri.trim()
            if (normalizedUri.isEmpty()) {
                showBriefToast(activityContext.getString(R.string.bedtime_spotify_playback_failed))
                return@runOnMainThread
            }

            if (!isSpotifyInstalled(activityContext)) {
                showBriefToast(activityContext.getString(R.string.bedtime_spotify_not_installed))
                return@runOnMainThread
            }

            val connectedRemote = spotifyAppRemote?.takeIf { it.isConnected }
            if (connectedRemote != null) {
                executePlay(
                    remote = connectedRemote,
                    activityContext = activityContext,
                    spotifyUri = normalizedUri,
                    playlistName = playlistName,
                    allowReconnectRetry = true,
                )
                return@runOnMainThread
            }

            // Clear stale disconnected instance before connecting
            spotifyAppRemote?.let { stale ->
                runCatching { SpotifyAppRemote.disconnect(stale) }
                spotifyAppRemote = null
            }

            pendingPlaylistUri = normalizedUri
            pendingPlaylistLabel = playlistName
            if (!isConnecting) {
                connectInternal(
                    activityContext = activityContext,
                    showErrorToastOnFailure = true,
                )
            }
        }
    }

    /**
     * Cleanly disconnects any active [SpotifyAppRemote] connection in `onStop()` / `onDestroy()`.
     */
    fun disconnect() {
        runOnMainThread {
            isForegroundAllowed = false
            isConnecting = false
            pendingPlaylistUri = null
            pendingPlaylistLabel = null
            val current = spotifyAppRemote
            spotifyAppRemote = null
            if (current != null) {
                runCatching { SpotifyAppRemote.disconnect(current) }
            }
        }
    }

    private fun connectInternal(
        activityContext: Context,
        showErrorToastOnFailure: Boolean,
    ) {
        if (spotifyAppRemote?.isConnected == true || isConnecting) return
        isConnecting = true

        val connectionParams = ConnectionParams.Builder(BedtimeSpotifyDefaults.CLIENT_ID)
            .setRedirectUri(BedtimeSpotifyDefaults.REDIRECT_URI)
            .showAuthView(true)
            .build()

        runCatching {
            SpotifyAppRemote.connect(
                activityContext,
                connectionParams,
                object : Connector.ConnectionListener {
                    override fun onConnected(remote: SpotifyAppRemote) {
                        runOnMainThread {
                            isConnecting = false
                            if (!isForegroundAllowed) {
                                runCatching { SpotifyAppRemote.disconnect(remote) }
                                return@runOnMainThread
                            }
                            spotifyAppRemote = remote
                            autoConnectSuppressedUntilUserAction = false
                            val queuedUri = pendingPlaylistUri
                            val queuedName = pendingPlaylistLabel
                            pendingPlaylistUri = null
                            pendingPlaylistLabel = null
                            if (!queuedUri.isNullOrBlank()) {
                                executePlay(
                                    remote = remote,
                                    activityContext = activityContext,
                                    spotifyUri = queuedUri,
                                    playlistName = queuedName,
                                    allowReconnectRetry = false,
                                )
                            }
                        }
                    }

                    override fun onFailure(throwable: Throwable) {
                        runOnMainThread {
                            isConnecting = false
                            spotifyAppRemote = null
                            val hadQueuedPlay = pendingPlaylistUri != null
                            pendingPlaylistUri = null
                            pendingPlaylistLabel = null
                            handleConnectionFailure(
                                context = activityContext,
                                throwable = throwable,
                                shouldNotifyUser = showErrorToastOnFailure || hadQueuedPlay,
                            )
                        }
                    }
                },
            )
        }.onFailure { throwable ->
            isConnecting = false
            val hadQueuedPlay = pendingPlaylistUri != null
            pendingPlaylistUri = null
            pendingPlaylistLabel = null
            handleConnectionFailure(
                context = activityContext,
                throwable = throwable,
                shouldNotifyUser = showErrorToastOnFailure || hadQueuedPlay,
            )
        }
    }

    private fun executePlay(
        remote: SpotifyAppRemote,
        activityContext: Context,
        spotifyUri: String,
        playlistName: String?,
        allowReconnectRetry: Boolean,
    ) {
        runCatching {
            remote.playerApi.play(spotifyUri)
                .setResultCallback {
                    val label = playlistName?.trim().orEmpty()
                    if (label.isNotEmpty()) {
                        showBriefToast(
                            activityContext.getString(R.string.bedtime_spotify_playing_playlist, label),
                        )
                    }
                }
                .setErrorCallback { error ->
                    runOnMainThread {
                        if (allowReconnectRetry &&
                            (error is SpotifyDisconnectedException || error is SpotifyConnectionTerminatedException)
                        ) {
                            spotifyAppRemote = null
                            runCatching { SpotifyAppRemote.disconnect(remote) }
                            pendingPlaylistUri = spotifyUri
                            pendingPlaylistLabel = playlistName
                            connectInternal(
                                activityContext = activityContext,
                                showErrorToastOnFailure = true,
                            )
                        } else {
                            handlePlaybackError(activityContext, error)
                        }
                    }
                }
        }.onFailure { error ->
            handlePlaybackError(activityContext, error)
        }
    }

    private fun handleConnectionFailure(
        context: Context,
        throwable: Throwable,
        shouldNotifyUser: Boolean,
    ) {
        if (throwable is UserNotAuthorizedException || throwable is AuthenticationFailedException) {
            autoConnectSuppressedUntilUserAction = true
        }
        if (!shouldNotifyUser) return
        val message = when (throwable) {
            is CouldNotFindSpotifyApp -> context.getString(R.string.bedtime_spotify_not_installed)
            is UserNotAuthorizedException,
            is AuthenticationFailedException,
            -> context.getString(R.string.bedtime_spotify_not_authorized)
            is NotLoggedInException -> context.getString(R.string.bedtime_spotify_not_logged_in)
            else -> context.getString(R.string.bedtime_spotify_connect_failed)
        }
        showBriefToast(message)
    }

    private fun handlePlaybackError(
        context: Context,
        throwable: Throwable,
    ) {
        val message = when (throwable) {
            is CouldNotFindSpotifyApp -> context.getString(R.string.bedtime_spotify_not_installed)
            is UserNotAuthorizedException,
            is AuthenticationFailedException,
            -> context.getString(R.string.bedtime_spotify_not_authorized)
            is NotLoggedInException -> context.getString(R.string.bedtime_spotify_not_logged_in)
            else -> context.getString(R.string.bedtime_spotify_playback_failed)
        }
        showBriefToast(message)
    }

    private fun showBriefToast(message: String) {
        activeToast?.cancel()
        activeToast = Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).also {
            it.show()
        }
    }

    private inline fun runOnMainThread(crossinline block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post { block() }
        }
    }
}
