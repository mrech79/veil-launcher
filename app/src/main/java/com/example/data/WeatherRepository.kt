package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.model.DailyWeatherForecast
import com.example.model.WeatherState
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.abs

@JsonClass(generateAdapter = true)
data class OpenMeteoResponse(
    @Json(name = "current") val current: CurrentWeatherDto?,
    @Json(name = "daily") val daily: DailyWeatherDto? = null,
)

@JsonClass(generateAdapter = true)
data class CurrentWeatherDto(
    @Json(name = "temperature_2m") val temperature2m: Double,
    @Json(name = "weather_code") val weatherCode: Int,
    @Json(name = "is_day") val isDay: Int = 1,
    @Json(name = "wind_speed_10m") val windSpeed10m: Double? = null,
    @Json(name = "wind_direction_10m") val windDirection10m: Int? = null,
    @Json(name = "relative_humidity_2m") val relativeHumidity2m: Int? = null,
    @Json(name = "precipitation_probability") val precipitationProbability: Int? = null,
    @Json(name = "uv_index") val uvIndex: Double? = null,
)

@JsonClass(generateAdapter = true)
data class DailyWeatherDto(
    @Json(name = "weather_code") val weatherCode: List<Int> = emptyList(),
    @Json(name = "temperature_2m_max") val temperature2mMax: List<Double> = emptyList(),
    @Json(name = "temperature_2m_min") val temperature2mMin: List<Double> = emptyList(),
    @Json(name = "precipitation_probability_max") val precipitationProbabilityMax: List<Int?> = emptyList(),
    @Json(name = "uv_index_max") val uvIndexMax: List<Double?> = emptyList(),
    @Json(name = "sunrise") val sunrise: List<String> = emptyList(),
    @Json(name = "sunset") val sunset: List<String> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class CachedDailyWeatherDto(
    @Json(name = "weatherCode") val weatherCode: Int,
    @Json(name = "temperatureMaxC") val temperatureMaxC: Double,
    @Json(name = "temperatureMinC") val temperatureMinC: Double? = null,
    @Json(name = "precipitationProbabilityPercent") val precipitationProbabilityPercent: Int? = null,
    @Json(name = "uvIndexMax") val uvIndexMax: Double? = null,
)

@JsonClass(generateAdapter = true)
data class CachedWeatherRecord(
    @Json(name = "temperatureC") val temperatureC: Double,
    @Json(name = "weatherCode") val weatherCode: Int,
    @Json(name = "summary") val summary: String,
    @Json(name = "isDay") val isDay: Boolean,
    @Json(name = "dailyForecasts") val dailyForecasts: List<CachedDailyWeatherDto> = emptyList(),
    @Json(name = "windSpeedKmh") val windSpeedKmh: Double? = null,
    @Json(name = "windDirectionDegrees") val windDirectionDegrees: Int? = null,
    @Json(name = "humidityPercent") val humidityPercent: Int? = null,
    @Json(name = "precipitationProbabilityPercent") val precipitationProbabilityPercent: Int? = null,
    @Json(name = "uvIndex") val uvIndex: Double? = null,
    @Json(name = "cityName") val cityName: String? = null,
    @Json(name = "countryCode") val countryCode: String? = null,
    @Json(name = "sunriseTimeIso") val sunriseTimeIso: String? = null,
    @Json(name = "sunsetTimeIso") val sunsetTimeIso: String? = null,
    @Json(name = "fetchedAtWallMs") val fetchedAtWallMs: Long = 0L,
    @Json(name = "fetchedBootCount") val fetchedBootCount: Int = -1,
    @Json(name = "fetchedBootEpochMs") val fetchedBootEpochMs: Long = 0L,
) {
    fun toWeatherState(): WeatherState.Loaded = WeatherState.Loaded(
        temperatureC = temperatureC,
        weatherCode = weatherCode,
        summary = summary,
        isDay = isDay,
        dailyForecasts = dailyForecasts.map { d ->
            DailyWeatherForecast(
                weatherCode = d.weatherCode,
                temperatureMaxC = d.temperatureMaxC,
                temperatureMinC = d.temperatureMinC,
                precipitationProbabilityPercent = d.precipitationProbabilityPercent,
                uvIndexMax = d.uvIndexMax,
            )
        },
        windSpeedKmh = windSpeedKmh,
        windDirectionDegrees = windDirectionDegrees,
        humidityPercent = humidityPercent,
        precipitationProbabilityPercent = precipitationProbabilityPercent,
        uvIndex = uvIndex,
        cityName = cityName,
        countryCode = countryCode,
        sunriseTimeIso = sunriseTimeIso,
        sunsetTimeIso = sunsetTimeIso,
    )
}

interface OpenMeteoService {
    @GET("forecast")
    suspend fun getCurrentWeather(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String =
            "temperature_2m,weather_code,is_day,wind_speed_10m,wind_direction_10m,relative_humidity_2m,precipitation_probability,uv_index",
        @Query("daily") daily: String =
            "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,uv_index_max,sunrise,sunset",
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 5,
    ): OpenMeteoResponse
}

class WeatherRepository(
    context: Context,
) {
    companion object {
        private const val CACHE_PREFS_NAME = "veil_weather_cache"
        private const val KEY_CACHED_WEATHER_JSON = "cached_weather_record_json"
        private const val BOOT_EPOCH_DRIFT_TOLERANCE_MS = 60_000L

        private val sharedScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val sharedMoshi: Moshi by lazy { Moshi.Builder().build() }
        private val cacheAdapter by lazy { sharedMoshi.adapter(CachedWeatherRecord::class.java) }
        private val sharedClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build()
        }
        private val sharedApi: OpenMeteoService by lazy {
            Retrofit.Builder()
                .baseUrl("https://api.open-meteo.com/v1/")
                .client(sharedClient)
                .addConverterFactory(MoshiConverterFactory.create(sharedMoshi))
                .build()
                .create(OpenMeteoService::class.java)
        }

        private val inFlightLock = Any()
        @Volatile
        private var inFlightFetch: Deferred<WeatherState>? = null

        private val _cachedWeatherFlow = MutableStateFlow<CachedWeatherRecord?>(null)
        val cachedWeatherFlow: StateFlow<CachedWeatherRecord?> = _cachedWeatherFlow.asStateFlow()

        fun isRefreshInFlight(): Boolean = synchronized(inFlightLock) {
            inFlightFetch?.isActive == true
        }

        fun readCurrentBootCount(context: Context): Int = runCatching {
            Settings.Global.getInt(context.applicationContext.contentResolver, Settings.Global.BOOT_COUNT, -1)
        }.getOrDefault(-1)

        fun currentBootEpochMs(
            nowWallMs: Long = System.currentTimeMillis(),
            elapsedRealtimeMs: Long = SystemClock.elapsedRealtime(),
        ): Long = nowWallMs - elapsedRealtimeMs

        fun isRecordStaleOrFromPreviousBoot(
            record: CachedWeatherRecord?,
            maxAgeMs: Long,
            currentBootCount: Int,
            nowWallMs: Long = System.currentTimeMillis(),
            elapsedRealtimeMs: Long = SystemClock.elapsedRealtime(),
        ): Boolean {
            if (record == null || record.fetchedAtWallMs <= 0L) return true
            if (currentBootCount >= 0) {
                if (record.fetchedBootCount != currentBootCount) return true
            } else {
                val nowBootEpoch = currentBootEpochMs(nowWallMs, elapsedRealtimeMs)
                if (record.fetchedBootEpochMs <= 0L ||
                    abs(nowBootEpoch - record.fetchedBootEpochMs) > BOOT_EPOCH_DRIFT_TOLERANCE_MS
                ) {
                    return true
                }
            }
            val ageMs = nowWallMs - record.fetchedAtWallMs
            return ageMs < 0L || ageMs >= maxAgeMs
        }

        fun readCachedWeather(context: Context): CachedWeatherRecord? {
            _cachedWeatherFlow.value?.let { return it }
            val prefs = context.applicationContext.getSharedPreferences(CACHE_PREFS_NAME, Context.MODE_PRIVATE)
            val json = prefs.getString(KEY_CACHED_WEATHER_JSON, null) ?: return null
            val parsed = runCatching { cacheAdapter.fromJson(json) }.getOrNull()
            if (parsed != null) {
                _cachedWeatherFlow.value = parsed
            }
            return parsed
        }

        private fun persistCachedWeather(
            context: Context,
            loaded: WeatherState.Loaded,
        ): CachedWeatherRecord {
            val nowWallMs = System.currentTimeMillis()
            val record = CachedWeatherRecord(
                temperatureC = loaded.temperatureC,
                weatherCode = loaded.weatherCode,
                summary = loaded.summary,
                isDay = loaded.isDay,
                dailyForecasts = loaded.dailyForecasts.map { d ->
                    CachedDailyWeatherDto(
                        weatherCode = d.weatherCode,
                        temperatureMaxC = d.temperatureMaxC,
                        temperatureMinC = d.temperatureMinC,
                        precipitationProbabilityPercent = d.precipitationProbabilityPercent,
                        uvIndexMax = d.uvIndexMax,
                    )
                },
                windSpeedKmh = loaded.windSpeedKmh,
                windDirectionDegrees = loaded.windDirectionDegrees,
                humidityPercent = loaded.humidityPercent,
                precipitationProbabilityPercent = loaded.precipitationProbabilityPercent,
                uvIndex = loaded.uvIndex,
                cityName = loaded.cityName,
                countryCode = loaded.countryCode,
                sunriseTimeIso = loaded.sunriseTimeIso,
                sunsetTimeIso = loaded.sunsetTimeIso,
                fetchedAtWallMs = nowWallMs,
                fetchedBootCount = readCurrentBootCount(context),
                fetchedBootEpochMs = currentBootEpochMs(nowWallMs = nowWallMs),
            )
            _cachedWeatherFlow.value = record
            runCatching {
                val json = cacheAdapter.toJson(record)
                context.applicationContext
                    .getSharedPreferences(CACHE_PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_CACHED_WEATHER_JSON, json)
                    .apply()
            }
            return record
        }
    }

    private val appContext = context.applicationContext

    fun hasLocationPermission(): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    fun readCachedWeather(): CachedWeatherRecord? = Companion.readCachedWeather(appContext)

    fun isCachedWeatherStaleOrFromPreviousBoot(maxAgeMs: Long): Boolean {
        val cached = readCachedWeather()
        return isRecordStaleOrFromPreviousBoot(
            record = cached,
            maxAgeMs = maxAgeMs,
            currentBootCount = readCurrentBootCount(appContext),
        )
    }

    /**
     * Fetches current weather, deduplicating any overlapping network calls across
     * [LauncherViewModel], [com.example.service.WeatherBootRefreshWorker], and
     * [com.example.service.SolarShuffleReceiver].
     */
    suspend fun fetchCurrentWeather(): WeatherState {
        if (!hasLocationPermission()) {
            return WeatherState.NeedsPermission
        }
        val deferred = synchronized(inFlightLock) {
            val active = inFlightFetch
            if (active != null && active.isActive) {
                active
            } else {
                val created = sharedScope.async {
                    performNetworkFetch()
                }
                created.invokeOnCompletion {
                    synchronized(inFlightLock) {
                        if (inFlightFetch === created) {
                            inFlightFetch = null
                        }
                    }
                }
                inFlightFetch = created
                created
            }
        }
        return deferred.await()
    }

    private suspend fun performNetworkFetch(): WeatherState = withContext(Dispatchers.IO) {
        if (!hasLocationPermission()) {
            return@withContext WeatherState.NeedsPermission
        }
        val location = getBestAvailableLocation() ?: return@withContext WeatherState.Unavailable
        return@withContext try {
            val response = sharedApi.getCurrentWeather(
                latitude = location.latitude,
                longitude = location.longitude,
            )
            val current = response.current ?: return@withContext WeatherState.Unavailable
            val dailyForecasts = response.daily?.let { d ->
                val count = minOf(d.weatherCode.size, d.temperature2mMax.size)
                (0 until count).map { idx ->
                    DailyWeatherForecast(
                        weatherCode = d.weatherCode[idx],
                        temperatureMaxC = d.temperature2mMax[idx],
                        temperatureMinC = d.temperature2mMin.getOrNull(idx),
                        precipitationProbabilityPercent = d.precipitationProbabilityMax.getOrNull(idx),
                        uvIndexMax = d.uvIndexMax.getOrNull(idx),
                    )
                }
            }.orEmpty()
            val (cityName, countryCode) = resolveCityAndCountry(location.latitude, location.longitude)
            val loaded = WeatherState.Loaded(
                temperatureC = current.temperature2m,
                weatherCode = current.weatherCode,
                summary = wmoSummary(current.weatherCode),
                isDay = current.isDay == 1,
                dailyForecasts = dailyForecasts,
                windSpeedKmh = current.windSpeed10m,
                windDirectionDegrees = current.windDirection10m,
                humidityPercent = current.relativeHumidity2m,
                precipitationProbabilityPercent = current.precipitationProbability
                    ?: dailyForecasts.firstOrNull()?.precipitationProbabilityPercent,
                uvIndex = current.uvIndex ?: dailyForecasts.firstOrNull()?.uvIndexMax,
                cityName = cityName,
                countryCode = countryCode,
                sunriseTimeIso = response.daily?.sunrise?.firstOrNull(),
                sunsetTimeIso = response.daily?.sunset?.firstOrNull(),
            )
            persistCachedWeather(appContext, loaded)
            loaded
        } catch (_: Exception) {
            WeatherState.Unavailable
        }
    }

    private suspend fun resolveCityAndCountry(
        latitude: Double,
        longitude: Double,
    ): Pair<String?, String?> {
        if (!Geocoder.isPresent()) return null to null
        val geocoder = Geocoder(appContext, Locale.getDefault())
        val address: Address? = withTimeoutOrNull(2_500L) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    runCatching {
                        geocoder.getFromLocation(latitude, longitude, 1) { addresses ->
                            if (cont.isActive) cont.resume(addresses.firstOrNull())
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                runCatching { geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull() }.getOrNull()
            }
        }
        val city = address?.locality?.takeIf { it.isNotBlank() }
            ?: address?.subAdminArea?.takeIf { it.isNotBlank() }
            ?: address?.adminArea?.takeIf { it.isNotBlank() }
        val country = address?.countryCode?.takeIf { it.isNotBlank() }
        return city to country
    }

    @SuppressLint("MissingPermission")
    private suspend fun getBestAvailableLocation(): Location? {
        if (!hasLocationPermission()) return null
        val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null

        val lastKnown = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
            LocationManager.GPS_PROVIDER,
        ).mapNotNull { provider ->
            runCatching {
                if (lm.isProviderEnabled(provider)) lm.getLastKnownLocation(provider) else null
            }.getOrNull()
        }.maxByOrNull { it.time }

        if (lastKnown != null && System.currentTimeMillis() - lastKnown.time < 30 * 60 * 1000L) {
            return lastKnown
        }

        val provider = when {
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            else -> return lastKnown
        }

        val fresh = withTimeoutOrNull(6_000L) {
            suspendCancellableCoroutine<Location?> { cont ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val signal = CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    runCatching {
                        lm.getCurrentLocation(
                            provider,
                            signal,
                            ContextCompat.getMainExecutor(appContext),
                        ) { loc ->
                            if (cont.isActive) cont.resume(loc)
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                } else {
                    val listener = object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            lm.removeUpdates(this)
                            if (cont.isActive) cont.resume(location)
                        }

                        @Deprecated("Deprecated in API 29")
                        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                    }
                    cont.invokeOnCancellation { runCatching { lm.removeUpdates(listener) } }
                    runCatching {
                        @Suppress("DEPRECATION")
                        lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        }
        return fresh ?: lastKnown
    }

    private fun wmoSummary(code: Int): String = when (code) {
        0 -> "Clear"
        1 -> "Mainly clear"
        2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Fog"
        51, 53, 55, 56, 57 -> "Drizzle"
        61, 63, 65, 66, 67 -> "Rain"
        71, 73, 75, 77 -> "Snow"
        80, 81, 82 -> "Showers"
        85, 86 -> "Snow showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Clear"
    }
}
