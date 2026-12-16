package com.example.model

import androidx.compose.runtime.Immutable
import com.squareup.moshi.JsonClass
import java.util.Locale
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

    val allKinds = setOf(SYSTEM, PHOTO, VIDEO, SEASONAL_VIDEO)
}

object WallpaperFitMode {
    const val COVER = "cover"
    const val CONTAIN = "contain"

    val allModes = setOf(COVER, CONTAIN)
}

object SeasonalWeatherType {
    const val NONE = "none"
    const val SNOW = "snow"
    const val RAIN = "rain"
    const val LIGHTNING = "lightning"
    const val LEAVES = "leaves"
    const val FOG = "fog"

    val primaryChoices = listOf(SNOW, RAIN, LIGHTNING, LEAVES, FOG)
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
                    defaultValue = 0.8f,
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
    const val RAIN = "rain"
    const val THUNDERSTORM = "thunderstorm"
    const val SNOW = "snow"
    const val CLEAR_NIGHT = "clear_night"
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
    fun resolveAtmospherePreset(weatherCode: Int, isDay: Boolean): String = when (weatherCode) {
        95, 96, 99 -> SeasonalAtmospherePreset.THUNDERSTORM
        71, 73, 75, 77, 85, 86 -> SeasonalAtmospherePreset.SNOW
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> SeasonalAtmospherePreset.RAIN
        2, 3, 45, 48 -> SeasonalAtmospherePreset.CLOUDY_OVERCAST
        else -> if (isDay) SeasonalAtmospherePreset.CLEAR_DAY else SeasonalAtmospherePreset.CLEAR_NIGHT
    }

    fun mapWeatherToEffects(
        weatherCode: Int,
        isDay: Boolean,
    ): Triple<String, SeasonalSlotConfig, SeasonalSlotConfig> {
        return when (resolveAtmospherePreset(weatherCode, isDay)) {
            SeasonalAtmospherePreset.CLEAR_DAY -> Triple(
                SeasonalAtmospherePreset.CLEAR_DAY,
                SeasonalWeatherCatalog.defaultSlot(SeasonalWeatherType.NONE),
                SeasonalWeatherCatalog.defaultSlot(SeasonalWeatherType.NONE),
            )

            SeasonalAtmospherePreset.CLOUDY_OVERCAST -> Triple(
                SeasonalAtmospherePreset.CLOUDY_OVERCAST,
                SeasonalSlotConfig(
                    type = SeasonalWeatherType.FOG,
                    params = mapOf(
                        "density" to 0.58f,
                        "speed" to 0.65f,
                        "height" to 0.85f,
                        "turbulence" to 1.0f,
                    ),
                ),
                SeasonalWeatherCatalog.defaultSlot(SeasonalWeatherType.NONE),
            )

            SeasonalAtmospherePreset.RAIN -> {
                val isDrizzle = weatherCode in 51..57
                Triple(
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
            }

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

    fun applyDynamicWeather(
        config: SeasonalWallpaperConfig,
        weatherCode: Int,
        isDay: Boolean,
    ): SeasonalWallpaperConfig {
        val (preset, slot1, slot2) = mapWeatherToEffects(weatherCode, isDay)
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
    ): SeasonalWallpaperConfig {
        return if (weatherState is WeatherState.Loaded) {
            applyDynamicWeather(config, weatherState.weatherCode, weatherState.isDay)
        } else {
            config.copy(dynamicWeatherEnabled = true)
        }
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
)

@Immutable
@JsonClass(generateAdapter = true)
data class DualWallpaperConfig(
    val home: WallpaperSlotSpec = WallpaperSlotSpec(),
    val lock: WallpaperSlotSpec = WallpaperSlotSpec(),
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
)
