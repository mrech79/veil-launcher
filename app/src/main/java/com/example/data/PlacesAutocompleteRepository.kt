package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.example.model.PlacePredictionItem
import com.example.ui.screens.evaluateDrawerQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

class PlacesAutocompleteRepository(
    private val context: Context? = null,
    private val endpointUrl: String = PLACES_AUTOCOMPLETE_URL,
    private val httpClient: OkHttpClient = defaultHttpClient(),
) {
    companion object {
        const val PLACES_AUTOCOMPLETE_URL = "https://places.googleapis.com/v1/places:autocomplete"
        const val FIELD_MASK =
            "suggestions.placePrediction.placeId," +
                "suggestions.placePrediction.text.text," +
                "suggestions.placePrediction.structuredFormat.mainText.text," +
                "suggestions.placePrediction.structuredFormat.secondaryText.text"
        const val MAX_RESULTS = 5
        const val LOCATION_BIAS_RADIUS_METERS = 50_000.0
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val MATH_OPERATOR_CHARS = setOf('+', '*', '/', '^', '%', '=', '(', ')', '×', '÷', '−')

        private fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .build()

        internal fun shouldQueryPlacesAutocomplete(query: String, apiKey: String): Boolean {
            if (apiKey.isBlank()) return false
            val trimmed = query.trim()
            if (trimmed.length < 3) return false
            if (evaluateDrawerQuery(trimmed) != null) return false
            val hasLetters = trimmed.any { it.isLetter() }
            if (!hasLetters && trimmed.any { it in MATH_OPERATOR_CHARS }) {
                return false
            }
            return true
        }

        internal fun buildRequestBodyJson(
            query: String,
            latitude: Double? = null,
            longitude: Double? = null,
        ): String {
            val body = JSONObject().apply {
                put("input", query)
                put("includeQueryPredictions", false)
                if (latitude != null && longitude != null && latitude.isFinite() && longitude.isFinite()) {
                    put(
                        "locationBias",
                        JSONObject().put(
                            "circle",
                            JSONObject()
                                .put(
                                    "center",
                                    JSONObject()
                                        .put("latitude", latitude)
                                        .put("longitude", longitude),
                                )
                                .put("radius", LOCATION_BIAS_RADIUS_METERS),
                        ),
                    )
                }
            }
            return body.toString()
        }

        internal fun parseAutocompleteResponse(rawJson: String): List<PlacePredictionItem> {
            val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
            val suggestions = root.optJSONArray("suggestions") ?: return emptyList()
            val results = ArrayList<PlacePredictionItem>(MAX_RESULTS)
            for (index in 0 until suggestions.length()) {
                if (results.size >= MAX_RESULTS) break
                val itemObj = suggestions.optJSONObject(index) ?: continue
                val prediction = itemObj.optJSONObject("placePrediction") ?: continue
                val placeId = prediction.optString("placeId", "").trim()
                val textObj = prediction.optJSONObject("text")
                val rawFullText = textObj?.optString("text", "")?.trim().orEmpty()
                val structured = prediction.optJSONObject("structuredFormat")
                val rawMainText = structured?.optJSONObject("mainText")?.optString("text", "")?.trim().orEmpty()
                val secondaryText = structured?.optJSONObject("secondaryText")?.optString("text", "")?.trim().orEmpty()

                val mainText = rawMainText.ifEmpty { rawFullText }
                val fullText = rawFullText.ifEmpty {
                    listOf(mainText, secondaryText)
                        .filter { it.isNotBlank() }
                        .joinToString(", ")
                }
                if (fullText.isEmpty() || mainText.isEmpty()) continue

                results.add(
                    PlacePredictionItem(
                        placeId = placeId.ifEmpty { "$index:$fullText" },
                        fullText = fullText,
                        mainText = mainText,
                        secondaryText = secondaryText,
                    ),
                )
            }
            return results
        }
    }

    suspend fun fetchAutocomplete(
        query: String,
        apiKey: String,
    ): List<PlacePredictionItem> = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        val trimmedQuery = query.trim()
        if (!shouldQueryPlacesAutocomplete(trimmedQuery, trimmedKey)) {
            return@withContext emptyList()
        }

        val lastLocation = readLastKnownLocationIfPermitted()
        val payload = buildRequestBodyJson(
            query = trimmedQuery,
            latitude = lastLocation?.latitude,
            longitude = lastLocation?.longitude,
        )

        val request = Request.Builder()
            .url(endpointUrl)
            .header("Content-Type", "application/json")
            .header("X-Goog-Api-Key", trimmedKey)
            .header("X-Goog-FieldMask", FIELD_MASK)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val call = httpClient.newCall(request)
        val rawBody = executeCancellable(call) ?: return@withContext emptyList()
        parseAutocompleteResponse(rawBody)
    }

    private suspend fun executeCancellable(call: Call): String? =
        suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation {
                runCatching { call.cancel() }
            }
            call.enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (cont.isActive) {
                            cont.resume(null)
                        }
                    }

                    override fun onResponse(call: Call, response: Response) {
                        response.use { res ->
                            val body = if (res.isSuccessful) {
                                runCatching { res.body?.string() }.getOrNull()
                            } else {
                                null
                            }
                            if (cont.isActive) {
                                cont.resume(body)
                            }
                        }
                    }
                },
            )
        }

    @SuppressLint("MissingPermission")
    private fun readLastKnownLocationIfPermitted(): Location? {
        val appCtx = context ?: return null
        val hasCoarse = ContextCompat.checkSelfPermission(
            appCtx,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val hasFine = ContextCompat.checkSelfPermission(
            appCtx,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasCoarse && !hasFine) return null

        val lm = appCtx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        return listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        ).mapNotNull { provider ->
            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }
    }
}
