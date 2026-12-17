package com.example.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.example.R
import com.example.model.BedtimeSpotifyDefaults

// NOTE: Spotify App Remote SDK calls are temporarily stubbed out so the project compiles with zero
// external `.aar` dependencies.
//
// To enable real background playback later:
// 1. Drop `spotify-app-remote-release.aar` into `app/libs/`
// 2. Uncomment `implementation(files("libs/spotify-app-remote-release.aar"))` and
//    `implementation("com.google.code.gson:gson:2.10.1")` in `app/build.gradle.kts`
// 3. Uncomment the SpotifyAppRemote imports and implementation blocks below, and remove the stub
//    implementations.
//
// import com.spotify.android.appremote.api.ConnectionParams
// import com.spotify.android.appremote.api.Connector
// import com.spotify.android.appremote.api.SpotifyAppRemote
// import com.spotify.android.appremote.api.error.AuthenticationFailedException
// import com.spotify.android.appremote.api.error.CouldNotFindSpotifyApp
// import com.spotify.android.appremote.api.error.NotLoggedInException
// import com.spotify.android.appremote.api.error.SpotifyConnectionTerminatedException
// import com.spotify.android.appremote.api.error.SpotifyDisconnectedException
// import com.spotify.android.appremote.api.error.UserNotAuthorizedException

/**
 * Lifecycle-aware background controller for the Spotify App Remote Android SDK.
 *
 * Currently stubbed out until `spotify-app-remote-release.aar` is placed into `app/libs/` and the
 * SDK implementation below is uncommented.
 */
class SpotifyAppRemoteController(
    appContext: Context,
) {
    private val applicationContext = appContext.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeToast: Toast? = null

    fun isSpotifyInstalled(context: Context = applicationContext): Boolean {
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
     * Connects to `SpotifyAppRemote` when the launcher is in the foreground and Bedtime Mode is active.
     * Temporarily stubbed out until `spotify-app-remote-release.aar` is added to `app/libs/`.
     */
    @Suppress("UNUSED_PARAMETER")
    fun connectForegroundIfNeeded(
        activityContext: Context,
        isBedtimeActive: Boolean,
    ) {
        // Stubbed: no-op until `spotify-app-remote-release.aar` is added to `app/libs/`.
    }

    /**
     * Starts background playback of [spotifyUri] (e.g. `spotify:playlist:<id>`) without opening
     * Spotify's UI window. Temporarily shows a brief toast until `spotify-app-remote-release.aar`
     * is added to `app/libs/`.
     */
    @Suppress("UNUSED_PARAMETER")
    fun playPlaylist(
        activityContext: Context,
        spotifyUri: String,
        playlistName: String? = null,
    ) {
        runOnMainThread {
            val normalizedUri = BedtimeSpotifyDefaults.parsePlaylistUri(spotifyUri) ?: spotifyUri.trim()
            if (normalizedUri.isEmpty()) {
                showBriefToast(activityContext.getString(R.string.bedtime_spotify_playback_failed))
                return@runOnMainThread
            }
            showBriefToast(activityContext.getString(R.string.bedtime_spotify_aar_not_added))
        }
    }

    /**
     * Cleanly disconnects any active `SpotifyAppRemote` connection in `onStop()` / `onDestroy()`.
     * Temporarily stubbed out until `spotify-app-remote-release.aar` is added to `app/libs/`.
     */
    fun disconnect() {
        // Stubbed: no-op until `spotify-app-remote-release.aar` is added to `app/libs/`.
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

    /*
    // ---------------------------------------------------------------------------------------------
    // Full SpotifyAppRemote implementation (uncomment after dropping `spotify-app-remote-release.aar`
    // into `app/libs/` and enabling the dependency in `app/build.gradle.kts`):
    // ---------------------------------------------------------------------------------------------

    private var spotifyAppRemote: SpotifyAppRemote? = null
    private var isConnecting: Boolean = false
    private var isForegroundAllowed: Boolean = false
    private var pendingPlaylistUri: String? = null
    private var pendingPlaylistLabel: String? = null
    private var autoConnectSuppressedUntilUserAction: Boolean = false

    fun isSpotifyInstalledWithSdk(context: Context = applicationContext): Boolean {
        val sdkCheck = runCatching { SpotifyAppRemote.isSpotifyInstalled(context) }.getOrNull()
        if (sdkCheck == true) return true
        return isSpotifyInstalled(context)
    }

    fun connectForegroundIfNeededReal(
        activityContext: Context,
        isBedtimeActive: Boolean,
    ) {
        runOnMainThread {
            isForegroundAllowed = true
            if (!isBedtimeActive || autoConnectSuppressedUntilUserAction) {
                return@runOnMainThread
            }
            if (!isSpotifyInstalledWithSdk(activityContext)) {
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

    fun playPlaylistReal(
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

            if (!isSpotifyInstalledWithSdk(activityContext)) {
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

    fun disconnectReal() {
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
    */
}
