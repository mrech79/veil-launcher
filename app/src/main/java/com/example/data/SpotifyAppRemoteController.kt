package com.example.data

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.browse.MediaBrowser
import android.media.session.MediaController
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Base64
import android.util.TypedValue
import android.view.KeyEvent
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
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
import com.spotify.sdk.android.auth.AuthorizationClient
import com.spotify.sdk.android.auth.AuthorizationRequest
import com.spotify.sdk.android.auth.AuthorizationResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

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

internal fun selectPreferredSpotifyDevice(
    devices: List<SpotifyDevice>,
    localModel: String = Build.MODEL.orEmpty(),
): SpotifyDevice? {
    val available = devices.filter { !it.isRestricted }
    if (available.isEmpty()) return null
    val normalizedModel = localModel.trim()
    return available.firstOrNull { it.isActive }
        ?: available.firstOrNull {
            normalizedModel.isNotEmpty() &&
                (it.name.equals(normalizedModel, ignoreCase = true) ||
                    it.name.contains(normalizedModel, ignoreCase = true))
        }
        ?: available.firstOrNull {
            it.type.equals("Smartphone", ignoreCase = true) ||
                it.type.equals("Tablet", ignoreCase = true)
        }
        ?: available.firstOrNull()
}

internal fun wakeSpotifyInBackground(
    context: Context,
    @Suppress("UNUSED_PARAMETER") spotifyUri: String,
    mainHandler: Handler = Handler(Looper.getMainLooper()),
) {
    val appContext = context.applicationContext
    val pm = appContext.packageManager
    val isInstalled = runCatching {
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
    if (!isInstalled) return

    // 1) Bind Spotify's MediaBrowserService silently on the main thread to wake its Connect stack
    // without launching Spotify into the foreground.
    val browserServiceIntent = Intent("android.media.browse.MediaBrowserService")
        .setPackage(BedtimeSpotifyDefaults.SPOTIFY_PACKAGE_NAME)
    val browserServices = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentServices(browserServiceIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentServices(browserServiceIntent, 0)
        }
    }.getOrDefault(emptyList())
    val browserComponent = browserServices.firstOrNull()?.serviceInfo?.let {
        ComponentName(it.packageName, it.name)
    }
    if (browserComponent != null) {
        mainHandler.post {
            runCatching {
                var browser: MediaBrowser? = null
                val disconnectRunnable = Runnable {
                    runCatching { browser?.disconnect() }
                }
                val callback = object : MediaBrowser.ConnectionCallback() {
                    override fun onConnected() {
                        val activeBrowser = browser
                        if (activeBrowser != null) {
                            runCatching {
                                MediaController(appContext, activeBrowser.sessionToken)
                                    .transportControls
                                    .prepare()
                            }
                        }
                        mainHandler.postDelayed(disconnectRunnable, 1500L)
                    }

                    override fun onConnectionFailed() {
                        mainHandler.removeCallbacks(disconnectRunnable)
                        runCatching { browser?.disconnect() }
                    }

                    override fun onConnectionSuspended() {
                        mainHandler.removeCallbacks(disconnectRunnable)
                        runCatching { browser?.disconnect() }
                    }
                }
                browser = MediaBrowser(appContext, browserComponent, callback, null)
                browser.connect()
                mainHandler.postDelayed(disconnectRunnable, 2500L)
            }
        }
    }

    // 2) Send a package-targeted ACTION_MEDIA_BUTTON (KEYCODE_MEDIA_PLAY) broadcast to wake
    // Spotify's media receiver in the background.
    val mediaButtonQuery = Intent(Intent.ACTION_MEDIA_BUTTON)
        .setPackage(BedtimeSpotifyDefaults.SPOTIFY_PACKAGE_NAME)
    val receivers = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryBroadcastReceivers(mediaButtonQuery, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryBroadcastReceivers(mediaButtonQuery, 0)
        }
    }.getOrDefault(emptyList())
    val receiverComponent = receivers.firstOrNull()?.activityInfo?.let {
        ComponentName(it.packageName, it.name)
    }
    val now = SystemClock.uptimeMillis()
    listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP).forEach { keyAction ->
        val intent = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
            setPackage(BedtimeSpotifyDefaults.SPOTIFY_PACKAGE_NAME)
            if (receiverComponent != null) {
                component = receiverComponent
            }
            addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES or Intent.FLAG_RECEIVER_FOREGROUND)
            putExtra(
                Intent.EXTRA_KEY_EVENT,
                KeyEvent(now, now, keyAction, KeyEvent.KEYCODE_MEDIA_PLAY, 0),
            )
        }
        runCatching { appContext.sendBroadcast(intent) }
    }
}

/**
 * Lifecycle-aware controller for Spotify playback and OAuth authorization.
 *
 * Uses [SpotifyAppRemote] when the native Spotify binder/auth service is available, and falls back
 * cleanly to Spotify Web API (`/v1/me/player/play`, `/v1/me/player/pause`, `/v1/me/playlists`,
 * etc.) with PKCE tokens (`https://accounts.spotify.com/api/token`) whenever `SpotifyAppRemote`
 * reports `AUTHENTICATION_SERVICE_UNAVAILABLE` or `AUTHENTICATION_SERVICE_UNKNOWN_ERROR`.
 */
class SpotifyAppRemoteController internal constructor(
    appContext: Context,
    private val httpClient: OkHttpClient,
    private val webApiExecutor: Executor,
    private val wakeSpotifyAction: (Context, String) -> Unit,
    private val sleepAction: (Long) -> Unit,
) {
    constructor(appContext: Context) : this(
        appContext = appContext,
        httpClient = defaultHttpClient(),
        webApiExecutor = Executors.newSingleThreadExecutor(),
        wakeSpotifyAction = { ctx, uri -> wakeSpotifyInBackground(ctx, uri) },
        sleepAction = { delayMs ->
            if (delayMs > 0L) {
                try {
                    Thread.sleep(delayMs)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
        },
    )

    companion object {
        const val REQUEST_CODE_AUTH = 1337
        internal const val WAKE_RETRY_MAX_ATTEMPTS = 3
        internal const val WAKE_RETRY_DELAY_MS = 600L
        private const val AUTH_SERVICE_UNKNOWN_ERROR = "AUTHENTICATION_SERVICE_UNKNOWN_ERROR"
        private const val AUTH_SERVICE_UNAVAILABLE_ERROR = "AUTHENTICATION_SERVICE_UNAVAILABLE"
        private const val BROWSER_AUTH_RESUME_GRACE_MS = 800L
        private const val TOKEN_EXPIRY_REFRESH_BUFFER_MS = 60_000L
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

        private fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private val applicationContext = appContext.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val authPrefs by lazy {
        applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val webApiClient by lazy { SpotifyWebApiClient(httpClient) }

    private val _connectionState = MutableStateFlow(
        if (hasAuthorizedWebApiSession()) {
            SpotifyConnectionState.CONNECTED
        } else {
            SpotifyConnectionState.NOT_AUTHORIZED
        },
    )
    val connectionState: StateFlow<SpotifyConnectionState> = _connectionState.asStateFlow()

    private var spotifyAppRemote: SpotifyAppRemote? = null
    private var isConnecting: Boolean = false
    private var isForegroundAllowed: Boolean = false
    private var isExplicitAuthInProgress: Boolean = false
    private var isTokenExchangeInProgress: Boolean = false
    private var isAwaitingBrowserAuth: Boolean = false
    private var browserAuthLaunchedAtMs: Long = 0L
    private var pendingAuthState: String? = null
    private var pendingCodeVerifier: String? = null
    private var hasPendingPostRedirectConnect: Boolean = false
    private var pendingPostRedirectCleanup: (() -> Unit)? = null
    private var allowBrowserFallbackForCurrentFlow: Boolean = true
    private var allowNextAuthActivityResultBrowserFallback: Boolean = true
    private var hasAttemptedNativeAuthForCurrentFlow: Boolean = false
    private var isAppRemoteAuthServiceUnavailable: Boolean = false
    private var connectionAttemptId: Long = 0L
    private var pendingPlaylistUri: String? = null
    private var pendingPlaylistLabel: String? = null
    private var autoConnectSuppressedUntilUserAction: Boolean = false
    private var activeToast: Toast? = null
    private var pendingToastCleanup: (() -> Unit)? = null

    fun hasAuthorizedWebApiSession(): Boolean {
        val refreshToken = authPrefs.getString(KEY_REFRESH_TOKEN, null)?.trim()
        if (!refreshToken.isNullOrEmpty()) return true
        val accessToken = authPrefs.getString(KEY_ACCESS_TOKEN, null)?.trim()
        if (accessToken.isNullOrEmpty()) return false
        val expiresAtMs = authPrefs.getLong(KEY_TOKEN_EXPIRES_AT_MS, 0L)
        return expiresAtMs <= 0L || System.currentTimeMillis() < expiresAtMs
    }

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
     * Connects to [SpotifyAppRemote] silently in the foreground when Bedtime Mode is active and
     * the native App Remote auth service is available. Never triggers `showAuthView(true)` in a
     * background/resume loop or after Web API browser authorization.
     */
    fun connectForegroundIfNeeded(
        activityContext: Context,
        isBedtimeActive: Boolean,
    ) {
        runOnMainThread {
            isForegroundAllowed = true
            if (hasPendingPostRedirectConnect || isTokenExchangeInProgress) {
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
            if (!isBedtimeActive || autoConnectSuppressedUntilUserAction || isAppRemoteAuthServiceUnavailable) {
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
                allowBrowserFallback = false,
                showAuthView = false,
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
            isAppRemoteAuthServiceUnavailable = false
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
                launchBrowserAuth(activity, preservePendingPlaylist = false)
            }
        }
    }

    /**
     * Launches Spotify's OAuth consent flow in the browser / Custom Tab via
     * [AuthorizationClient.openLoginInBrowser]. Redirect result is delivered to
     * [handleAuthRedirectIntent].
     */
    fun launchBrowserAuth(
        activity: Activity,
        preservePendingPlaylist: Boolean = false,
    ) {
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
            if (!preservePendingPlaylist) {
                pendingPlaylistUri = null
                pendingPlaylistLabel = null
            }
            _connectionState.value = SpotifyConnectionState.CONNECTING

            val request = buildAuthRequest()
            runCatching {
                AuthorizationClient.openLoginInBrowser(activity, request)
            }.onFailure { throwable ->
                isAwaitingBrowserAuth = false
                isConnecting = false
                isExplicitAuthInProgress = false
                pendingPlaylistUri = null
                pendingPlaylistLabel = null
                syncConnectionState()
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
     * Handles the result from [AuthorizationClient.openLoginActivity]. Exchanges any PKCE `code`
     * with `https://accounts.spotify.com/api/token`, connects [SpotifyAppRemote] if available, or
     * falls back to [AuthorizationClient.openLoginInBrowser] on `AUTHENTICATION_SERVICE_UNKNOWN_ERROR`
     * or `AUTHENTICATION_SERVICE_UNAVAILABLE`.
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
                fromBrowserRedirect = false,
            )
        }
    }

    /**
     * Handles the incoming `veillauncher://callback` redirect [Intent] from Spotify's browser
     * OAuth flow. Exchanges the `code` + `code_verifier` directly with
     * `https://accounts.spotify.com/api/token` and treats a successful Web API token exchange as
     * authorized without re-triggering `SpotifyAppRemote.connect(..., showAuthView(true))` in a loop.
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
                fromBrowserRedirect = true,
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
        fromBrowserRedirect: Boolean,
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
                if (shouldFallbackToBrowser) {
                    isAppRemoteAuthServiceUnavailable = true
                }
                val activity = activityContext as? Activity
                if (allowBrowserFallback && allowBrowserFallbackForCurrentFlow && shouldFallbackToBrowser && activity != null) {
                    launchBrowserAuth(activity, preservePendingPlaylist = !pendingPlaylistUri.isNullOrBlank())
                    return
                }
                clearPendingOAuthParams()
                isAwaitingBrowserAuth = false
                isConnecting = false
                isExplicitAuthInProgress = false
                isTokenExchangeInProgress = false
                pendingPlaylistUri = null
                pendingPlaylistLabel = null
                autoConnectSuppressedUntilUserAction = true
                syncConnectionState()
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
                    isTokenExchangeInProgress = false
                    pendingPlaylistUri = null
                    pendingPlaylistLabel = null
                    autoConnectSuppressedUntilUserAction = true
                    syncConnectionState()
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
                    isTokenExchangeInProgress = false
                    pendingPlaylistUri = null
                    pendingPlaylistLabel = null
                    autoConnectSuppressedUntilUserAction = true
                    syncConnectionState()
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
                    if (fromBrowserRedirect) {
                        // Browser OAuth completed via veillauncher://callback: exchange PKCE code
                        // for Web API tokens and do NOT re-trigger SpotifyAppRemote.connect(showAuthView(true)).
                        exchangeCodeAndCompleteBrowserAuth(
                            activityContext = activityContext,
                            code = resolvedCode,
                            codeVerifier = activeCodeVerifier,
                        )
                    } else {
                        // Native SSO returned an auth code: exchange it for Web API tokens first so
                        // Web API fallback is ready, then connect App Remote if available.
                        exchangeCodeThenConnectAppRemote(
                            activityContext = activityContext,
                            code = resolvedCode,
                            codeVerifier = activeCodeVerifier,
                        )
                    }
                    return
                }

                if (response.type == AuthorizationResponse.Type.TOKEN && !response.accessToken.isNullOrBlank()) {
                    storeAccessToken(
                        accessToken = response.accessToken,
                        refreshToken = null,
                        expiresInSeconds = response.expiresIn.toLong().coerceAtLeast(0L),
                        scope = null,
                    )
                    if (fromBrowserRedirect) {
                        completeAuthorizedWebApiFlow(activityContext)
                        return
                    }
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
                isTokenExchangeInProgress = false
                pendingPlaylistUri = null
                pendingPlaylistLabel = null
                autoConnectSuppressedUntilUserAction = true
                syncConnectionState()
            }
        }
    }

    private fun exchangeCodeAndCompleteBrowserAuth(
        activityContext: Context,
        code: String,
        codeVerifier: String?,
    ) {
        authPrefs.edit()
            .putString(KEY_AUTHORIZATION_CODE, code)
            .putLong(KEY_AUTH_CODE_RECEIVED_AT_MS, System.currentTimeMillis())
            .apply()

        if (codeVerifier.isNullOrBlank()) {
            isExplicitAuthInProgress = false
            isTokenExchangeInProgress = false
            isConnecting = false
            pendingPlaylistUri = null
            pendingPlaylistLabel = null
            autoConnectSuppressedUntilUserAction = true
            syncConnectionState()
            showFullErrorToast(
                activityContext,
                "${activityContext.getString(R.string.bedtime_spotify_not_authorized)} (missing_code_verifier)",
            )
            return
        }

        isTokenExchangeInProgress = true
        isExplicitAuthInProgress = true
        _connectionState.value = SpotifyConnectionState.CONNECTING

        webApiExecutor.execute {
            val exchangeResult = webApiClient.exchangeAuthorizationCode(
                code = code,
                codeVerifier = codeVerifier,
            )
            exchangeResult.onSuccess { tokenResponse ->
                storeAccessToken(
                    accessToken = tokenResponse.accessToken,
                    refreshToken = tokenResponse.refreshToken,
                    expiresInSeconds = tokenResponse.expiresInSeconds,
                    scope = tokenResponse.scope,
                )
            }
            runOnMainThread {
                isTokenExchangeInProgress = false
                isConnecting = false
                exchangeResult.onSuccess {
                    completeAuthorizedWebApiFlow(activityContext)
                }.onFailure { throwable ->
                    isExplicitAuthInProgress = false
                    pendingPlaylistUri = null
                    pendingPlaylistLabel = null
                    autoConnectSuppressedUntilUserAction = true
                    syncConnectionState()
                    showFullErrorToast(
                        context = activityContext,
                        message = formatSpotifyConnectionErrorMessage(
                            activityContext.getString(R.string.bedtime_spotify_not_authorized),
                            throwable,
                        ),
                    )
                }
            }
        }
    }

    private fun exchangeCodeThenConnectAppRemote(
        activityContext: Context,
        code: String,
        codeVerifier: String?,
    ) {
        authPrefs.edit()
            .putString(KEY_AUTHORIZATION_CODE, code)
            .putLong(KEY_AUTH_CODE_RECEIVED_AT_MS, System.currentTimeMillis())
            .apply()

        if (codeVerifier.isNullOrBlank()) {
            connectAfterAuthWhenResumed(
                activityContext = activityContext,
                clearPendingPlaylist = false,
            )
            return
        }

        isTokenExchangeInProgress = true
        isExplicitAuthInProgress = true
        _connectionState.value = SpotifyConnectionState.CONNECTING

        webApiExecutor.execute {
            val exchangeResult = webApiClient.exchangeAuthorizationCode(
                code = code,
                codeVerifier = codeVerifier,
            )
            exchangeResult.onSuccess { tokenResponse ->
                storeAccessToken(
                    accessToken = tokenResponse.accessToken,
                    refreshToken = tokenResponse.refreshToken,
                    expiresInSeconds = tokenResponse.expiresInSeconds,
                    scope = tokenResponse.scope,
                )
            }
            runOnMainThread {
                isTokenExchangeInProgress = false
                if (isAppRemoteAuthServiceUnavailable && hasAuthorizedWebApiSession()) {
                    completeAuthorizedWebApiFlow(activityContext)
                } else {
                    connectAfterAuthWhenResumed(
                        activityContext = activityContext,
                        clearPendingPlaylist = false,
                    )
                }
            }
        }
    }

    private fun completeAuthorizedWebApiFlow(activityContext: Context) {
        isExplicitAuthInProgress = false
        isConnecting = false
        autoConnectSuppressedUntilUserAction = false
        _connectionState.value = SpotifyConnectionState.CONNECTED
        val queuedUri = pendingPlaylistUri
        val queuedName = pendingPlaylistLabel
        pendingPlaylistUri = null
        pendingPlaylistLabel = null
        if (!queuedUri.isNullOrBlank()) {
            playPlaylistViaWebApi(
                context = activityContext,
                spotifyUri = queuedUri,
                playlistName = queuedName,
            )
        } else {
            showBriefToast(activityContext.getString(R.string.bedtime_spotify_connected_toast))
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
            if (!refreshToken.isNullOrBlank()) {
                putString(KEY_REFRESH_TOKEN, refreshToken)
            }
            if (!scope.isNullOrBlank()) {
                putString(KEY_TOKEN_SCOPE, scope)
            }
            apply()
        }
    }

    private fun clearStoredWebApiTokens() {
        authPrefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_TOKEN_EXPIRES_AT_MS)
            .remove(KEY_TOKEN_SCOPE)
            .apply()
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
     * Connects [SpotifyAppRemote] (with `showAuthView(false)` if already authorized via Web API,
     * otherwise `showAuthView(true)`). Falls back to Web API if App Remote fails with
     * `AUTHENTICATION_SERVICE_UNAVAILABLE` or `AUTHENTICATION_SERVICE_UNKNOWN_ERROR`.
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

            if (isAppRemoteAuthServiceUnavailable && hasAuthorizedWebApiSession()) {
                isConnecting = false
                isExplicitAuthInProgress = false
                completeAuthorizedWebApiFlow(activityContext)
                return@runOnMainThread
            }

            if (!isSpotifyInstalled(activityContext)) {
                isConnecting = false
                isExplicitAuthInProgress = false
                if (hasAuthorizedWebApiSession()) {
                    completeAuthorizedWebApiFlow(activityContext)
                } else {
                    _connectionState.value = SpotifyConnectionState.NOT_AUTHORIZED
                    showFullErrorToast(
                        activityContext,
                        activityContext.getString(R.string.bedtime_spotify_not_installed),
                    )
                }
                return@runOnMainThread
            }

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
                showAuthView = !hasAuthorizedWebApiSession(),
            )
        }
    }

    /**
     * Starts background playback of [spotifyUri] (e.g. `spotify:playlist:<id>`). Uses
     * [SpotifyAppRemote] when connected/available, and automatically falls back to Spotify Web API
     * (`/v1/me/player/play`) whenever `SpotifyAppRemote` returns `AUTHENTICATION_SERVICE_UNAVAILABLE`
     * or `AUTHENTICATION_SERVICE_UNKNOWN_ERROR` or when authorized via browser OAuth.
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

            if (isAppRemoteAuthServiceUnavailable && hasAuthorizedWebApiSession()) {
                _connectionState.value = SpotifyConnectionState.CONNECTED
                playPlaylistViaWebApi(
                    context = activityContext,
                    spotifyUri = normalizedUri,
                    playlistName = playlistName,
                )
                return@runOnMainThread
            }

            if (!isSpotifyInstalled(activityContext)) {
                if (hasAuthorizedWebApiSession()) {
                    _connectionState.value = SpotifyConnectionState.CONNECTED
                    playPlaylistViaWebApi(
                        context = activityContext,
                        spotifyUri = normalizedUri,
                        playlistName = playlistName,
                    )
                } else {
                    _connectionState.value = SpotifyConnectionState.NOT_AUTHORIZED
                    showBriefToast(activityContext.getString(R.string.bedtime_spotify_not_installed))
                }
                return@runOnMainThread
            }

            spotifyAppRemote?.let { stale ->
                runCatching { SpotifyAppRemote.disconnect(stale) }
                spotifyAppRemote = null
            }

            pendingPlaylistUri = normalizedUri
            pendingPlaylistLabel = playlistName
            if (!isConnecting) {
                val hasWebSession = hasAuthorizedWebApiSession()
                connectInternal(
                    activityContext = activityContext,
                    showErrorToastOnFailure = true,
                    notifyOnConnected = false,
                    allowBrowserFallback = !hasWebSession,
                    showAuthView = !hasWebSession,
                )
            }
        }
    }

    /**
     * Pauses active Spotify playback via [SpotifyAppRemote], falling back to Spotify Web API
     * (`/v1/me/player/pause`) when App Remote is unavailable or fails with
     * `AUTHENTICATION_SERVICE_UNAVAILABLE` / `AUTHENTICATION_SERVICE_UNKNOWN_ERROR`.
     */
    fun pausePlayback(activityContext: Context) {
        runOnMainThread {
            val connectedRemote = spotifyAppRemote?.takeIf { it.isConnected }
            if (connectedRemote != null) {
                runCatching {
                    connectedRemote.playerApi.pause()
                        .setErrorCallback { error ->
                            runOnMainThread {
                                if (hasAuthServiceFallbackError(error)) {
                                    isAppRemoteAuthServiceUnavailable = true
                                }
                                if ((hasAuthServiceFallbackError(error) || isUserNotAuthorized(error)) &&
                                    hasAuthorizedWebApiSession()
                                ) {
                                    pausePlaybackViaWebApi(activityContext)
                                } else {
                                    handlePlaybackError(activityContext, error)
                                }
                            }
                        }
                }.onFailure { error ->
                    if (hasAuthorizedWebApiSession()) {
                        pausePlaybackViaWebApi(activityContext)
                    } else {
                        handlePlaybackError(activityContext, error)
                    }
                }
                return@runOnMainThread
            }

            if (hasAuthorizedWebApiSession()) {
                pausePlaybackViaWebApi(activityContext)
            } else {
                showFullErrorToast(
                    activityContext,
                    activityContext.getString(R.string.bedtime_spotify_not_authorized),
                )
            }
        }
    }

    /**
     * Fetches the user's Spotify playlists via Web API (`/v1/me/playlists`) using the persisted
     * PKCE `access_token` / `refresh_token`.
     */
    fun fetchUserPlaylists(
        limit: Int = 20,
        offset: Int = 0,
        onResult: (Result<List<SpotifyWebPlaylist>>) -> Unit,
    ) {
        webApiExecutor.execute {
            val result = executeWithValidAccessToken { token ->
                webApiClient.getCurrentPlaylists(token, limit = limit, offset = offset)
            }
            runOnMainThread {
                when (result) {
                    is SpotifyWebApiResult.Success -> onResult(Result.success(result.data))
                    is SpotifyWebApiResult.Error -> onResult(Result.failure(IllegalStateException(result.message)))
                }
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
            if (!isExplicitAuthInProgress && !isTokenExchangeInProgress) {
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
        showAuthView: Boolean = true,
    ) {
        if (spotifyAppRemote?.isConnected == true || isConnecting) return
        isConnecting = true
        val attemptId = ++connectionAttemptId
        _connectionState.value = SpotifyConnectionState.CONNECTING

        val connectionParams = ConnectionParams.Builder(BedtimeSpotifyDefaults.CLIENT_ID)
            .setRedirectUri(BedtimeSpotifyDefaults.REDIRECT_URI)
            .showAuthView(showAuthView)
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
                            isAppRemoteAuthServiceUnavailable = false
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
                            val queuedUri = pendingPlaylistUri
                            val queuedName = pendingPlaylistLabel
                            pendingPlaylistUri = null
                            pendingPlaylistLabel = null
                            handleConnectionFailure(
                                context = activityContext,
                                throwable = throwable,
                                shouldNotifyUser = showErrorToastOnFailure || !queuedUri.isNullOrBlank(),
                                notifyOnWebFallbackConnected = notifyOnConnected,
                                allowBrowserFallback = allowBrowserFallback,
                                queuedPlaylistUri = queuedUri,
                                queuedPlaylistLabel = queuedName,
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
            val queuedUri = pendingPlaylistUri
            val queuedName = pendingPlaylistLabel
            pendingPlaylistUri = null
            pendingPlaylistLabel = null
            handleConnectionFailure(
                context = activityContext,
                throwable = throwable,
                shouldNotifyUser = showErrorToastOnFailure || !queuedUri.isNullOrBlank(),
                notifyOnWebFallbackConnected = notifyOnConnected,
                allowBrowserFallback = allowBrowserFallback,
                queuedPlaylistUri = queuedUri,
                queuedPlaylistLabel = queuedName,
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
                        if (hasAuthServiceFallbackError(error)) {
                            isAppRemoteAuthServiceUnavailable = true
                        }
                        if ((hasAuthServiceFallbackError(error) || isUserNotAuthorized(error)) &&
                            hasAuthorizedWebApiSession()
                        ) {
                            spotifyAppRemote = null
                            runCatching { SpotifyAppRemote.disconnect(remote) }
                            _connectionState.value = SpotifyConnectionState.CONNECTED
                            playPlaylistViaWebApi(
                                context = activityContext,
                                spotifyUri = spotifyUri,
                                playlistName = playlistName,
                            )
                        } else if (allowReconnectRetry &&
                            (error is SpotifyDisconnectedException || error is SpotifyConnectionTerminatedException)
                        ) {
                            spotifyAppRemote = null
                            syncConnectionState()
                            runCatching { SpotifyAppRemote.disconnect(remote) }
                            pendingPlaylistUri = spotifyUri
                            pendingPlaylistLabel = playlistName
                            connectInternal(
                                activityContext = activityContext,
                                showErrorToastOnFailure = true,
                                notifyOnConnected = false,
                                allowBrowserFallback = !hasAuthorizedWebApiSession(),
                                showAuthView = !hasAuthorizedWebApiSession(),
                            )
                        } else if (isUserNotAuthorized(error)) {
                            spotifyAppRemote = null
                            syncConnectionState()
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
            if (hasAuthorizedWebApiSession()) {
                playPlaylistViaWebApi(
                    context = activityContext,
                    spotifyUri = spotifyUri,
                    playlistName = playlistName,
                )
            } else {
                handlePlaybackError(activityContext, error)
            }
        }
    }

    private fun handleConnectionFailure(
        context: Context,
        throwable: Throwable,
        shouldNotifyUser: Boolean,
        notifyOnWebFallbackConnected: Boolean = false,
        allowBrowserFallback: Boolean = false,
        queuedPlaylistUri: String? = null,
        queuedPlaylistLabel: String? = null,
    ) {
        val activity = context as? Activity
        val isAuthServiceError = hasAuthServiceFallbackError(throwable)
        if (isAuthServiceError) {
            isAppRemoteAuthServiceUnavailable = true
        }

        // If we already have valid Web API tokens (from browser OAuth PKCE), use Spotify Web API
        // seamlessly instead of failing or looping App Remote auth views.
        if (hasAuthorizedWebApiSession()) {
            _connectionState.value = SpotifyConnectionState.CONNECTED
            if (!queuedPlaylistUri.isNullOrBlank()) {
                playPlaylistViaWebApi(
                    context = context,
                    spotifyUri = queuedPlaylistUri,
                    playlistName = queuedPlaylistLabel,
                )
            } else if (notifyOnWebFallbackConnected && shouldNotifyUser) {
                showBriefToast(context.getString(R.string.bedtime_spotify_connected_toast))
            }
            return
        }

        if (isAuthServiceError &&
            allowBrowserFallback &&
            allowBrowserFallbackForCurrentFlow &&
            shouldNotifyUser &&
            activity != null
        ) {
            pendingPlaylistUri = queuedPlaylistUri
            pendingPlaylistLabel = queuedPlaylistLabel
            launchBrowserAuth(
                activity = activity,
                preservePendingPlaylist = !queuedPlaylistUri.isNullOrBlank(),
            )
            return
        }

        if (isUserNotAuthorized(throwable)) {
            if (shouldNotifyUser &&
                activity != null &&
                isSpotifyInstalled(activity) &&
                !hasAttemptedNativeAuthForCurrentFlow
            ) {
                hasAttemptedNativeAuthForCurrentFlow = true
                pendingPlaylistUri = queuedPlaylistUri
                pendingPlaylistLabel = queuedPlaylistLabel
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

    private fun playPlaylistViaWebApi(
        context: Context,
        spotifyUri: String,
        playlistName: String?,
    ) {
        webApiExecutor.execute {
            val result = executeWithValidAccessToken { accessToken ->
                val initialPlay = webApiClient.play(accessToken = accessToken, spotifyUri = spotifyUri)
                if (initialPlay !is SpotifyWebApiResult.Error || !initialPlay.isNoActiveDevice) {
                    return@executeWithValidAccessToken initialPlay
                }

                var lastNoActiveDeviceError = initialPlay
                val initialDevices = webApiClient.getDevices(accessToken)
                if (initialDevices is SpotifyWebApiResult.Error && initialDevices.isUnauthorized) {
                    return@executeWithValidAccessToken initialDevices
                }
                if (initialDevices is SpotifyWebApiResult.Success) {
                    val existingDevice = selectPreferredSpotifyDevice(initialDevices.data)
                    if (existingDevice != null) {
                        val targetedPlay = webApiClient.play(
                            accessToken = accessToken,
                            spotifyUri = spotifyUri,
                            deviceId = existingDevice.id,
                        )
                        if (targetedPlay is SpotifyWebApiResult.Success ||
                            (targetedPlay is SpotifyWebApiResult.Error && !targetedPlay.isNoActiveDevice)
                        ) {
                            return@executeWithValidAccessToken targetedPlay
                        }
                        if (targetedPlay is SpotifyWebApiResult.Error && targetedPlay.isNoActiveDevice) {
                            lastNoActiveDeviceError = targetedPlay
                        }
                    }
                }

                wakeSpotifyAction(context, spotifyUri)

                for (attempt in 1..WAKE_RETRY_MAX_ATTEMPTS) {
                    sleepAction(WAKE_RETRY_DELAY_MS)
                    val retryDevices = webApiClient.getDevices(accessToken)
                    if (retryDevices is SpotifyWebApiResult.Error && retryDevices.isUnauthorized) {
                        return@executeWithValidAccessToken retryDevices
                    }
                    if (retryDevices is SpotifyWebApiResult.Success) {
                        val targetDevice = selectPreferredSpotifyDevice(retryDevices.data)
                        if (targetDevice != null) {
                            val retryPlay = webApiClient.play(
                                accessToken = accessToken,
                                spotifyUri = spotifyUri,
                                deviceId = targetDevice.id,
                            )
                            if (retryPlay is SpotifyWebApiResult.Success ||
                                (retryPlay is SpotifyWebApiResult.Error && !retryPlay.isNoActiveDevice)
                            ) {
                                return@executeWithValidAccessToken retryPlay
                            }
                            if (retryPlay is SpotifyWebApiResult.Error && retryPlay.isNoActiveDevice) {
                                lastNoActiveDeviceError = retryPlay
                            }
                        }
                    }
                }

                lastNoActiveDeviceError
            }

            runOnMainThread {
                when (result) {
                    is SpotifyWebApiResult.Success -> {
                        _connectionState.value = SpotifyConnectionState.CONNECTED
                        val label = playlistName?.trim().orEmpty()
                        if (label.isNotEmpty()) {
                            showBriefToast(
                                context.getString(R.string.bedtime_spotify_playing_playlist, label),
                            )
                        }
                    }
                    is SpotifyWebApiResult.Error -> {
                        syncConnectionState()
                        val message = when {
                            result.isUnauthorized -> {
                                "${context.getString(R.string.bedtime_spotify_not_authorized)} (${result.message})"
                            }
                            result.isNoActiveDevice -> {
                                context.getString(R.string.bedtime_spotify_no_active_device)
                            }
                            else -> {
                                "${context.getString(R.string.bedtime_spotify_playback_failed)} (${result.message})"
                            }
                        }
                        showFullErrorToast(context, message)
                    }
                }
            }
        }
    }

    private fun pausePlaybackViaWebApi(context: Context) {
        webApiExecutor.execute {
            val result = executeWithValidAccessToken { accessToken ->
                webApiClient.pause(accessToken = accessToken)
            }
            runOnMainThread {
                when (result) {
                    is SpotifyWebApiResult.Success -> {
                        _connectionState.value = SpotifyConnectionState.CONNECTED
                    }
                    is SpotifyWebApiResult.Error -> {
                        syncConnectionState()
                        val baseMessage = if (result.isUnauthorized) {
                            context.getString(R.string.bedtime_spotify_not_authorized)
                        } else {
                            context.getString(R.string.bedtime_spotify_playback_failed)
                        }
                        showFullErrorToast(context, "$baseMessage (${result.message})")
                    }
                }
            }
        }
    }

    private fun <T> executeWithValidAccessToken(
        call: (accessToken: String) -> SpotifyWebApiResult<T>,
    ): SpotifyWebApiResult<T> {
        val currentToken = resolveOrRefreshAccessToken()
            ?: return SpotifyWebApiResult.Error(
                statusCode = 401,
                message = "No valid Spotify access token",
                isUnauthorized = true,
            )

        val firstAttempt = call(currentToken)
        if (firstAttempt is SpotifyWebApiResult.Error && firstAttempt.isUnauthorized) {
            val refreshedToken = refreshAccessTokenLocked()
            if (refreshedToken != null) {
                return call(refreshedToken)
            }
        }
        return firstAttempt
    }

    private fun resolveOrRefreshAccessToken(): String? {
        val storedAccessToken = authPrefs.getString(KEY_ACCESS_TOKEN, null)?.trim()?.takeIf { it.isNotEmpty() }
        val expiresAtMs = authPrefs.getLong(KEY_TOKEN_EXPIRES_AT_MS, 0L)
        val isTokenFresh = storedAccessToken != null &&
            (expiresAtMs <= 0L || System.currentTimeMillis() < expiresAtMs - TOKEN_EXPIRY_REFRESH_BUFFER_MS)
        if (isTokenFresh) {
            return storedAccessToken
        }
        return refreshAccessTokenLocked()
    }

    private fun refreshAccessTokenLocked(): String? {
        val refreshToken = authPrefs.getString(KEY_REFRESH_TOKEN, null)?.trim()?.takeIf { it.isNotEmpty() }
            ?: return null
        val refreshResult = webApiClient.refreshAccessToken(refreshToken)
        refreshResult.onSuccess { tokenResponse ->
            storeAccessToken(
                accessToken = tokenResponse.accessToken,
                refreshToken = tokenResponse.refreshToken ?: refreshToken,
                expiresInSeconds = tokenResponse.expiresInSeconds,
                scope = tokenResponse.scope,
            )
            return tokenResponse.accessToken
        }.onFailure { error ->
            val msg = error.message.orEmpty()
            if (msg.contains("invalid_grant", ignoreCase = true) ||
                msg.contains("HTTP 400", ignoreCase = true) ||
                msg.contains("HTTP 401", ignoreCase = true)
            ) {
                clearStoredWebApiTokens()
            }
        }
        return null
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
            syncConnectionState()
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
        if (hasAuthServiceFallbackError(throwable)) {
            isAppRemoteAuthServiceUnavailable = true
        }
        if (hasAuthorizedWebApiSession()) {
            _connectionState.value = SpotifyConnectionState.CONNECTED
            val queuedUri = pendingPlaylistUri
            val queuedLabel = pendingPlaylistLabel
            pendingPlaylistUri = null
            pendingPlaylistLabel = null
            if (!queuedUri.isNullOrBlank()) {
                playPlaylistViaWebApi(context, queuedUri, queuedLabel)
                return
            }
        }
        if (isUserNotAuthorized(throwable)) {
            spotifyAppRemote = null
            syncConnectionState()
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
            syncConnectionState()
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
            isConnecting || hasPendingPostRedirectConnect || isTokenExchangeInProgress -> SpotifyConnectionState.CONNECTING
            hasAuthorizedWebApiSession() -> SpotifyConnectionState.CONNECTED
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
