package com.example.model

import androidx.compose.runtime.Immutable
import com.squareup.moshi.JsonClass
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

enum class WallpaperTarget {
    HOME,
    LOCK,
    BOTH,
}

object WallpaperKind {
    const val SYSTEM = "system"
    const val PHOTO = "photo"
    const val VIDEO = "video"
    const val SEASONAL_VIDEO = "seasonal_video"
    const val DARK_GRADIENT = "dark_gradient"

    val allKinds = setOf(SYSTEM, PHOTO, VIDEO, SEASONAL_VIDEO, DARK_GRADIENT)
}

object WallpaperSourceKind {
    const val SYSTEM = "system"
    const val UPLOADED_PHOTOS = "uploaded_photos"
    const val VIDEO = "video"

    val allSources = setOf(SYSTEM, UPLOADED_PHOTOS, VIDEO)
}

object WallpaperFitMode {
    const val COVER = "cover"
    const val CONTAIN = "contain"

    val allModes = setOf(COVER, CONTAIN)
}

object DynamicPreviewWeatherMode {
    const val AUTO = "auto"
    const val SUNNY = "sunny"
    const val CLOUDY = "cloudy"
    const val OVERCAST_PRE_STORM = "overcast_pre_storm"
    const val FOG = "fog"
    const val RAIN = "rain"
    const val STORM = "storm"
    const val DUSK_DAWN = "dusk_dawn"
    const val NIGHT = "night"

    val cycleOrder = listOf(
        AUTO,
        SUNNY,
        CLOUDY,
        OVERCAST_PRE_STORM,
        FOG,
        RAIN,
        STORM,
        DUSK_DAWN,
        NIGHT,
    )

    fun next(current: String): String {
        val idx = cycleOrder.indexOf(current)
        return if (idx < 0) SUNNY else cycleOrder[(idx + 1) % cycleOrder.size]
    }

    fun label(mode: String): String = when (mode) {
        SUNNY -> "Sunny"
        CLOUDY -> "Cloudy"
        OVERCAST_PRE_STORM -> "Overcast (Pre-Storm)"
        FOG -> "Fog"
        RAIN -> "Rain"
        STORM -> "Storm"
        DUSK_DAWN -> "Dusk/Dawn"
        NIGHT -> "Clear Night"
        else -> "Auto"
    }

    fun toAtmospherePreset(mode: String): String? = when (mode) {
        SUNNY -> SeasonalAtmospherePreset.CLEAR_DAY
        CLOUDY -> SeasonalAtmospherePreset.CLOUDY_OVERCAST
        OVERCAST_PRE_STORM -> SeasonalAtmospherePreset.OVERCAST_PRE_STORM
        FOG -> SeasonalAtmospherePreset.FOG
        RAIN -> SeasonalAtmospherePreset.RAIN
        STORM -> SeasonalAtmospherePreset.THUNDERSTORM
        DUSK_DAWN -> SeasonalAtmospherePreset.DUSK_DAWN
        NIGHT -> SeasonalAtmospherePreset.CLEAR_NIGHT
        else -> null
    }
}

object SeasonalWeatherType {
    const val NONE = "none"
    const val SNOW = "snow"
    const val RAIN = "rain"
    const val LIGHTNING = "lightning"
    const val LEAVES = "leaves"
    const val FOG = "fog"

    val primaryChoices = listOf(NONE, SNOW, RAIN, LIGHTNING, LEAVES, FOG)
    val secondaryChoices = listOf(NONE, SNOW, RAIN, LIGHTNING, LEAVES, FOG)
}

@Immutable
data class SeasonalParamDef(
    val key: String,
    val label: String,
    val min: Float,
    val max: Float,
    val step: Float,
    val defaultValue: Float,
    val formatValue: (Float) -> String,
)

@Immutable
data class SeasonalWeatherMeta(
    val type: String,
    val label: String,
    val badge: String,
    val params: List<SeasonalParamDef>,
)

object SeasonalWeatherCatalog {
    val allWeather: List<SeasonalWeatherMeta> = listOf(
        SeasonalWeatherMeta(
            type = SeasonalWeatherType.SNOW,
            label = "Snow",
            badge = "❄️",
            params = listOf(
                SeasonalParamDef(
                    key = "density",
                    label = "Flake Density",
                    min = 30f,
                    max = 450f,
                    step = 10f,
                    defaultValue = 180f,
                    formatValue = { "${it.roundToInt()}" },
                ),
                SeasonalParamDef(
                    key = "speed",
                    label = "Fall Speed",
                    min = 0.3f,
                    max = 3.0f,
                    step = 0.1f,
                    defaultValue = 1.1f,
                    formatValue = { String.format(Locale.US, "%.1fx", it) },
                ),
                SeasonalParamDef(
                    key = "size",
                    label = "Flake Size",
                    min = 0.5f,
                    max = 2.5f,
                    step = 0.1f,
                    defaultValue = 1.1f,
                    formatValue = { String.format(Locale.US, "%.1fx", it) },
                ),
                SeasonalParamDef(
                    key = "wind",
                    label = "Wind Drift",
                    min = -3.0f,
                    max = 3.0f,
                    step = 0.1f,
                    defaultValue = 0.4f,
                    formatValue = {
                        val prefix = if (it > 0.05f) "+" else ""
                        "$prefix${String.format(Locale.US, "%.1f", it)}"
                    },
                ),
            ),
        ),
        SeasonalWeatherMeta(
            type = SeasonalWeatherType.RAIN,
            label = "Rain",
            badge = "🌧️",
            params = listOf(
                SeasonalParamDef(
                    key = "density",
                    label = "Rain Intensity",
                    min = 60f,
                    max = 700f,
                    step = 20f,
                    defaultValue = 320f,
                    formatValue = { "${it.roundToInt()}" },
                ),
                SeasonalParamDef(
                    key = "speed",
                    label = "Drop Speed",
                    min = 0.5f,
                    max = 2.5f,
                    step = 0.1f,
                    defaultValue = 1.3f,
                    formatValue = { String.format(Locale.US, "%.1fx", it) },
                ),
                SeasonalParamDef(
                    key = "length",
                    label = "Streak Length",
                    min = 10f,
                    max = 55f,
                    step = 2f,
                    defaultValue = 26f,
                    formatValue = { "${it.roundToInt()}px" },
                ),
                SeasonalParamDef(
                    key = "windAngle",
                    label = "Wind Slant",
                    min = -25f,
                    max = 25f,
                    step = 1f,
                    defaultValue = -8f,
                    formatValue = { "${it.roundToInt()}°" },
                ),
            ),
        ),
        SeasonalWeatherMeta(
            type = SeasonalWeatherType.LIGHTNING,
            label = "Lightning",
            badge = "⚡",
            params = listOf(
                SeasonalParamDef(
                    key = "frequency",
                    label = "Strike Frequency",
                    min = 1f,
                    max = 10f,
                    step = 1f,
                    defaultValue = 4f,
                    formatValue = { "${it.roundToInt()}/10" },
                ),
                SeasonalParamDef(
                    key = "brightness",
                    label = "Bolt Brightness",
                    min = 0.3f,
                    max = 1.5f,
                    step = 0.1f,
                    defaultValue = 1.0f,
                    formatValue = { "${(it * 100f).roundToInt()}%" },
                ),
                SeasonalParamDef(
                    key = "complexity",
                    label = "Branching",
                    min = 1f,
                    max = 5f,
                    step = 1f,
                    defaultValue = 3f,
                    formatValue = { "Lv ${it.roundToInt()}" },
                ),
                SeasonalParamDef(
                    key = "skyGlow",
                    label = "Cloud Flash Glow",
                    min = 0.0f,
                    max = 1.0f,
                    step = 0.05f,
                    defaultValue = 0.45f,
                    formatValue = { "${(it * 100f).roundToInt()}%" },
                ),
            ),
        ),
        SeasonalWeatherMeta(
            type = SeasonalWeatherType.LEAVES,
            label = "Fall Leaves",
            badge = "🍂",
            params = listOf(
                SeasonalParamDef(
                    key = "count",
                    label = "Leaf Count",
                    min = 15f,
                    max = 180f,
                    step = 5f,
                    defaultValue = 65f,
                    formatValue = { "${it.roundToInt()}" },
                ),
                SeasonalParamDef(
                    key = "speed",
                    label = "Fall Speed",
                    min = 0.3f,
                    max = 2.5f,
                    step = 0.1f,
                    defaultValue = 1.0f,
                    formatValue = { String.format(Locale.US, "%.1fx", it) },
                ),
                SeasonalParamDef(
                    key = "sway",
                    label = "Flutter & Sway",
                    min = 0.2f,
                    max = 2.5f,
                    step = 0.1f,
                    defaultValue = 1.2f,
                    formatValue = { String.format(Locale.US, "%.1fx", it) },
                ),
                SeasonalParamDef(
                    key = "size",
                    label = "Leaf Size",
                    min = 0.5f,
                    max = 2.2f,
                    step = 0.1f,
                    defaultValue = 1.1f,
                    formatValue = { String.format(Locale.US, "%.1fx", it) },
                ),
            ),
        ),
        SeasonalWeatherMeta(
            type = SeasonalWeatherType.FOG,
            label = "Fog",
            badge = "🌫️",
            params = listOf(
                SeasonalParamDef(
                    key = "density",
                    label = "Density",
                    min = 0.15f,
                    max = 1.0f,
                    step = 0.05f,
                    defaultValue = 0.55f,
                    formatValue = { "${(it * 100f).roundToInt()}%" },
                ),
                SeasonalParamDef(
                    key = "speed",
                    label = "Drift Speed",
                    min = 0.1f,
                    max = 2.5f,
                    step = 0.1f,
                    defaultValue = 1.0f,
                    formatValue = { String.format(Locale.US, "%.1fx", it) },
                ),
                SeasonalParamDef(
                    key = "height",
                    label = "Coverage",
                    min = 0.25f,
                    max = 1.0f,
                    step = 0.05f,
                    defaultValue = 0.65f,
                    formatValue = { "${(it * 100f).roundToInt()}%" },
                ),
                SeasonalParamDef(
                    key = "turbulence",
                    label = "Wisps / Swirl",
                    min = 0.2f,
                    max = 2.0f,
                    step = 0.1f,
                    defaultValue = 1.0f,
                    formatValue = { String.format(Locale.US, "%.1fx", it) },
                ),
            ),
        ),
    )

    fun metaFor(type: String): SeasonalWeatherMeta? = allWeather.firstOrNull { it.type == type }

    fun defaultParamsFor(type: String): Map<String, Float> {
        val meta = metaFor(type) ?: return emptyMap()
        return meta.params.associate { it.key to it.defaultValue }
    }

    fun defaultSlot(type: String): SeasonalSlotConfig =
        SeasonalSlotConfig(type = type, params = defaultParamsFor(type))
}

@Immutable
@JsonClass(generateAdapter = true)
data class SeasonalSlotConfig(
    val type: String = SeasonalWeatherType.NONE,
    val params: Map<String, Float> = emptyMap(),
) {
    fun paramValue(key: String): Float {
        params[key]?.let { return it }
        return SeasonalWeatherCatalog.metaFor(type)
            ?.params
            ?.firstOrNull { it.key == key }
            ?.defaultValue
            ?: 1f
    }
}

object SeasonalAtmospherePreset {
    const val NONE = "none"
    const val CLEAR_DAY = "clear_day"
    const val CLOUDY_OVERCAST = "cloudy_overcast"
    const val OVERCAST_PRE_STORM = "overcast_pre_storm"
    const val FOG = "fog"
    const val RAIN = "rain"
    const val THUNDERSTORM = "thunderstorm"
    const val SNOW = "snow"
    const val DUSK_DAWN = "dusk_dawn"
    const val CLEAR_NIGHT = "clear_night"

    fun displayName(preset: String): String = when (preset) {
        CLEAR_DAY -> "Sunny"
        CLOUDY_OVERCAST -> "Cloudy"
        OVERCAST_PRE_STORM -> "Overcast (Pre-Storm)"
        FOG -> "Fog"
        RAIN -> "Rain"
        THUNDERSTORM -> "Storm"
        SNOW -> "Snow"
        DUSK_DAWN -> "Dusk/Dawn"
        CLEAR_NIGHT -> "Clear Night"
        else -> "Standard"
    }
}

@Immutable
@JsonClass(generateAdapter = true)
data class SeasonalWallpaperConfig(
    val backgroundPhotoPath: String? = null,
    val backgroundPhotoName: String? = null,
    val fitMode: String = WallpaperFitMode.COVER,
    val slot1: SeasonalSlotConfig = SeasonalWeatherCatalog.defaultSlot(SeasonalWeatherType.SNOW),
    val slot2: SeasonalSlotConfig = SeasonalWeatherCatalog.defaultSlot(SeasonalWeatherType.NONE),
    val loopDurationSec: Int = 5,
    val dynamicWeatherEnabled: Boolean = false,
    val atmospherePreset: String = SeasonalAtmospherePreset.NONE,
)

object SeasonalDynamicWeatherMapper {
    fun resolveAtmospherePreset(
        weatherCode: Int,
        isDay: Boolean,
        precipitationProbability: Int? = null,
        isTwilight: Boolean = false,
    ): String = when (weatherCode) {
        95, 96, 99 -> SeasonalAtmospherePreset.THUNDERSTORM
        71, 73, 75, 77, 85, 86 -> SeasonalAtmospherePreset.SNOW
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> SeasonalAtmospherePreset.RAIN
        45, 48 -> SeasonalAtmospherePreset.FOG
        2, 3 -> when {
            precipitationProbability != null && precipitationProbability >= 60 ->
                SeasonalAtmospherePreset.OVERCAST_PRE_STORM
            else -> SeasonalAtmospherePreset.CLOUDY_OVERCAST
        }
        else -> if (isDay) {
            SeasonalAtmospherePreset.CLEAR_DAY
        } else {
            SeasonalAtmospherePreset.CLEAR_NIGHT
        }
    }

    fun isDaytimeByClock(nowMs: Long = System.currentTimeMillis()): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        return hour in 6..18
    }

    fun isTwilightByClock(nowMs: Long = System.currentTimeMillis()): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val mins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return mins in (5 * 60 + 20)..(6 * 60 + 50) || mins in (17 * 60 + 20)..(19 * 60 + 10)
    }

    fun isDayFromWeatherOrClock(
        weatherState: WeatherState,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean {
        if (weatherState !is WeatherState.Loaded) return isDaytimeByClock(nowMs)
        val sunriseMins = parseClockMinutesFromIso(weatherState.sunriseTimeIso)
        val sunsetMins = parseClockMinutesFromIso(weatherState.sunsetTimeIso)
        if (sunriseMins != null && sunsetMins != null && sunsetMins > sunriseMins) {
            val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
            val currentMins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            return currentMins in sunriseMins until sunsetMins
        }
        return weatherState.isDay
    }

    fun isTwilightFromWeatherOrClock(
        weatherState: WeatherState,
        nowMs: Long = System.currentTimeMillis(),
        cachedSunriseMinutes: Int? = null,
        cachedSunsetMinutes: Int? = null,
        offsetMinutes: Int = TwilightScheduleResolver.DEFAULT_OFFSET_MINUTES,
    ): Boolean {
        val snapshot = TwilightScheduleResolver.resolveSnapshot(
            weatherState = weatherState,
            cachedSunriseMinutes = cachedSunriseMinutes,
            cachedSunsetMinutes = cachedSunsetMinutes,
            offsetMinutes = offsetMinutes,
            nowMs = nowMs,
        )
        return snapshot.isDawnActive || snapshot.isDuskActive
    }

    const val DEFAULT_SUNRISE_MINUTES = 6 * 60
    const val DEFAULT_SUNSET_MINUTES = 19 * 60
    const val EVENING_LEAD_MINUTES = 2 * 60

    fun extractSunMinutes(weatherState: WeatherState): Pair<Int, Int>? {
        if (weatherState !is WeatherState.Loaded) return null
        val sunriseMins = parseClockMinutesFromIso(weatherState.sunriseTimeIso) ?: return null
        val sunsetMins = parseClockMinutesFromIso(weatherState.sunsetTimeIso) ?: return null
        return if (sunsetMins > sunriseMins) sunriseMins to sunsetMins else null
    }

    fun resolveSunMinutes(
        weatherState: WeatherState = WeatherState.Loading,
        cachedSunriseMinutes: Int? = null,
        cachedSunsetMinutes: Int? = null,
    ): Pair<Int, Int> {
        extractSunMinutes(weatherState)?.let { return it }
        if (cachedSunriseMinutes != null &&
            cachedSunsetMinutes != null &&
            cachedSunsetMinutes > cachedSunriseMinutes
        ) {
            return cachedSunriseMinutes to cachedSunsetMinutes
        }
        return DEFAULT_SUNRISE_MINUTES to DEFAULT_SUNSET_MINUTES
    }

    fun resolveSolarWindow(
        sunriseMinutes: Int,
        sunsetMinutes: Int,
        nowMs: Long = System.currentTimeMillis(),
    ): SolarWindowInfo {
        val safeSunrise = sunriseMinutes.coerceIn(0, 23 * 60 + 58)
        val safeSunset = sunsetMinutes.coerceIn(safeSunrise + 1, 23 * 60 + 59)
        val eveningStart = (safeSunset - EVENING_LEAD_MINUTES).coerceAtLeast(safeSunrise + 1)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val currentMins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val todayEpochDay = WallpaperShuffleResolver.localEpochDay(nowMs)
        val (window, cycleDay) = when {
            currentMins in safeSunrise until eveningStart -> SolarWindow.DAYTIME to todayEpochDay
            currentMins >= eveningStart -> SolarWindow.EVENING_NIGHT to todayEpochDay
            else -> SolarWindow.EVENING_NIGHT to (todayEpochDay - 1L)
        }
        return SolarWindowInfo(
            window = window,
            windowKey = "$cycleDay:${window.name}",
            sunriseMinutes = safeSunrise,
            sunsetMinutes = safeSunset,
            eveningStartMinutes = eveningStart,
        )
    }

    fun resolveSolarWindowForState(
        weatherState: WeatherState = WeatherState.Loading,
        cachedSunriseMinutes: Int? = null,
        cachedSunsetMinutes: Int? = null,
        nowMs: Long = System.currentTimeMillis(),
    ): SolarWindowInfo {
        val (sunrise, sunset) = resolveSunMinutes(
            weatherState = weatherState,
            cachedSunriseMinutes = cachedSunriseMinutes,
            cachedSunsetMinutes = cachedSunsetMinutes,
        )
        return resolveSolarWindow(sunrise, sunset, nowMs)
    }

    fun parseClockMinutesFromIso(iso: String?): Int? {
        if (iso.isNullOrBlank()) return null
        val tIdx = iso.indexOf('T')
        if (tIdx < 0 || tIdx + 5 >= iso.length) return null
        val hm = iso.substring(tIdx + 1, tIdx + 6)
        val parts = hm.split(':')
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        return h * 60 + m
    }

    fun effectsForPreset(
        preset: String,
        isDrizzle: Boolean = false,
    ): Triple<String, SeasonalSlotConfig, SeasonalSlotConfig> {
        return when (preset) {
            SeasonalAtmospherePreset.CLEAR_DAY -> Triple(
                SeasonalAtmospherePreset.CLEAR_DAY,
                SeasonalWeatherCatalog.defaultSlot(SeasonalWeatherType.NONE),
                SeasonalWeatherCatalog.defaultSlot(SeasonalWeatherType.NONE),
            )

            SeasonalAtmospherePreset.DUSK_DAWN -> Triple(
                SeasonalAtmospherePreset.DUSK_DAWN,
                SeasonalWeatherCatalog.defaultSlot(SeasonalWeatherType.NONE),
                SeasonalWeatherCatalog.defaultSlot(SeasonalWeatherType.NONE),
            )

            SeasonalAtmospherePreset.CLOUDY_OVERCAST -> Triple(
                SeasonalAtmospherePreset.CLOUDY_OVERCAST,
                SeasonalSlotConfig(
                    type = SeasonalWeatherType.FOG,
                    params = mapOf(
                        "density" to 0.42f,
                        "speed" to 0.65f,
                        "height" to 0.72f,
                        "turbulence" to 0.9f,
                    ),
                ),
                SeasonalWeatherCatalog.defaultSlot(SeasonalWeatherType.NONE),
            )

            SeasonalAtmospherePreset.OVERCAST_PRE_STORM -> Triple(
                SeasonalAtmospherePreset.OVERCAST_PRE_STORM,
                SeasonalSlotConfig(
                    type = SeasonalWeatherType.FOG,
                    params = mapOf(
                        "density" to 0.68f,
                        "speed" to 0.95f,
                        "height" to 0.92f,
                        "turbulence" to 1.25f,
                    ),
                ),
                SeasonalWeatherCatalog.defaultSlot(SeasonalWeatherType.NONE),
            )

            SeasonalAtmospherePreset.FOG -> Triple(
                SeasonalAtmospherePreset.FOG,
                SeasonalSlotConfig(
                    type = SeasonalWeatherType.FOG,
                    params = mapOf(
                        "density" to 0.78f,
                        "speed" to 0.6875f,
                        "height" to 0.95f,
                        "turbulence" to 0.85f,
                    ),
                ),
                SeasonalWeatherCatalog.defaultSlot(SeasonalWeatherType.NONE),
            )

            SeasonalAtmospherePreset.RAIN -> Triple(
                SeasonalAtmospherePreset.RAIN,
                SeasonalSlotConfig(
                    type = SeasonalWeatherType.RAIN,
                    params = mapOf(
                        "density" to if (isDrizzle) 220f else 360f,
                        "speed" to if (isDrizzle) 1.15f else 1.38f,
                        "length" to if (isDrizzle) 20f else 28f,
                        "windAngle" to -10f,
                    ),
                ),
                SeasonalSlotConfig(
                    type = SeasonalWeatherType.FOG,
                    params = mapOf(
                        "density" to 0.42f,
                        "speed" to 0.8f,
                        "height" to 0.72f,
                        "turbulence" to 1.1f,
                    ),
                ),
            )

            SeasonalAtmospherePreset.THUNDERSTORM -> Triple(
                SeasonalAtmospherePreset.THUNDERSTORM,
                SeasonalSlotConfig(
                    type = SeasonalWeatherType.RAIN,
                    params = mapOf(
                        "density" to 520f,
                        "speed" to 1.7f,
                        "length" to 34f,
                        "windAngle" to -14f,
                    ),
                ),
                SeasonalSlotConfig(
                    type = SeasonalWeatherType.LIGHTNING,
                    params = mapOf(
                        "frequency" to 4f,
                        "brightness" to 0.9f,
                        "complexity" to 3f,
                        "skyGlow" to 0.55f,
                    ),
                ),
            )

            SeasonalAtmospherePreset.SNOW -> Triple(
                SeasonalAtmospherePreset.SNOW,
                SeasonalSlotConfig(
                    type = SeasonalWeatherType.SNOW,
                    params = mapOf(
                        "density" to 220f,
                        "speed" to 1.0f,
                        "size" to 1.15f,
                        "wind" to 0.5f,
                    ),
                ),
                SeasonalSlotConfig(
                    type = SeasonalWeatherType.FOG,
                    params = mapOf(
                        "density" to 0.36f,
                        "speed" to 0.6f,
                        "height" to 0.55f,
                        "turbulence" to 0.85f,
                    ),
                ),
            )

            else -> Triple(
                SeasonalAtmospherePreset.CLEAR_NIGHT,
                SeasonalWeatherCatalog.defaultSlot(SeasonalWeatherType.NONE),
                SeasonalWeatherCatalog.defaultSlot(SeasonalWeatherType.NONE),
            )
        }
    }

    fun mapWeatherToEffects(
        weatherCode: Int,
        isDay: Boolean,
        precipitationProbability: Int? = null,
        isTwilight: Boolean = false,
    ): Triple<String, SeasonalSlotConfig, SeasonalSlotConfig> {
        val preset = resolveAtmospherePreset(
            weatherCode = weatherCode,
            isDay = isDay,
            precipitationProbability = precipitationProbability,
            isTwilight = isTwilight,
        )
        val isDrizzle = preset == SeasonalAtmospherePreset.RAIN && weatherCode in 51..57
        return effectsForPreset(preset, isDrizzle = isDrizzle)
    }

    fun applyAtmospherePreset(
        config: SeasonalWallpaperConfig,
        preset: String,
        dynamicWeatherEnabled: Boolean = true,
    ): SeasonalWallpaperConfig {
        val (resolved, slot1, slot2) = effectsForPreset(preset)
        return config.copy(
            dynamicWeatherEnabled = dynamicWeatherEnabled,
            atmospherePreset = resolved,
            slot1 = slot1,
            slot2 = slot2,
        )
    }

    fun applyDynamicWeather(
        config: SeasonalWallpaperConfig,
        weatherCode: Int,
        isDay: Boolean,
        precipitationProbability: Int? = null,
        isTwilight: Boolean = false,
    ): SeasonalWallpaperConfig {
        val (preset, slot1, slot2) = mapWeatherToEffects(
            weatherCode = weatherCode,
            isDay = isDay,
            precipitationProbability = precipitationProbability,
            isTwilight = isTwilight,
        )
        return config.copy(
            dynamicWeatherEnabled = true,
            atmospherePreset = preset,
            slot1 = slot1,
            slot2 = slot2,
        )
    }

    fun applyDynamicWeatherFromState(
        config: SeasonalWallpaperConfig,
        weatherState: WeatherState,
        previewOverrideMode: String = DynamicPreviewWeatherMode.AUTO,
        nowMs: Long = System.currentTimeMillis(),
    ): SeasonalWallpaperConfig {
        val overridePreset = DynamicPreviewWeatherMode.toAtmospherePreset(previewOverrideMode)
        if (overridePreset != null) {
            return applyAtmospherePreset(config, overridePreset, dynamicWeatherEnabled = true)
        }
        val isTwilight = isTwilightFromWeatherOrClock(weatherState, nowMs)
        return if (weatherState is WeatherState.Loaded) {
            applyDynamicWeather(
                config = config,
                weatherCode = weatherState.weatherCode,
                isDay = isDayFromWeatherOrClock(weatherState, nowMs),
                precipitationProbability = weatherState.dailyForecasts.firstOrNull()?.precipitationProbabilityPercent,
                isTwilight = isTwilight,
            )
        } else {
            val fallbackPreset = if (isDaytimeByClock(nowMs)) {
                SeasonalAtmospherePreset.CLEAR_DAY
            } else {
                SeasonalAtmospherePreset.CLEAR_NIGHT
            }
            applyAtmospherePreset(config, fallbackPreset, dynamicWeatherEnabled = true)
        }
    }
}

@Immutable
data class TwilightWindowBounds(
    val sunriseMinutes: Int,
    val sunsetMinutes: Int,
    val offsetMinutes: Int,
    val dawnStartMinutes: Float,
    val dawnEndMinutes: Float,
    val duskStartMinutes: Float,
    val duskEndMinutes: Float,
)

@Immutable
data class TwilightWindowSnapshot(
    val sunriseMinutes: Int,
    val sunsetMinutes: Int,
    val offsetMinutes: Int,
    val dawnStartMinutes: Int,
    val dawnEndMinutes: Int,
    val duskStartMinutes: Int,
    val duskEndMinutes: Int,
    val isDawnActive: Boolean,
    val isDuskActive: Boolean,
    val isLiveSunTimes: Boolean,
)

@Immutable
data class TwilightWeights(
    val dawn: Float,
    val dusk: Float,
) {
    val total: Float get() = (dawn + dusk).coerceIn(0f, 1f)
}

/**
 * Single clock-driven authority for dawn and dusk twilight windows, offset filtering,
 * smooth fade weights, and live/fallback readout formatting.
 */
object TwilightScheduleResolver {
    const val DEFAULT_OFFSET_MINUTES = 0
    val ALLOWED_OFFSETS: List<Int> = listOf(0, 30, 60, 90, 120)
    const val BASE_DAWN_BEFORE_SUNRISE_MINS = 30f
    const val BASE_DAWN_AFTER_SUNRISE_MINS = 45f
    const val BASE_DUSK_BEFORE_SUNSET_MINS = 45f
    const val BASE_DUSK_AFTER_SUNSET_MINS = 30f
    private const val MINUTES_PER_DAY = 24 * 60

    fun sanitizeOffsetMinutes(offsetMinutes: Int): Int =
        if (offsetMinutes in ALLOWED_OFFSETS) offsetMinutes else DEFAULT_OFFSET_MINUTES

    fun offsetLabel(offsetMinutes: Int): String {
        val safe = sanitizeOffsetMinutes(offsetMinutes)
        return if (safe == 0) "Off" else "±${safe}m"
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val span = edge1 - edge0
        if (span <= 0.0001f) return if (x >= edge1) 1f else 0f
        val t = ((x - edge0) / span).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    fun computeWindowBounds(
        sunriseMinutes: Int,
        sunsetMinutes: Int,
        offsetMinutes: Int = DEFAULT_OFFSET_MINUTES,
    ): TwilightWindowBounds {
        val safeSunrise = sunriseMinutes.coerceIn(0, MINUTES_PER_DAY - 2)
        val safeSunset = sunsetMinutes.coerceIn(safeSunrise + 1, MINUTES_PER_DAY - 1)
        val sunriseF = safeSunrise.toFloat()
        val sunsetF = safeSunset.toFloat()
        val maxDayMin = (MINUTES_PER_DAY - 1).toFloat()
        val midpoint = (sunriseF + sunsetF) * 0.5f
        val safeOffset = sanitizeOffsetMinutes(offsetMinutes)
        val offsetF = safeOffset.toFloat()

        val dawnStart = (sunriseF - BASE_DAWN_BEFORE_SUNRISE_MINS - offsetF).coerceIn(0f, sunriseF)
        val dawnEnd = (sunriseF + BASE_DAWN_AFTER_SUNRISE_MINS + offsetF).coerceIn(sunriseF, midpoint)
        val duskStart = (sunsetF - BASE_DUSK_BEFORE_SUNSET_MINS - offsetF).coerceIn(maxOf(midpoint, dawnEnd), sunsetF)
        val duskEnd = (sunsetF + BASE_DUSK_AFTER_SUNSET_MINS + offsetF).coerceIn(sunsetF, maxDayMin)

        return TwilightWindowBounds(
            sunriseMinutes = safeSunrise,
            sunsetMinutes = safeSunset,
            offsetMinutes = safeOffset,
            dawnStartMinutes = dawnStart,
            dawnEndMinutes = dawnEnd,
            duskStartMinutes = duskStart,
            duskEndMinutes = duskEnd,
        )
    }

    fun computeWeights(
        currentMinutes: Float,
        sunriseMinutes: Int,
        sunsetMinutes: Int,
        offsetMinutes: Int = DEFAULT_OFFSET_MINUTES,
    ): TwilightWeights {
        val bounds = computeWindowBounds(
            sunriseMinutes = sunriseMinutes,
            sunsetMinutes = sunsetMinutes,
            offsetMinutes = offsetMinutes,
        )
        val sunrise = bounds.sunriseMinutes.toFloat()
        val sunset = bounds.sunsetMinutes.toFloat()

        return when {
            currentMinutes < bounds.dawnStartMinutes -> TwilightWeights(0f, 0f)
            currentMinutes < sunrise -> TwilightWeights(
                dawn = smoothstep(bounds.dawnStartMinutes, sunrise, currentMinutes),
                dusk = 0f,
            )
            currentMinutes < bounds.dawnEndMinutes -> TwilightWeights(
                dawn = 1f - smoothstep(sunrise, bounds.dawnEndMinutes, currentMinutes),
                dusk = 0f,
            )
            currentMinutes < bounds.duskStartMinutes -> TwilightWeights(0f, 0f)
            currentMinutes < sunset -> TwilightWeights(
                dawn = 0f,
                dusk = smoothstep(bounds.duskStartMinutes, sunset, currentMinutes),
            )
            currentMinutes < bounds.duskEndMinutes -> TwilightWeights(
                dawn = 0f,
                dusk = 1f - smoothstep(sunset, bounds.duskEndMinutes, currentMinutes),
            )
            else -> TwilightWeights(0f, 0f)
        }
    }

    fun currentClockMinutes(nowMs: Long = System.currentTimeMillis()): Float {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        return cal.get(Calendar.HOUR_OF_DAY) * 60f +
            cal.get(Calendar.MINUTE) +
            cal.get(Calendar.SECOND) / 60f
    }

    fun resolveSnapshot(
        weatherState: WeatherState = WeatherState.Loading,
        cachedSunriseMinutes: Int? = null,
        cachedSunsetMinutes: Int? = null,
        offsetMinutes: Int = DEFAULT_OFFSET_MINUTES,
        nowMs: Long = System.currentTimeMillis(),
    ): TwilightWindowSnapshot {
        val liveSun = SeasonalDynamicWeatherMapper.extractSunMinutes(weatherState)
        val isLiveSunTimes = liveSun != null
        val (sunrise, sunset) = liveSun ?: SeasonalDynamicWeatherMapper.resolveSunMinutes(
            weatherState = weatherState,
            cachedSunriseMinutes = cachedSunriseMinutes,
            cachedSunsetMinutes = cachedSunsetMinutes,
        )
        val bounds = computeWindowBounds(
            sunriseMinutes = sunrise,
            sunsetMinutes = sunset,
            offsetMinutes = offsetMinutes,
        )
        val nowMinutes = currentClockMinutes(nowMs)
        val isDawnActive = bounds.dawnEndMinutes > bounds.dawnStartMinutes &&
            nowMinutes >= bounds.dawnStartMinutes &&
            nowMinutes <= bounds.dawnEndMinutes
        val isDuskActive = bounds.duskEndMinutes > bounds.duskStartMinutes &&
            nowMinutes >= bounds.duskStartMinutes &&
            nowMinutes <= bounds.duskEndMinutes

        return TwilightWindowSnapshot(
            sunriseMinutes = bounds.sunriseMinutes,
            sunsetMinutes = bounds.sunsetMinutes,
            offsetMinutes = bounds.offsetMinutes,
            dawnStartMinutes = bounds.dawnStartMinutes.roundToInt().coerceIn(0, MINUTES_PER_DAY - 1),
            dawnEndMinutes = bounds.dawnEndMinutes.roundToInt().coerceIn(0, MINUTES_PER_DAY - 1),
            duskStartMinutes = bounds.duskStartMinutes.roundToInt().coerceIn(0, MINUTES_PER_DAY - 1),
            duskEndMinutes = bounds.duskEndMinutes.roundToInt().coerceIn(0, MINUTES_PER_DAY - 1),
            isDawnActive = isDawnActive,
            isDuskActive = isDuskActive,
            isLiveSunTimes = isLiveSunTimes,
        )
    }

    fun formatClockMinutes(
        minutesOfDay: Int,
        is24Hour: Boolean,
    ): String {
        val clamped = minutesOfDay.coerceIn(0, MINUTES_PER_DAY - 1)
        val h = clamped / 60
        val m = clamped % 60
        return if (is24Hour) {
            String.format(Locale.US, "%02d:%02d", h, m)
        } else {
            val amPm = if (h < 12) "AM" else "PM"
            val h12 = when {
                h == 0 -> 12
                h > 12 -> h - 12
                else -> h
            }
            String.format(Locale.US, "%d:%02d %s", h12, m, amPm)
        }
    }
}

enum class SolarWindow {
    DAYTIME,
    EVENING_NIGHT,
}

@Immutable
data class SolarWindowInfo(
    val window: SolarWindow,
    val windowKey: String,
    val sunriseMinutes: Int,
    val sunsetMinutes: Int,
    val eveningStartMinutes: Int,
)

@Immutable
@JsonClass(generateAdapter = true)
data class WallpaperHubState(
    val sourceKind: String = WallpaperSourceKind.SYSTEM,
    val photoPoolPaths: List<String> = emptyList(),
    val photoPoolNames: List<String> = emptyList(),
    val photoBrightnessScores: Map<String, Float> = emptyMap(),
    val activePhotoIndex: Int = 0,
    val isPhotoPinned: Boolean = false,
    val lastSolarWindowKey: String? = null,
    val cachedSunriseMinutes: Int? = null,
    val cachedSunsetMinutes: Int? = null,
    val previewWeatherMode: String = DynamicPreviewWeatherMode.AUTO,
    val activeVideoPath: String? = null,
    val activeVideoName: String? = null,
    val videoPoolPaths: List<String> = emptyList(),
    val videoPoolNames: List<String> = emptyList(),
    val videoBrightnessScores: Map<String, Float> = emptyMap(),
    val activeVideoIndex: Int = 0,
    val isVideoPinned: Boolean = false,
    val dayNightSplitPercent: Int = WallpaperShuffleResolver.DEFAULT_DAY_SPLIT_PERCENT,
    val twilightOffsetMinutes: Int = TwilightScheduleResolver.DEFAULT_OFFSET_MINUTES,
) {
    val isPhotoSolarShuffle: Boolean
        get() = photoPoolPaths.size > 1 && !isPhotoPinned

    val isVideoSolarShuffle: Boolean
        get() = effectiveVideoPaths().size > 1 && !isVideoPinned

    val isActiveSolarShuffle: Boolean
        get() = when (sourceKind) {
            WallpaperSourceKind.UPLOADED_PHOTOS -> isPhotoSolarShuffle
            WallpaperSourceKind.VIDEO -> isVideoSolarShuffle
            else -> false
        }

    val isMultiPhotoShuffling: Boolean
        get() = sourceKind == WallpaperSourceKind.UPLOADED_PHOTOS && isPhotoSolarShuffle

    fun withSunTimesFromWeather(weatherState: WeatherState): WallpaperHubState {
        val (sunrise, sunset) = SeasonalDynamicWeatherMapper.extractSunMinutes(weatherState) ?: return this
        return if (cachedSunriseMinutes == sunrise && cachedSunsetMinutes == sunset) {
            this
        } else {
            copy(
                cachedSunriseMinutes = sunrise,
                cachedSunsetMinutes = sunset,
            )
        }
    }

    fun sanitized(): WallpaperHubState {
        val safeSource = if (sourceKind in WallpaperSourceKind.allSources) {
            sourceKind
        } else {
            WallpaperSourceKind.SYSTEM
        }
        val safeOffset = TwilightScheduleResolver.sanitizeOffsetMinutes(twilightOffsetMinutes)
        return if (safeSource == sourceKind && safeOffset == twilightOffsetMinutes) {
            this
        } else {
            copy(
                sourceKind = safeSource,
                twilightOffsetMinutes = safeOffset,
            )
        }
    }

    fun activePhotoPath(): String? {
        if (photoPoolPaths.isEmpty()) return null
        val idx = ((activePhotoIndex % photoPoolPaths.size) + photoPoolPaths.size) % photoPoolPaths.size
        return photoPoolPaths[idx]
    }

    fun activePhotoName(): String? {
        if (photoPoolPaths.isEmpty()) return null
        val idx = ((activePhotoIndex % photoPoolPaths.size) + photoPoolPaths.size) % photoPoolPaths.size
        return photoPoolNames.getOrNull(idx)?.takeIf { it.isNotBlank() }
            ?: photoPoolPaths[idx].substringAfterLast('/').ifBlank { "Uploaded Photo" }
    }

    fun effectiveVideoPaths(): List<String> =
        if (videoPoolPaths.isNotEmpty()) {
            videoPoolPaths
        } else {
            listOfNotNull(activeVideoPath?.takeIf { it.isNotBlank() })
        }

    fun effectiveVideoNames(): List<String> {
        val paths = effectiveVideoPaths()
        if (paths.isEmpty()) return emptyList()
        if (videoPoolPaths.isNotEmpty()) {
            return paths.mapIndexed { idx, path ->
                videoPoolNames.getOrNull(idx)?.takeIf { it.isNotBlank() }
                    ?: path.substringAfterLast('/').ifBlank { "Video ${idx + 1}" }
            }
        }
        return listOf(activeVideoName?.takeIf { it.isNotBlank() } ?: "Uploaded Video")
    }

    fun activeVideoPoolPath(): String? {
        val paths = effectiveVideoPaths()
        if (paths.isEmpty()) return null
        val idx = ((activeVideoIndex % paths.size) + paths.size) % paths.size
        return paths[idx]
    }

    fun activeVideoPoolName(): String? {
        val names = effectiveVideoNames()
        if (names.isEmpty()) return null
        val idx = ((activeVideoIndex % names.size) + names.size) % names.size
        return names[idx]
    }

    fun activeImagePath(): String? = activePhotoPath()

    fun activeSourceSummary(): String = when (sourceKind) {
        WallpaperSourceKind.UPLOADED_PHOTOS -> {
            val count = photoPoolPaths.size
            if (count > 1) {
                val pos = ((activePhotoIndex % count) + count) % count + 1
                "$count photos • Photo $pos"
            } else {
                activePhotoName() ?: "Uploaded Photo"
            }
        }
        WallpaperSourceKind.VIDEO -> {
            val paths = effectiveVideoPaths()
            if (paths.size > 1) {
                val pos = ((activeVideoIndex % paths.size) + paths.size) % paths.size + 1
                "${paths.size} videos • Video $pos"
            } else {
                activeVideoPoolName() ?: "Uploaded Video"
            }
        }
        else -> "Dark Gradient"
    }
}

object WallpaperShuffleResolver {
    const val DEFAULT_BRIGHTNESS_SCORE = 0.5f
    const val MIN_DAY_SPLIT_PERCENT = 50
    const val MAX_DAY_SPLIT_PERCENT = 85
    const val DEFAULT_DAY_SPLIT_PERCENT = 70

    fun clampDaySplitPercent(daySplitPercent: Int): Int =
        daySplitPercent.coerceIn(MIN_DAY_SPLIT_PERCENT, MAX_DAY_SPLIT_PERCENT)

    /**
     * Computes `(dayCount, nightCount)` for a collection of size [totalCount] using
     * [daySplitPercent] (clamped to 50%..85%), ensuring at least 1 item in the night pool
     * whenever the collection has 2 or more items.
     */
    fun computePoolCounts(
        totalCount: Int,
        daySplitPercent: Int = DEFAULT_DAY_SPLIT_PERCENT,
    ): Pair<Int, Int> {
        if (totalCount <= 0) return 0 to 0
        if (totalCount == 1) return 1 to 0
        val clampedPercent = clampDaySplitPercent(daySplitPercent)
        val rawDayCount = (totalCount * (clampedPercent / 100f)).roundToInt()
        val dayCount = rawDayCount.coerceIn(1, totalCount - 1)
        val nightCount = totalCount - dayCount
        return dayCount to nightCount
    }

    fun localEpochDay(nowMs: Long = System.currentTimeMillis()): Long {
        val tz = TimeZone.getDefault()
        val offsetMs = tz.getOffset(nowMs).toLong()
        return (nowMs + offsetMs) / 86_400_000L
    }

    data class DayNightPartition(
        val dayIndices: List<Int>,
        val nightIndices: List<Int>,
    )

    /**
     * Partitions [paths] into Day (brightest to darkest) and Night (brightest to darkest,
     * immediately below the Day/Night boundary) index lists using the exact Solar Shuffle
     * brightness-sorting and [daySplitPercent] split rules.
     */
    fun partitionByBrightness(
        paths: List<String>,
        brightnessScores: Map<String, Float>,
        daySplitPercent: Int = DEFAULT_DAY_SPLIT_PERCENT,
    ): DayNightPartition {
        val count = paths.size
        if (count == 0) return DayNightPartition(emptyList(), emptyList())
        if (count == 1) return DayNightPartition(dayIndices = listOf(0), nightIndices = emptyList())
        val sortedAsc = paths.indices.sortedWith(
            compareBy<Int>(
                { brightnessScores[paths[it]] ?: DEFAULT_BRIGHTNESS_SCORE },
                { it },
            ),
        )
        val (dayCount, nightCount) = computePoolCounts(count, daySplitPercent)
        return DayNightPartition(
            dayIndices = sortedAsc.takeLast(dayCount).asReversed(),
            nightIndices = sortedAsc.take(nightCount).asReversed(),
        )
    }

    /**
     * Sorts [paths] by cached luminance score and returns the indices belonging to the active
     * [window]:
     * - [SolarWindow.DAYTIME]: top brightest items according to [daySplitPercent].
     * - [SolarWindow.EVENING_NIGHT]: remaining darkest items (at least 1 when collection has 2+ items).
     * - Single-item collections use index 0 for both windows.
     */
    fun candidateIndicesForWindow(
        paths: List<String>,
        brightnessScores: Map<String, Float>,
        window: SolarWindow,
        daySplitPercent: Int = DEFAULT_DAY_SPLIT_PERCENT,
    ): List<Int> {
        val count = paths.size
        if (count == 0) return emptyList()
        if (count == 1) return listOf(0)
        val partition = partitionByBrightness(
            paths = paths,
            brightnessScores = brightnessScores,
            daySplitPercent = daySplitPercent,
        )
        return when (window) {
            SolarWindow.DAYTIME -> partition.dayIndices.asReversed()
            SolarWindow.EVENING_NIGHT -> partition.nightIndices.asReversed()
        }
    }

    fun pickInitialIndexForCurrentWindow(
        paths: List<String>,
        brightnessScores: Map<String, Float>,
        weatherState: WeatherState = WeatherState.Loading,
        cachedSunriseMinutes: Int? = null,
        cachedSunsetMinutes: Int? = null,
        nowMs: Long = System.currentTimeMillis(),
        daySplitPercent: Int = DEFAULT_DAY_SPLIT_PERCENT,
    ): Pair<Int, SolarWindowInfo> {
        val windowInfo = SeasonalDynamicWeatherMapper.resolveSolarWindowForState(
            weatherState = weatherState,
            cachedSunriseMinutes = cachedSunriseMinutes,
            cachedSunsetMinutes = cachedSunsetMinutes,
            nowMs = nowMs,
        )
        val candidates = candidateIndicesForWindow(
            paths = paths,
            brightnessScores = brightnessScores,
            window = windowInfo.window,
            daySplitPercent = daySplitPercent,
        )
        val picked = if (candidates.isEmpty()) {
            0
        } else {
            candidates[kotlin.random.Random.nextInt(candidates.size)]
        }
        return picked to windowInfo
    }

    /**
     * Triggers an automatic Brightness-Based Solar Shuffle when the active time-of-day window
     * transitions at Sunrise or 2 hours before Sunset while Solar Shuffle is active.
     */
    fun rotateIfSolarWindowChanged(
        state: WallpaperHubState,
        weatherState: WeatherState = WeatherState.Loading,
        nowMs: Long = System.currentTimeMillis(),
    ): WallpaperHubState {
        val synced = state.withSunTimesFromWeather(weatherState)
        val windowInfo = SeasonalDynamicWeatherMapper.resolveSolarWindowForState(
            weatherState = weatherState,
            cachedSunriseMinutes = synced.cachedSunriseMinutes,
            cachedSunsetMinutes = synced.cachedSunsetMinutes,
            nowMs = nowMs,
        )
        if (synced.lastSolarWindowKey == windowInfo.windowKey) {
            return synced
        }

        return when (synced.sourceKind) {
            WallpaperSourceKind.UPLOADED_PHOTOS -> {
                val paths = synced.photoPoolPaths
                if (paths.isEmpty() || synced.isPhotoPinned) {
                    synced.copy(lastSolarWindowKey = windowInfo.windowKey)
                } else if (paths.size == 1) {
                    synced.copy(
                        activePhotoIndex = 0,
                        lastSolarWindowKey = windowInfo.windowKey,
                    )
                } else {
                    val candidates = candidateIndicesForWindow(
                        paths = paths,
                        brightnessScores = synced.photoBrightnessScores,
                        window = windowInfo.window,
                        daySplitPercent = synced.dayNightSplitPercent,
                    )
                    val currentIdx = ((synced.activePhotoIndex % paths.size) + paths.size) % paths.size
                    if (synced.lastSolarWindowKey == null && currentIdx in candidates) {
                        synced.copy(
                            activePhotoIndex = currentIdx,
                            lastSolarWindowKey = windowInfo.windowKey,
                        )
                    } else {
                        val nextIdx = pickDifferentFromCandidates(candidates, currentIdx)
                        synced.copy(
                            activePhotoIndex = nextIdx,
                            lastSolarWindowKey = windowInfo.windowKey,
                        )
                    }
                }
            }

            WallpaperSourceKind.VIDEO -> {
                val videoPaths = synced.effectiveVideoPaths()
                val videoNames = synced.effectiveVideoNames()
                if (videoPaths.isEmpty() || synced.isVideoPinned) {
                    synced.copy(lastSolarWindowKey = windowInfo.windowKey)
                } else if (videoPaths.size == 1) {
                    synced.copy(
                        videoPoolPaths = videoPaths,
                        videoPoolNames = videoNames,
                        activeVideoIndex = 0,
                        activeVideoPath = videoPaths[0],
                        activeVideoName = videoNames.getOrNull(0),
                        lastSolarWindowKey = windowInfo.windowKey,
                    )
                } else {
                    val candidates = candidateIndicesForWindow(
                        paths = videoPaths,
                        brightnessScores = synced.videoBrightnessScores,
                        window = windowInfo.window,
                        daySplitPercent = synced.dayNightSplitPercent,
                    )
                    val currentIdx = ((synced.activeVideoIndex % videoPaths.size) + videoPaths.size) % videoPaths.size
                    val nextIdx = if (synced.lastSolarWindowKey == null && currentIdx in candidates) {
                        currentIdx
                    } else {
                        pickDifferentFromCandidates(candidates, currentIdx)
                    }
                    synced.copy(
                        videoPoolPaths = videoPaths,
                        videoPoolNames = videoNames,
                        activeVideoIndex = nextIdx,
                        activeVideoPath = videoPaths[nextIdx],
                        activeVideoName = videoNames.getOrNull(nextIdx),
                        lastSolarWindowKey = windowInfo.windowKey,
                    )
                }
            }

            else -> synced.copy(lastSolarWindowKey = windowInfo.windowKey)
        }
    }

    /**
     * Manual Shuffle for Photos: picks a different item from the current active time-of-day
     * brightness pool using the configured Day/Night split percentage.
     */
    fun shufflePhotos(
        state: WallpaperHubState,
        weatherState: WeatherState = WeatherState.Loading,
        nowMs: Long = System.currentTimeMillis(),
    ): WallpaperHubState {
        val synced = state.withSunTimesFromWeather(weatherState)
        val count = synced.photoPoolPaths.size
        if (count == 0) return synced
        val windowInfo = SeasonalDynamicWeatherMapper.resolveSolarWindowForState(
            weatherState = weatherState,
            cachedSunriseMinutes = synced.cachedSunriseMinutes,
            cachedSunsetMinutes = synced.cachedSunsetMinutes,
            nowMs = nowMs,
        )
        val candidates = candidateIndicesForWindow(
            paths = synced.photoPoolPaths,
            brightnessScores = synced.photoBrightnessScores,
            window = windowInfo.window,
            daySplitPercent = synced.dayNightSplitPercent,
        )
        val currentIdx = ((synced.activePhotoIndex % count) + count) % count
        val nextIdx = pickDifferentFromCandidates(candidates, currentIdx)
        return synced.copy(
            sourceKind = WallpaperSourceKind.UPLOADED_PHOTOS,
            activePhotoIndex = nextIdx,
            isPhotoPinned = count <= 1,
            lastSolarWindowKey = windowInfo.windowKey,
        )
    }

    /**
     * Manual Shuffle for Videos: picks a different item from the current active time-of-day
     * brightness pool using the configured Day/Night split percentage.
     */
    fun shuffleVideos(
        state: WallpaperHubState,
        weatherState: WeatherState = WeatherState.Loading,
        nowMs: Long = System.currentTimeMillis(),
    ): WallpaperHubState {
        val synced = state.withSunTimesFromWeather(weatherState)
        val videoPaths = synced.effectiveVideoPaths()
        val videoNames = synced.effectiveVideoNames()
        val count = videoPaths.size
        if (count == 0) return synced
        val windowInfo = SeasonalDynamicWeatherMapper.resolveSolarWindowForState(
            weatherState = weatherState,
            cachedSunriseMinutes = synced.cachedSunriseMinutes,
            cachedSunsetMinutes = synced.cachedSunsetMinutes,
            nowMs = nowMs,
        )
        val candidates = candidateIndicesForWindow(
            paths = videoPaths,
            brightnessScores = synced.videoBrightnessScores,
            window = windowInfo.window,
            daySplitPercent = synced.dayNightSplitPercent,
        )
        val currentIdx = ((synced.activeVideoIndex % count) + count) % count
        val nextIdx = pickDifferentFromCandidates(candidates, currentIdx)
        return synced.copy(
            sourceKind = WallpaperSourceKind.VIDEO,
            videoPoolPaths = videoPaths,
            videoPoolNames = videoNames,
            activeVideoIndex = nextIdx,
            activeVideoPath = videoPaths[nextIdx],
            activeVideoName = videoNames.getOrNull(nextIdx),
            isVideoPinned = count <= 1,
            lastSolarWindowKey = windowInfo.windowKey,
        )
    }

    fun advanceNext(
        state: WallpaperHubState,
        weatherState: WeatherState = WeatherState.Loading,
        nowMs: Long = System.currentTimeMillis(),
    ): WallpaperHubState = when (state.sourceKind) {
        WallpaperSourceKind.UPLOADED_PHOTOS -> shufflePhotos(state, weatherState, nowMs)
        WallpaperSourceKind.VIDEO -> shuffleVideos(state, weatherState, nowMs)
        else -> state.sanitized()
    }

    private fun pickDifferentFromCandidates(candidates: List<Int>, currentIndex: Int): Int {
        if (candidates.isEmpty()) return currentIndex.coerceAtLeast(0)
        if (candidates.size == 1) return candidates.first()
        val different = candidates.filter { it != currentIndex }
        if (different.isEmpty()) return candidates.first()
        return different[kotlin.random.Random.nextInt(different.size)]
    }
}

@Immutable
@JsonClass(generateAdapter = true)
data class WallpaperSlotSpec(
    val kind: String = WallpaperKind.SYSTEM,
    val mediaPath: String? = null,
    val displayName: String? = null,
    val fitMode: String = WallpaperFitMode.COVER,
    val seasonalConfig: SeasonalWallpaperConfig? = null,
    val updatedAtMs: Long = 0L,
    val tracksHubSource: Boolean = false,
    val brightnessScore: Float? = null,
)

@Immutable
@JsonClass(generateAdapter = true)
data class DualWallpaperConfig(
    val home: WallpaperSlotSpec = WallpaperSlotSpec(),
    val lock: WallpaperSlotSpec = WallpaperSlotSpec(),
    val hubState: WallpaperHubState = WallpaperHubState(),
)

@Immutable
data class PendingWallpaperDraft(
    val kind: String,
    val mediaPath: String? = null,
    val displayName: String = "",
    val fitMode: String = WallpaperFitMode.COVER,
    val sourceDimensions: String? = null,
    val formattedDimensions: String? = null,
    val durationLabel: String? = null,
    val seasonalConfig: SeasonalWallpaperConfig? = null,
    val encodedVideoAvailable: Boolean = true,
    val tracksHubSource: Boolean = false,
    val brightnessScore: Float? = null,
)

