package com.example.data

import com.example.model.BedtimeSpotifyDefaults
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class SpotifyTokenResponse(
    val accessToken: String,
    val refreshToken: String?,
    val expiresInSeconds: Long,
    val scope: String?,
)

data class SpotifyDevice(
    val id: String,
    val name: String,
    val type: String,
    val isActive: Boolean,
    val isRestricted: Boolean,
    val volumePercent: Int?,
)

data class SpotifyWebPlaylist(
    val id: String,
    val name: String,
    val uri: String,
    val trackCount: Int,
    val imageUrl: String?,
)

data class SpotifyWebPlaybackState(
    val isPlaying: Boolean,
    val deviceId: String?,
    val trackUri: String?,
    val contextUri: String?,
)

sealed interface SpotifyWebApiResult<out T> {
    data class Success<T>(val data: T) : SpotifyWebApiResult<T>
    data class Error(
        val statusCode: Int,
        val message: String,
        val reason: String? = null,
        val isUnauthorized: Boolean = statusCode == 401,
        val isNoActiveDevice: Boolean = false,
    ) : SpotifyWebApiResult<Nothing>
}

internal class SpotifyWebApiClient(
    private val httpClient: OkHttpClient,
) {
    companion object {
        private const val SPOTIFY_TOKEN_ENDPOINT = "https://accounts.spotify.com/api/token"
        private const val SPOTIFY_API_BASE = "https://api.spotify.com/v1"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    fun exchangeAuthorizationCode(
        code: String,
        codeVerifier: String,
    ): Result<SpotifyTokenResponse> = runCatching {
        val formBody = FormBody.Builder()
            .add("grant_type", "authorization_code")
            .add("code", code)
            .add("redirect_uri", BedtimeSpotifyDefaults.REDIRECT_URI)
            .add("client_id", BedtimeSpotifyDefaults.CLIENT_ID)
            .add("code_verifier", codeVerifier)
            .build()
        executeTokenRequest(formBody)
    }

    fun refreshAccessToken(refreshToken: String): Result<SpotifyTokenResponse> = runCatching {
        val formBody = FormBody.Builder()
            .add("grant_type", "refresh_token")
            .add("refresh_token", refreshToken)
            .add("client_id", BedtimeSpotifyDefaults.CLIENT_ID)
            .build()
        executeTokenRequest(formBody)
    }

    fun play(
        accessToken: String,
        spotifyUri: String,
        deviceId: String? = null,
    ): SpotifyWebApiResult<Unit> {
        val urlBuilder = "$SPOTIFY_API_BASE/me/player/play".toHttpUrl().newBuilder()
        if (!deviceId.isNullOrBlank()) {
            urlBuilder.addQueryParameter("device_id", deviceId)
        }
        val payload = JSONObject().apply {
            if (spotifyUri.startsWith("spotify:track:", ignoreCase = true)) {
                put("uris", JSONArray().put(spotifyUri))
            } else {
                put("context_uri", spotifyUri)
            }
        }
        val request = Request.Builder()
            .url(urlBuilder.build())
            .header("Authorization", "Bearer $accessToken")
            .put(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return executeApiCall(request) { _, _ -> Unit }
    }

    fun pause(
        accessToken: String,
        deviceId: String? = null,
    ): SpotifyWebApiResult<Unit> {
        val urlBuilder = "$SPOTIFY_API_BASE/me/player/pause".toHttpUrl().newBuilder()
        if (!deviceId.isNullOrBlank()) {
            urlBuilder.addQueryParameter("device_id", deviceId)
        }
        val request = Request.Builder()
            .url(urlBuilder.build())
            .header("Authorization", "Bearer $accessToken")
            .put("".toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return executeApiCall(request) { _, _ -> Unit }
    }

    fun getDevices(accessToken: String): SpotifyWebApiResult<List<SpotifyDevice>> {
        val request = Request.Builder()
            .url("$SPOTIFY_API_BASE/me/player/devices")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        return executeApiCall(request) { _, rawBody ->
            if (rawBody.isBlank()) return@executeApiCall emptyList()
            val devicesJson = JSONObject(rawBody).optJSONArray("devices") ?: return@executeApiCall emptyList()
            buildList {
                for (i in 0 until devicesJson.length()) {
                    val obj = devicesJson.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    if (id.isEmpty()) continue
                    add(
                        SpotifyDevice(
                            id = id,
                            name = obj.optString("name", ""),
                            type = obj.optString("type", ""),
                            isActive = obj.optBoolean("is_active", false),
                            isRestricted = obj.optBoolean("is_restricted", false),
                            volumePercent = if (obj.has("volume_percent") && !obj.isNull("volume_percent")) {
                                obj.optInt("volume_percent")
                            } else {
                                null
                            },
                        ),
                    )
                }
            }
        }
    }

    fun getCurrentPlaylists(
        accessToken: String,
        limit: Int = 20,
        offset: Int = 0,
    ): SpotifyWebApiResult<List<SpotifyWebPlaylist>> {
        val url = "$SPOTIFY_API_BASE/me/playlists".toHttpUrl().newBuilder()
            .addQueryParameter("limit", limit.coerceIn(1, 50).toString())
            .addQueryParameter("offset", offset.coerceAtLeast(0).toString())
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        return executeApiCall(request) { _, rawBody ->
            if (rawBody.isBlank()) return@executeApiCall emptyList()
            val itemsJson = JSONObject(rawBody).optJSONArray("items") ?: return@executeApiCall emptyList()
            buildList {
                for (i in 0 until itemsJson.length()) {
                    val obj = itemsJson.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val uri = obj.optString("uri").trim()
                    val name = obj.optString("name").trim()
                    if (id.isEmpty() || uri.isEmpty()) continue
                    val tracksObj = obj.optJSONObject("tracks")
                    val imagesArr = obj.optJSONArray("images")
                    val imageUrl = imagesArr?.optJSONObject(0)?.optString("url")?.takeIf { it.isNotBlank() }
                    add(
                        SpotifyWebPlaylist(
                            id = id,
                            name = name.ifEmpty { id },
                            uri = uri,
                            trackCount = tracksObj?.optInt("total", 0) ?: 0,
                            imageUrl = imageUrl,
                        ),
                    )
                }
            }
        }
    }

    fun getPlaybackState(accessToken: String): SpotifyWebApiResult<SpotifyWebPlaybackState?> {
        val request = Request.Builder()
            .url("$SPOTIFY_API_BASE/me/player")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        return executeApiCall(request) { statusCode, rawBody ->
            if (statusCode == 204 || rawBody.isBlank()) {
                return@executeApiCall null
            }
            val json = JSONObject(rawBody)
            val deviceObj = json.optJSONObject("device")
            val itemObj = json.optJSONObject("item")
            val contextObj = json.optJSONObject("context")
            SpotifyWebPlaybackState(
                isPlaying = json.optBoolean("is_playing", false),
                deviceId = deviceObj?.optString("id")?.takeIf { it.isNotBlank() },
                trackUri = itemObj?.optString("uri")?.takeIf { it.isNotBlank() },
                contextUri = contextObj?.optString("uri")?.takeIf { it.isNotBlank() },
            )
        }
    }

    private fun executeTokenRequest(formBody: FormBody): SpotifyTokenResponse {
        val request = Request.Builder()
            .url(SPOTIFY_TOKEN_ENDPOINT)
            .post(formBody)
            .build()
        httpClient.newCall(request).execute().use { response ->
            val rawBody = response.body?.string()?.trim().orEmpty()
            if (!response.isSuccessful) {
                val parsedError = parseTokenError(rawBody, response.code)
                throw IllegalStateException(parsedError)
            }
            if (rawBody.isEmpty()) {
                throw IllegalStateException("Empty response from Spotify token endpoint (HTTP ${response.code})")
            }
            val json = JSONObject(rawBody)
            val accessToken = json.optString("access_token").takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("Spotify token response missing access_token")
            val refreshToken = json.optString("refresh_token").takeIf { it.isNotBlank() }
            val expiresInSec = json.optLong("expires_in", 3600L).coerceAtLeast(0L)
            val scope = json.optString("scope").takeIf { it.isNotBlank() }
            return SpotifyTokenResponse(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresInSeconds = expiresInSec,
                scope = scope,
            )
        }
    }

    private fun <T> executeApiCall(
        request: Request,
        parser: (statusCode: Int, rawBody: String) -> T,
    ): SpotifyWebApiResult<T> {
        return try {
            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string()?.trim().orEmpty()
                if (response.isSuccessful) {
                    SpotifyWebApiResult.Success(parser(response.code, rawBody))
                } else {
                    val (message, reason) = parseWebApiError(rawBody, response.code)
                    val isNoActiveDevice = response.code == 404 && (
                        reason.equals("NO_ACTIVE_DEVICE", ignoreCase = true) ||
                            message.contains("No active device", ignoreCase = true)
                        )
                    SpotifyWebApiResult.Error(
                        statusCode = response.code,
                        message = message,
                        reason = reason,
                        isUnauthorized = response.code == 401,
                        isNoActiveDevice = isNoActiveDevice,
                    )
                }
            }
        } catch (t: Throwable) {
            SpotifyWebApiResult.Error(
                statusCode = -1,
                message = t.message?.takeIf { it.isNotBlank() } ?: t::class.java.simpleName,
                isUnauthorized = false,
            )
        }
    }

    private fun parseTokenError(
        rawBody: String,
        statusCode: Int,
    ): String {
        if (rawBody.isNotEmpty()) {
            runCatching {
                val json = JSONObject(rawBody)
                val error = json.optString("error").trim()
                val desc = json.optString("error_description").trim()
                val combined = listOf(error, desc).filter { it.isNotEmpty() }.joinToString(": ")
                if (combined.isNotEmpty()) {
                    return "HTTP $statusCode $combined"
                }
            }
        }
        return "HTTP $statusCode from Spotify token endpoint"
    }

    private fun parseWebApiError(
        rawBody: String,
        statusCode: Int,
    ): Pair<String, String?> {
        if (rawBody.isNotEmpty()) {
            runCatching {
                val json = JSONObject(rawBody)
                val errorObj = json.optJSONObject("error")
                if (errorObj != null) {
                    val msg = errorObj.optString("message").trim()
                    val reason = errorObj.optString("reason").trim().takeIf { it.isNotEmpty() }
                    val formatted = msg.ifEmpty { "HTTP $statusCode" }
                    return formatted to reason
                }
                val flatError = json.optString("error").trim()
                if (flatError.isNotEmpty()) {
                    return flatError to null
                }
            }
        }
        return "HTTP $statusCode" to null
    }
}
