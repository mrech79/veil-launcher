package com.example.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Base64
import android.util.TypedValue
import android.widget.TextView
import android.widget.Toast
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import com.example.R
import com.example.model.BedtimeSpotifyDefaults
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.sdk.android.auth.AuthorizationClient
import com.spotify.sdk.android.auth.AuthorizationRequest
import com.spotify.sdk.android.auth.AuthorizationResponse
import com.spotify.android.appremote.api.error.AuthenticationFailedException
import com.spotify.android.appremote.api.error.CouldNotFindSpotifyApp
import com.spotify.android.appremote.api.error.NotLoggedInException
import com.spotify.android.appremote.api.error.SpotifyConnectionTerminatedException
import com.spotify.android.appremote.api.error.SpotifyDisconnectedException
import com.spotify.android.appremote.api.error.UserNotAuthorizedException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class SpotifyConnectionState {
    NOT_AUTHORIZED,
    CONNECTING,
    CONNECTED,
}

internal fun formatSpotifyConnectionErrorMessage(
    baseMessage: String,
    throwable: Throwable,
): String {
    val typeName = throwable::class.java.simpleName.ifBlank { "Error" }
    val rawMessage = throwable.message?.trim()?.takeIf { it.isNotEmpty() }
        ?: throwable.cause?.message?.trim()?.takeIf { it.isNotEmpty() }
    return if (rawMessage != null) {
        "$baseMessage ($typeName: $rawMessage)"
    } else {
        "$baseMessage ($typeName)"
    }
}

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
    companion object {
        const val REQUEST_CODE_AUTH = 1337
        private const val AUTH_SERVICE_UNKNOWN_ERROR = "AUTHENTICATION_SERVICE_UNKNOWN_ERROR"
        private const val AUTH_SERVICE_UNAVAILABLE_ERROR = "AUTHENTICATION_SERVICE_UNAVAILABLE"
        private const val BROWSER_AUTH_RESUME_GRACE_MS = 800L
        private const val SPOTIFY_TOKEN_ENDPOINT = "https://accounts.spotify.com/api/token"
        private const val PREFS_NAME = "veil_spotify_auth"
        private const val KEY_PENDING_AUTH_STATE = "pending_auth_state"
        private const val KEY_PENDING_CODE_VERIFIER = "pending_code_verifier"
        private const val KEY_AUTHORIZATION_CODE = "authorization_code"
        private const val KEY_AUTH_CODE_RECEIVED_AT_MS = "auth_code_received_at_ms"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_TOKEN_EXPIRES_AT_MS = "token_expires_at_ms"
        private const val KEY_TOKEN_SCOPE = "token_scope"
        private val AUTH_SCOPES = arrayOf(
            "app-remote-control",
            "user-modify-playback-state",
            "user-read-playback-state",
            "playlist-read-private",
        )
    }

    private val applicationContext = appContext.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val authPrefs by lazy {
        applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val tokenExchangeExecutor by lazy { Executors.newSingleThreadExecutor() }
    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private val _connectionState = MutableStateFlow(SpotifyConnectionState.NOT_AUTHORIZED)
    val connectionState: StateFlow<SpotifyConnectionState> = _connectionState.asStateFlow()

    private var spotifyAppRemote: SpotifyAppRemote? = null
    private var isConnecting: Boolean = false
    private var isForegroundAllowed: Boolean = false
    private var isExplicitAuthInProgress: Boolean = false
    private var isAwaitingBrowserAuth: Boolean = false
    private var browserAuthLaunchedAtMs: Long = 0L
    private var pendingAuthState: String? = null
    private var pendingCodeVerifier: String? = null
    private var hasPendingPostRedirectConnect: Boolean = false
    private var pendingPostRedirectCleanup: (() -> Unit)? = null
    private var allowBrowserFallbackForCurrentFlow: Boolean = true
    private var allowNextAuthActivityResultBrowserFallback: Boolean = true
    private var hasAttemptedNativeAuthForCurrentFlow: Boolean = false
    private var connectionAttemptId: Long = 0L
    private var pendingPlaylistUri: String? = null
    private var pendingPlaylistLabel: String? = null
    private var autoConnectSuppressedUntilUserAction: Boolean = false
    private var activeToast: Toast? = null
    private var pendingToastCleanup: (() -> Unit)? = null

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

    fun onForegroundStart() {
        runOnMainThread {
            isForegroundAllowed = true
            syncConnectionState()
        }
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
            if (hasPendingPostRedirectConnect) {
                return@runOnMainThread
            }
            if (isAwaitingBrowserAuth) {
                val elapsedSinceBrowserLaunch = SystemClock.elapsedRealtime() - browserAuthLaunchedAtMs
                if (elapsedSinceBrowserLaunch < BROWSER_AUTH_RESUME_GRACE_MS) {
                    return@runOnMainThread
                }
                isAwaitingBrowserAuth = false
                isExplicitAuthInProgress = false
            } else if (!isConnecting) {
                isExplicitAuthInProgress = false
            }
            syncConnectionState()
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
                notifyOnConnected = false,
            )
        }
    }

    /**
     * Launches Spotify's explicit interactive OAuth consent flow via [AuthorizationClient.openLoginActivity]
     * before connecting App Remote. Falls back to [AuthorizationClient.openLoginInBrowser] if the
     * native Spotify SSO service fails with `AUTHENTICATION_SERVICE_UNKNOWN_ERROR` or
     * `AUTHENTICATION_SERVICE_UNAVAILABLE`, or cannot launch.
     */
    fun launchInteractiveAuth(activity: Activity) {
        runOnMainThread {
            clearPendingPostRedirectObserver()
            isForegroundAllowed = true
            autoConnectSuppressedUntilUserAction = false
            allowBrowserFallbackForCurrentFlow = true
            allowNextAuthActivityResultBrowserFallback = true
            hasAttemptedNativeAuthForCurrentFlow = false

            spotifyAppRemote?.let { existing ->
                runCatching { SpotifyAppRemote.disconnect(existing) }
                spotifyAppRemote = null
            }
            connectionAttemptId++
            isConnecting = false
            isExplicitAuthInProgress = true
            isAwaitingBrowserAuth = false
            browserAuthLaunchedAtMs = 0L
            pendingPlaylistUri = null
            pendingPlaylistLabel = null
            _connectionState.value = SpotifyConnectionState.CONNECTING

            val request = buildAuthRequest()
            runCatching {
                AuthorizationClient.openLoginActivity(activity, REQUEST_CODE_AUTH, request)
            }.onFailure {
                launchBrowserAuth(activity)
            }
        }
    }

    /**
     * Launches Spotify's OAuth consent flow in the browser / Custom Tab via
     * [AuthorizationClient.openLoginInBrowser]. Redirect result is delivered to
     * [handleAuthRedirectIntent].
     */
    fun launchBrowserAuth(activity: Activity) {
        runOnMainThread {
            clearPendingPostRedirectObserver()
            isForegroundAllowed = true
            autoConnectSuppressedUntilUserAction = false
            allowBrowserFallbackForCurrentFlow = false
            allowNextAuthActivityResultBrowserFallback = false
            hasAttemptedNativeAuthForCurrentFlow = false

            spotifyAppRemote?.let { existing ->
                runCatching { SpotifyAppRemote.disconnect(existing) }
                spotifyAppRemote = null
            }
            connectionAttemptId++
            isConnecting = false
            isExplicitAuthInProgress = true
            isAwaitingBrowserAuth = true
            browserAuthLaunchedAtMs = SystemClock.elapsedRealtime()
            pendingPlaylistUri = null
            pendingPlaylistLabel = null
            _connectionState.value = SpotifyConnectionState.CONNECTING

            val request = buildAuthRequest()
            runCatching {
                AuthorizationClient.openLoginInBrowser(activity, request)
            }.onFailure { throwable ->
                isAwaitingBrowserAuth = false
                isConnecting = false
                isExplicitAuthInProgress = false
                _connectionState.value = SpotifyConnectionState.NOT_AUTHORIZED
                showFullErrorToast(
                    context = activity,
                    message = formatSpotifyConnectionErrorMessage(
                        activity.getString(R.string.bedtime_spotify_not_authorized),
                        throwable,
                    ),
                )
            }
        }
    }

    /**
     * Handles the result from [AuthorizationClient.openLoginActivity]. Connects [SpotifyAppRemote]
     * immediately on [AuthorizationResponse.Type.CODE] (or [AuthorizationResponse.Type.TOKEN]),
     * falls back to [AuthorizationClient.openLoginInBrowser] on
     * `AUTHENTICATION_SERVICE_UNKNOWN_ERROR` or `AUTHENTICATION_SERVICE_UNAVAILABLE`, or shows an
     * untruncated error toast on other errors.
     */
    fun handleAuthActivityResult(
        activityContext: Context,
        resultCode: Int,
        data: Intent?,
    ) {
        runOnMainThread {
            val allowBrowserFallback = allowNextAuthActivityResultBrowserFallback &&
                allowBrowserFallbackForCurrentFlow
            allowNextAuthActivityResultBrowserFallback = false
            val rawResponse = AuthorizationClient.getResponse(resultCode, data)
            val response = if (rawResponse.type == AuthorizationResponse.Type.EMPTY && data != null) {
                AuthorizationClient.getResponse(Activity.RESULT_OK, data)
            } else {
                rawResponse
            }
            handleResolvedAuthResponse(
                activityContext = activityContext,
                response = response,
                allowBrowserFallback = allowBrowserFallback,
            )
        }
    }

    /**
     * Handles the incoming `veillauncher://callback` redirect [Intent] from
     * [AuthorizationClient.openLoginInBrowser]. Extracts the authorization `code` (and `error`/`state`)
     * via [AuthorizationClient.getResponse] / [AuthorizationResponse.fromUri] /
     * [Uri.getQueryParameter] and triggers [SpotifyAppRemote.connect] on authorization success.
     */
    fun handleAuthRedirectIntent(
        activityContext: Context,
        intent: Intent?,
    ): Boolean {
        if (intent == null) return false
        val uri = intent.data ?: return false
        val expectedUri = Uri.parse(BedtimeSpotifyDefaults.REDIRECT_URI)
        val matchesRedirectUri = uri.scheme.equals(expectedUri.scheme, ignoreCase = true) &&
            uri.host.equals(expectedUri.host, ignoreCase = true)
        if (!matchesRedirectUri) {
            return false
        }

        runOnMainThread {
            val activityResponse = runCatching {
                AuthorizationClient.getResponse(Activity.RESULT_OK, intent)
            }.getOrNull()
            val response = if (activityResponse != null &&
                activityResponse.type != AuthorizationResponse.Type.EMPTY &&
                activityResponse.type != AuthorizationResponse.Type.UNKNOWN
            ) {
                activityResponse
            } else {
                AuthorizationResponse.fromUri(uri)
            }
            val queryCode = uri.getQueryParameter("code")?.trim()?.takeIf { it.isNotEmpty() }
            val queryError = uri.getQueryParameter("error")?.trim()?.takeIf { it.isNotEmpty() }
            val queryErrorDescription = uri.getQueryParameter("error_description")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            val queryState = uri.getQueryParameter("state")?.trim()?.takeIf { it.isNotEmpty() }

            handleResolvedAuthResponse(
                activityContext = activityContext,
                response = response,
                allowBrowserFallback = false,
                fallbackCode = queryCode,
                fallbackError = listOfNotNull(queryError, queryErrorDescription)
                    .distinct()
                    .joinToString(": ")
                    .takeIf { it.isNotEmpty() },
                fallbackState = queryState,
            )
        }
        return true
    }

    private fun handleResolvedAuthResponse(
        activityContext: Context,
        response: AuthorizationResponse,
        allowBrowserFallback: Boolean,
        fallbackCode: String? = null,
        fallbackError: String? = null,
        fallbackState: String? = null,
    ) {
        val resolvedCode = response.code?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackCode
        val resolvedError = response.error?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackError
        val resolvedState = response.state?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackState
        val expectedState = pendingAuthState ?: authPrefs.getString(KEY_PENDING_AUTH_STATE, null)
        val activeCodeVerifier = pendingCodeVerifier ?: authPrefs.getString(KEY_PENDING_CODE_VERIFIER, null)

        when {
            response.type == AuthorizationResponse.Type.ERROR ||
                (response.type != AuthorizationResponse.Type.CODE &&
                    response.type != AuthorizationResponse.Type.TOKEN &&
                    resolvedError != null) -> {
                val shouldFallbackToBrowser = isAuthServiceFallbackError(resolvedError)
                val activity = activityContext as? Activity
                if (allowBrowserFallback && allowBrowserFallbackForCurrentFlow && shouldFallbackToBrowser && activity != null) {
                    launchBrowserAuth(activity)
                    return
                }
                clearPendingOAuthParams()
                isAwaitingBrowserAuth = false
                isConnecting = false
                isExplicitAuthInProgress = false
                autoConnectSuppressedUntilUserAction = true
                _connectionState.value = SpotifyConnectionState.NOT_AUTHORIZED
                val baseMessage = activityContext.getString(R.string.bedtime_spotify_not_authorized)
                val fullMessage = if (resolvedError != null) "$baseMessage ($resolvedError)" else baseMessage
                showFullErrorToast(activityContext, fullMessage)
            }
            response.type == AuthorizationResponse.Type.CODE ||
                response.type == AuthorizationResponse.Type.TOKEN ||
                resolvedCode != null -> {
                if (response.type == AuthorizationResponse.Type.CODE && resolvedCode == null) {
                    clearPendingOAuthParams()
                    isAwaitingBrowserAuth = false
                    isConnecting = false
                    isExplicitAuthInProgress = false
                    autoConnectSuppressedUntilUserAction = true
                    _connectionState.value = SpotifyConnectionState.NOT_AUTHORIZED
                    showFullErrorToast(
                        activityContext,
                        activityContext.getString(R.string.bedtime_spotify_not_authorized),
                    )
                    return
                }
                if (expectedState != null && resolvedState != null && expectedState != resolvedState) {
                    clearPendingOAuthParams()
                    isAwaitingBrowserAuth = false
                    isConnecting = false
                    isExplicitAuthInProgress = false
                    autoConnectSuppressedUntilUserAction = true
                    _connectionState.value = SpotifyConnectionState.NOT_AUTHORIZED
                    showFullErrorToast(
                        activityContext,
                        "${activityContext.getString(R.string.bedtime_spotify_not_authorized)} (state_mismatch)",
                    )
                    return
                }
                clearPendingOAuthParams()
                isAwaitingBrowserAuth = false
                browserAuthLaunchedAtMs = 0L
                allowBrowserFallbackForCurrentFlow = false
                allowNextAuthActivityResultBrowserFallback = false
                if (resolvedCode != null) {
                    storeAndExchangeAuthorizationCode(
                        code = resolvedCode,
                        codeVerifier = activeCodeVerifier,
                    )
                } else if (response.type == AuthorizationResponse.Type.TOKEN && !response.accessToken.isNullOrBlank()) {
                    storeAccessToken(
                        accessToken = response.accessToken,
                        refreshToken = null,
                        expiresInSeconds = response.expiresIn.toLong().coerceAtLeast(0L),
                        scope = null,
                    )
                }
                connectAfterAuthWhenResumed(
                    activityContext = activityContext,
                    clearPendingPlaylist = false,
                )
            }
            else -> {
                clearPendingOAuthParams()
                isAwaitingBrowserAuth = false
                isConnecting = false
                isExplicitAuthInProgress = false
                autoConnectSuppressedUntilUserAction = true
                _connectionState.value = SpotifyConnectionState.NOT_AUTHORIZED
            }
        }
    }

    private fun buildAuthRequest(): AuthorizationRequest {
        val state = generateRandomUrlSafeToken(16)
        val codeVerifier = generateRandomUrlSafeToken(32)
        val codeChallenge = buildPkceChallenge(codeVerifier)
        pendingAuthState = state
        pendingCodeVerifier = codeVerifier
        authPrefs.edit()
            .putString(KEY_PENDING_AUTH_STATE, state)
            .putString(KEY_PENDING_CODE_VERIFIER, codeVerifier)
            .apply()
        return AuthorizationRequest.Builder(
            BedtimeSpotifyDefaults.CLIENT_ID,
            AuthorizationResponse.Type.CODE,
            BedtimeSpotifyDefaults.REDIRECT_URI,
        )
            .setState(state)
            .setScopes(AUTH_SCOPES)
            .setCustomParam("code_challenge_method", "S256")
            .setCustomParam("code_challenge", codeChallenge)
            .build()
    }

    private fun clearPendingOAuthParams() {
        pendingAuthState = null
        pendingCodeVerifier = null
        authPrefs.edit()
            .remove(KEY_PENDING_AUTH_STATE)
            .remove(KEY_PENDING_CODE_VERIFIER)
            .apply()
    }

    private fun storeAndExchangeAuthorizationCode(
        code: String,
        codeVerifier: String?,
    ) {
        authPrefs.edit()
            .putString(KEY_AUTHORIZATION_CODE, code)
            .putLong(KEY_AUTH_CODE_RECEIVED_AT_MS, System.currentTimeMillis())
            .apply()
        if (codeVerifier.isNullOrBlank()) return

        tokenExchangeExecutor.execute {
            runCatching {
                val formBody = FormBody.Builder()
                    .add("grant_type", "authorization_code")
                    .add("code", code)
                    .add("redirect_uri", BedtimeSpotifyDefaults.REDIRECT_URI)
                    .add("client_id", BedtimeSpotifyDefaults.CLIENT_ID)
                    .add("code_verifier", codeVerifier)
                    .build()
                val request = Request.Builder()
                    .url(SPOTIFY_TOKEN_ENDPOINT)
                    .post(formBody)
                    .build()
                httpClient.newCall(request).execute().use { httpResponse ->
                    val rawBody = httpResponse.body?.string()?.trim().orEmpty()
                    if (!httpResponse.isSuccessful || rawBody.isEmpty()) return@use
                    val json = JSONObject(rawBody)
                    val accessToken = json.optString("access_token").takeIf { it.isNotBlank() }
                        ?: return@use
                    val refreshToken = json.optString("refresh_token").takeIf { it.isNotBlank() }
                    val expiresInSec = json.optLong("expires_in", 3600L).coerceAtLeast(0L)
                    val scope = json.optString("scope").takeIf { it.isNotBlank() }
                    storeAccessToken(
                        accessToken = accessToken,
                        refreshToken = refreshToken,
                        expiresInSeconds = expiresInSec,
                        scope = scope,
                    )
                }
            }
        }
    }

    private fun storeAccessToken(
        accessToken: String,
        refreshToken: String?,
        expiresInSeconds: Long,
        scope: String?,
    ) {
        val expiresAtMs = System.currentTimeMillis() + expiresInSeconds * 1000L
        authPrefs.edit().apply {
            putString(KEY_ACCESS_TOKEN, accessToken)
            putLong(KEY_TOKEN_EXPIRES_AT_MS, expiresAtMs)
            if (refreshToken != null) {
                putString(KEY_REFRESH_TOKEN, refreshToken)
            }
            if (scope != null) {
                putString(KEY_TOKEN_SCOPE, scope)
            }
            apply()
        }
    }

    private fun connectAfterAuthWhenResumed(
        activityContext: Context,
        clearPendingPlaylist: Boolean,
    ) {
        clearPendingPostRedirectObserver()
        isForegroundAllowed = true
        autoConnectSuppressedUntilUserAction = false
        isExplicitAuthInProgress = true
        _connectionState.value = SpotifyConnectionState.CONNECTING

        val lifecycleOwner = activityContext as? LifecycleOwner
        if (lifecycleOwner == null ||
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) {
            authorizeAndConnect(
                activityContext = activityContext,
                allowBrowserFallback = false,
                clearPendingPlaylist = clearPendingPlaylist,
            )
            return
        }

        val lifecycle = lifecycleOwner.lifecycle
        hasPendingPostRedirectConnect = true
        var observer: LifecycleEventObserver? = null
        val fallbackRunnable = Runnable {
            observer?.let { lifecycle.removeObserver(it) }
            observer = null
            pendingPostRedirectCleanup = null
            hasPendingPostRedirectConnect = false
            authorizeAndConnect(
                activityContext = activityContext,
                allowBrowserFallback = false,
                clearPendingPlaylist = clearPendingPlaylist,
            )
        }
        observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    mainHandler.removeCallbacks(fallbackRunnable)
                    observer?.let { lifecycle.removeObserver(it) }
                    observer = null
                    pendingPostRedirectCleanup = null
                    hasPendingPostRedirectConnect = false
                    authorizeAndConnect(
                        activityContext = activityContext,
                        allowBrowserFallback = false,
                        clearPendingPlaylist = clearPendingPlaylist,
                    )
                }
                Lifecycle.Event.ON_DESTROY -> {
                    mainHandler.removeCallbacks(fallbackRunnable)
                    observer?.let { lifecycle.removeObserver(it) }
                    observer = null
                    pendingPostRedirectCleanup = null
                    hasPendingPostRedirectConnect = false
                    isExplicitAuthInProgress = false
                    syncConnectionState()
                }
                else -> Unit
            }
        }
        pendingPostRedirectCleanup = {
            mainHandler.removeCallbacks(fallbackRunnable)
            observer?.let { lifecycle.removeObserver(it) }
            observer = null
        }
        observer?.let { lifecycle.addObserver(it) }
        mainHandler.postDelayed(fallbackRunnable, 1500L)
    }

    private fun clearPendingPostRedirectObserver() {
        pendingPostRedirectCleanup?.invoke()
        pendingPostRedirectCleanup = null
        hasPendingPostRedirectConnect = false
    }

    private fun generateRandomUrlSafeToken(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(
            bytes,
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP,
        )
    }

    private fun buildPkceChallenge(codeVerifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(codeVerifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(
            digest,
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP,
        )
    }

    /**
     * Actively triggers [SpotifyAppRemote.connect] with `showAuthView(true)` so Spotify's
     * one-time Agree/Authorize prompt opens (or reconnects an existing session). Shows the actual
     * [Throwable] message in a brief toast if connection fails.
     */
    fun authorizeAndConnect(
        activityContext: Context,
        allowBrowserFallback: Boolean = false,
        clearPendingPlaylist: Boolean = true,
    ) {
        runOnMainThread {
            clearPendingPostRedirectObserver()
            isForegroundAllowed = true
            autoConnectSuppressedUntilUserAction = false

            if (!isSpotifyInstalled(activityContext)) {
                isConnecting = false
                isExplicitAuthInProgress = false
                _connectionState.value = SpotifyConnectionState.NOT_AUTHORIZED
                showFullErrorToast(
                    activityContext,
                    activityContext.getString(R.string.bedtime_spotify_not_installed),
                )
                return@runOnMainThread
            }

            // Disconnect any existing remote and clear pending state so connect() runs freshly
            spotifyAppRemote?.let { existing ->
                runCatching { SpotifyAppRemote.disconnect(existing) }
                spotifyAppRemote = null
            }
            isConnecting = false
            isExplicitAuthInProgress = true
            if (clearPendingPlaylist) {
                pendingPlaylistUri = null
                pendingPlaylistLabel = null
            }

            connectInternal(
                activityContext = activityContext,
                showErrorToastOnFailure = true,
                notifyOnConnected = true,
                allowBrowserFallback = allowBrowserFallback,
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
            clearPendingPostRedirectObserver()
            isForegroundAllowed = true
            autoConnectSuppressedUntilUserAction = false
            hasAttemptedNativeAuthForCurrentFlow = false
            allowBrowserFallbackForCurrentFlow = true
            allowNextAuthActivityResultBrowserFallback = true

            val normalizedUri = BedtimeSpotifyDefaults.parsePlaylistUri(spotifyUri) ?: spotifyUri.trim()
            if (normalizedUri.isEmpty()) {
                showBriefToast(activityContext.getString(R.string.bedtime_spotify_playback_failed))
                return@runOnMainThread
            }

            if (!isSpotifyInstalled(activityContext)) {
                _connectionState.value = SpotifyConnectionState.NOT_AUTHORIZED
                showBriefToast(activityContext.getString(R.string.bedtime_spotify_not_installed))
                return@runOnMainThread
            }

            val connectedRemote = spotifyAppRemote?.takeIf { it.isConnected }
            if (connectedRemote != null) {
                _connectionState.value = SpotifyConnectionState.CONNECTED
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
                    notifyOnConnected = false,
                    allowBrowserFallback = true,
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
            val current = spotifyAppRemote
            spotifyAppRemote = null
            if (current != null) {
                runCatching { SpotifyAppRemote.disconnect(current) }
            }
            if (!isExplicitAuthInProgress) {
                isConnecting = false
                pendingPlaylistUri = null
                pendingPlaylistLabel = null
            }
            syncConnectionState()
        }
    }

    private fun connectInternal(
        activityContext: Context,
        showErrorToastOnFailure: Boolean,
        notifyOnConnected: Boolean,
        allowBrowserFallback: Boolean = false,
    ) {
        if (spotifyAppRemote?.isConnected == true || isConnecting) return
        isConnecting = true
        val attemptId = ++connectionAttemptId
        _connectionState.value = SpotifyConnectionState.CONNECTING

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
                            if (attemptId != connectionAttemptId) {
                                runCatching { SpotifyAppRemote.disconnect(remote) }
                                return@runOnMainThread
                            }
                            isConnecting = false
                            val allowWhileReturningFromAuth = isExplicitAuthInProgress
                            isExplicitAuthInProgress = false
                            hasAttemptedNativeAuthForCurrentFlow = false
                            allowBrowserFallbackForCurrentFlow = true
                            allowNextAuthActivityResultBrowserFallback = true
                            if (!isForegroundAllowed && !allowWhileReturningFromAuth) {
                                runCatching { SpotifyAppRemote.disconnect(remote) }
                                syncConnectionState()
                                return@runOnMainThread
                            }
                            isForegroundAllowed = true
                            spotifyAppRemote = remote
                            autoConnectSuppressedUntilUserAction = false
                            _connectionState.value = SpotifyConnectionState.CONNECTED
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
                            } else if (notifyOnConnected) {
                                showBriefToast(
                                    activityContext.getString(R.string.bedtime_spotify_connected_toast),
                                )
                            }
                        }
                    }

                    override fun onFailure(throwable: Throwable) {
                        runOnMainThread {
                            if (attemptId != connectionAttemptId) return@runOnMainThread
                            isConnecting = false
                            isExplicitAuthInProgress = false
                            spotifyAppRemote = null
                            _connectionState.value = SpotifyConnectionState.NOT_AUTHORIZED
                            val hadQueuedPlay = pendingPlaylistUri != null
                            pendingPlaylistUri = null
                            pendingPlaylistLabel = null
                            handleConnectionFailure(
                                context = activityContext,
                                throwable = throwable,
                                shouldNotifyUser = showErrorToastOnFailure || hadQueuedPlay,
                                allowBrowserFallback = allowBrowserFallback,
                            )
                        }
                    }
                },
            )
        }.onFailure { throwable ->
            if (attemptId != connectionAttemptId) return@onFailure
            isConnecting = false
            isExplicitAuthInProgress = false
            spotifyAppRemote = null
            _connectionState.value = SpotifyConnectionState.NOT_AUTHORIZED
            val hadQueuedPlay = pendingPlaylistUri != null
            pendingPlaylistUri = null
            pendingPlaylistLabel = null
            handleConnectionFailure(
                context = activityContext,
                throwable = throwable,
                shouldNotifyUser = showErrorToastOnFailure || hadQueuedPlay,
                allowBrowserFallback = allowBrowserFallback,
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
                            _connectionState.value = SpotifyConnectionState.NOT_AUTHORIZED
                            runCatching { SpotifyAppRemote.disconnect(remote) }
                            pendingPlaylistUri = spotifyUri
                            pendingPlaylistLabel = playlistName
                            connectInternal(
                                activityContext = activityContext,
                                showErrorToastOnFailure = true,
                                notifyOnConnected = false,
                                allowBrowserFallback = true,
                            )
                        } else if (isUserNotAuthorized(error)) {
                            spotifyAppRemote = null
                            _connectionState.value = SpotifyConnectionState.NOT_AUTHORIZED
                            runCatching { SpotifyAppRemote.disconnect(remote) }
                            pendingPlaylistUri = spotifyUri
                            pendingPlaylistLabel = playlistName
                            handlePlaybackError(activityContext, error)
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
        allowBrowserFallback: Boolean = false,
    ) {
        val activity = context as? Activity
        if (isUserNotAuthorized(throwable)) {
            if (shouldNotifyUser &&
                activity != null &&
                isSpotifyInstalled(activity) &&
                !hasAttemptedNativeAuthForCurrentFlow
            ) {
                hasAttemptedNativeAuthForCurrentFlow = true
                promptNativeSpotifyAuthView(activity, throwable)
                return
            }
            autoConnectSuppressedUntilUserAction = true
            _connectionState.value = SpotifyConnectionState.NOT_AUTHORIZED
            if (shouldNotifyUser) {
                showFullErrorToast(
                    context,
                    formatSpotifyConnectionErrorMessage(
                        context.getString(R.string.bedtime_spotify_not_authorized),
                        throwable,
                    ),
                )
            }
            return
        }
        if (allowBrowserFallback &&
            allowBrowserFallbackForCurrentFlow &&
            shouldNotifyUser &&
            activity != null &&
            hasAuthServiceFallbackError(throwable)
        ) {
            launchBrowserAuth(activity)
            return
        }
        if (throwable is AuthenticationFailedException) {
            autoConnectSuppressedUntilUserAction = true
        }
        _connectionState.value = SpotifyConnectionState.NOT_AUTHORIZED
        if (!shouldNotifyUser) return
        val baseMessage = when (throwable) {
            is CouldNotFindSpotifyApp -> context.getString(R.string.bedtime_spotify_not_installed)
            is AuthenticationFailedException -> context.getString(R.string.bedtime_spotify_not_authorized)
            is NotLoggedInException -> context.getString(R.string.bedtime_spotify_not_logged_in)
            else -> context.getString(R.string.bedtime_spotify_connect_failed)
        }
        showFullErrorToast(context, formatSpotifyConnectionErrorMessage(baseMessage, throwable))
    }

    private fun promptNativeSpotifyAuthView(
        activity: Activity,
        triggerError: Throwable,
    ) {
        clearPendingPostRedirectObserver()
        isForegroundAllowed = true
        autoConnectSuppressedUntilUserAction = false
        spotifyAppRemote?.let { existing ->
            runCatching { SpotifyAppRemote.disconnect(existing) }
            spotifyAppRemote = null
        }
        connectionAttemptId++
        isConnecting = false
        isExplicitAuthInProgress = true
        isAwaitingBrowserAuth = false
        browserAuthLaunchedAtMs = 0L
        allowBrowserFallbackForCurrentFlow = false
        allowNextAuthActivityResultBrowserFallback = false
        _connectionState.value = SpotifyConnectionState.CONNECTING

        val request = buildAuthRequest()
        runCatching {
            AuthorizationClient.openLoginActivity(activity, REQUEST_CODE_AUTH, request)
        }.onFailure {
            isExplicitAuthInProgress = false
            autoConnectSuppressedUntilUserAction = true
            _connectionState.value = SpotifyConnectionState.NOT_AUTHORIZED
            showFullErrorToast(
                context = activity,
                message = formatSpotifyConnectionErrorMessage(
                    activity.getString(R.string.bedtime_spotify_not_authorized),
                    triggerError,
                ),
            )
        }
    }

    private fun isUserNotAuthorized(throwable: Throwable): Boolean {
        var current: Throwable? = throwable
        var depth = 0
        while (current != null && depth < 5) {
            if (current is UserNotAuthorizedException) {
                return true
            }
            current = current.cause
            depth++
        }
        return false
    }

    private fun isAuthServiceFallbackError(message: String?): Boolean {
        if (message.isNullOrBlank()) return false
        return message.contains(AUTH_SERVICE_UNKNOWN_ERROR, ignoreCase = true) ||
            message.contains(AUTH_SERVICE_UNAVAILABLE_ERROR, ignoreCase = true)
    }

    private fun hasAuthServiceFallbackError(throwable: Throwable): Boolean {
        var current: Throwable? = throwable
        var depth = 0
        while (current != null && depth < 5) {
            if (isAuthServiceFallbackError(current.message)) {
                return true
            }
            current = current.cause
            depth++
        }
        return false
    }

    private fun handlePlaybackError(
        context: Context,
        throwable: Throwable,
    ) {
        if (isUserNotAuthorized(throwable)) {
            spotifyAppRemote = null
            _connectionState.value = SpotifyConnectionState.NOT_AUTHORIZED
            val activity = context as? Activity
            if (activity != null && isSpotifyInstalled(activity) && !hasAttemptedNativeAuthForCurrentFlow) {
                hasAttemptedNativeAuthForCurrentFlow = true
                promptNativeSpotifyAuthView(activity, throwable)
                return
            }
            autoConnectSuppressedUntilUserAction = true
            showFullErrorToast(
                context,
                formatSpotifyConnectionErrorMessage(
                    context.getString(R.string.bedtime_spotify_not_authorized),
                    throwable,
                ),
            )
            return
        }
        if (throwable is SpotifyDisconnectedException ||
            throwable is SpotifyConnectionTerminatedException ||
            throwable is AuthenticationFailedException ||
            throwable is NotLoggedInException
        ) {
            spotifyAppRemote = null
            _connectionState.value = SpotifyConnectionState.NOT_AUTHORIZED
        }
        val baseMessage = when (throwable) {
            is CouldNotFindSpotifyApp -> context.getString(R.string.bedtime_spotify_not_installed)
            is AuthenticationFailedException -> context.getString(R.string.bedtime_spotify_not_authorized)
            is NotLoggedInException -> context.getString(R.string.bedtime_spotify_not_logged_in)
            else -> context.getString(R.string.bedtime_spotify_playback_failed)
        }
        showFullErrorToast(context, formatSpotifyConnectionErrorMessage(baseMessage, throwable))
    }

    private fun syncConnectionState() {
        _connectionState.value = when {
            spotifyAppRemote?.isConnected == true -> SpotifyConnectionState.CONNECTED
            isConnecting || hasPendingPostRedirectConnect -> SpotifyConnectionState.CONNECTING
            else -> SpotifyConnectionState.NOT_AUTHORIZED
        }
    }

    private fun showBriefToast(message: String) {
        clearPendingToast()
        activeToast?.cancel()
        activeToast = Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).also {
            it.show()
        }
    }

    private fun showFullErrorToast(
        context: Context,
        message: String,
    ) {
        clearPendingToast()
        val lifecycleOwner = context as? LifecycleOwner
        if (lifecycleOwner == null ||
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) {
            showUntruncatedCustomToast(message)
            return
        }

        val lifecycle = lifecycleOwner.lifecycle
        var observer: LifecycleEventObserver? = null
        val fallbackRunnable = Runnable {
            observer?.let { lifecycle.removeObserver(it) }
            observer = null
            pendingToastCleanup = null
            activeToast?.cancel()
            activeToast = Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).also {
                it.show()
            }
        }
        observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    mainHandler.removeCallbacks(fallbackRunnable)
                    observer?.let { lifecycle.removeObserver(it) }
                    observer = null
                    pendingToastCleanup = null
                    showUntruncatedCustomToast(message)
                }
                Lifecycle.Event.ON_DESTROY -> {
                    mainHandler.removeCallbacks(fallbackRunnable)
                    observer?.let { lifecycle.removeObserver(it) }
                    observer = null
                    pendingToastCleanup = null
                }
                else -> Unit
            }
        }
        pendingToastCleanup = {
            mainHandler.removeCallbacks(fallbackRunnable)
            observer?.let { lifecycle.removeObserver(it) }
            observer = null
        }
        observer?.let { lifecycle.addObserver(it) }
        mainHandler.postDelayed(fallbackRunnable, 1500L)
    }

    @Suppress("DEPRECATION")
    private fun showUntruncatedCustomToast(message: String) {
        activeToast?.cancel()
        val metrics = applicationContext.resources.displayMetrics
        val density = metrics.density
        val maxWidthPx = (metrics.widthPixels * 0.9f).toInt()
            .coerceAtLeast((240 * density).toInt())
        val horizontalPadding = (18 * density).toInt()
        val verticalPadding = (14 * density).toInt()
        val textView = TextView(applicationContext).apply {
            text = message
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            isSingleLine = false
            maxLines = Int.MAX_VALUE
            ellipsize = null
            maxWidth = maxWidthPx
            setPadding(horizontalPadding, verticalPadding, horizontalPadding, verticalPadding)
            background = GradientDrawable().apply {
                setColor(0xF01C222B.toInt())
                cornerRadius = 18f * density
                setStroke((1 * density).toInt().coerceAtLeast(1), 0x4DFFFFFF)
            }
            elevation = 6f * density
        }
        activeToast = Toast(applicationContext).apply {
            duration = Toast.LENGTH_LONG
            view = textView
        }.also {
            it.show()
        }
    }

    private fun clearPendingToast() {
        pendingToastCleanup?.invoke()
        pendingToastCleanup = null
    }

    private inline fun runOnMainThread(crossinline block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post { block() }
        }
    }
}
