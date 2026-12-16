package com.example.model

import androidx.compose.runtime.Immutable
import com.example.R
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

    val allKinds = setOf(SYSTEM, PHOTO, VIDEO, SEASONAL_VIDEO)
}

object WallpaperSourceKind {
    const val SYSTEM = "system"
    const val UPLOADED_PHOTOS = "uploaded_photos"
    const val VIDEO = "video"
    const val BUILT_IN_LANDSCAPES = "built_in_landscapes"

    val allSources = setOf(SYSTEM, UPLOADED_PHOTOS, VIDEO, BUILT_IN_LANDSCAPES)
}

@Immutable
data class BuiltInLandscapeItem(
    val id: String,
    val title: String,
    val drawableResId: Int,
)

object BuiltInLandscapeCatalog {
    val items: List<BuiltInLandscapeItem> = listOf(
        BuiltInLandscapeItem(
            id = "alpine_lake",
            title = "Alpine Lake",
            drawableResId = R.drawable.img_landscape_alpine_lake_1797451418428,
        ),
        BuiltInLandscapeItem(
            id = "misty_fjord",
            title = "Misty Fjord",
            drawableResId = R.drawable.img_landscape_misty_fjord_1797451419459,
        ),
        BuiltInLandscapeItem(
            id = "pine_ridge",
            title = "Evergreen Ridge",
            drawableResId = R.drawable.img_landscape_pine_ridge_1797451417462,
        ),
        BuiltInLandscapeItem(
            id = "golden_coast",
            title = "Quiet Cove",
            drawableResId = R.drawable.img_landscape_golden_coast_1797451418843,
        ),
        BuiltInLandscapeItem(
            id = "snow_peaks",
            title = "Frozen Peaks",
            drawableResId = R.drawable.img_landscape_snow_peaks_1797451418681,
        ),
    )

    fun itemAt(index: Int): BuiltInLandscapeItem {
        if (items.isEmpty()) return error("BuiltInLandscapeCatalog cannot be empty")
        val safeIdx = ((index % items.size) + items.size) % items.size
        return items[safeIdx]
    }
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
    const val RAIN = "rain"
    const val STORM = "storm"
    const val NIGHT = "night"

    val cycleOrder = listOf(AUTO, SUNNY, CLOUDY, RAIN, STORM, NIGHT)

    fun next(current: String): String {
        val idx = cycleOrder.indexOf(current)
        return if (idx < 0) SUNNY else cycleOrder[(idx + 1) % cycleOrder.size]
    }

    fun label(mode: String): String = when (mode) {
        SUNNY -> "Sunny"
        CLOUDY -> "Cloudy"
        RAIN -> "Rain"
        STORM -> "Storm"
        NIGHT -> "Night"
        else -> "Auto"
    }

    fun toAtmospherePreset(mode: String): String? = when (mode) {
        SUNNY -> SeasonalAtmospherePreset.CLEAR_DAY
        CLOUDY -> SeasonalAtmospherePreset.CLOUDY_OVERCAST
        RAIN -> SeasonalAtmospherePreset.RAIN
        STORM -> SeasonalAtmospherePreset.THUNDERSTORM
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

    fun displayName(preset: String): String = when (preset) {
        CLEAR_DAY -> "Clear / Sunny"
        CLOUDY_OVERCAST -> "Cloudy / Overcast"
        RAIN -> "Rain"
        THUNDERSTORM -> "Thunderstorm"
        SNOW -> "Snow"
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
    fun resolveAtmospherePreset(weatherCode: Int, isDay: Boolean): String = when (weatherCode) {
        95, 96, 99 -> SeasonalAtmospherePreset.THUNDERSTORM
        71, 73, 75, 77, 85, 86 -> SeasonalAtmospherePreset.SNOW
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> SeasonalAtmospherePreset.RAIN
        2, 3, 45, 48 -> SeasonalAtmospherePreset.CLOUDY_OVERCAST
        else -> if (isDay) SeasonalAtmospherePreset.CLEAR_DAY else SeasonalAtmospherePreset.CLEAR_NIGHT
    }

    fun isDaytimeByClock(nowMs: Long = System.currentTimeMillis()): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        return hour in 6..18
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

    private fun parseClockMinutesFromIso(iso: String?): Int? {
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
    ): Triple<String, SeasonalSlotConfig, SeasonalSlotConfig> {
        val preset = resolveAtmospherePreset(weatherCode, isDay)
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
        previewOverrideMode: String = DynamicPreviewWeatherMode.AUTO,
        nowMs: Long = System.currentTimeMillis(),
    ): SeasonalWallpaperConfig {
        val overridePreset = DynamicPreviewWeatherMode.toAtmospherePreset(previewOverrideMode)
        if (overridePreset != null) {
            return applyAtmospherePreset(config, overridePreset, dynamicWeatherEnabled = true)
        }
        return if (weatherState is WeatherState.Loaded) {
            applyDynamicWeather(
                config = config,
                weatherCode = weatherState.weatherCode,
                isDay = isDayFromWeatherOrClock(weatherState, nowMs),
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
@JsonClass(generateAdapter = true)
data class WallpaperHubState(
    val sourceKind: String = WallpaperSourceKind.SYSTEM,
    val photoPoolPaths: List<String> = emptyList(),
    val photoPoolNames: List<String> = emptyList(),
    val activePhotoIndex: Int = 0,
    val activeLandscapeIndex: Int = 0,
    val lastShuffleEpochDay: Long = 0L,
    val makeDynamicEnabled: Boolean = false,
    val previewWeatherMode: String = DynamicPreviewWeatherMode.AUTO,
    val activeVideoPath: String? = null,
    val activeVideoName: String? = null,
) {
    val isMultiPhotoShuffling: Boolean
        get() = sourceKind == WallpaperSourceKind.UPLOADED_PHOTOS && photoPoolPaths.size > 1

    fun activeLandscape(): BuiltInLandscapeItem =
        BuiltInLandscapeCatalog.itemAt(activeLandscapeIndex)

    fun activePhotoPath(): String? {
        if (photoPoolPaths.isEmpty()) return null
        val idx = ((activePhotoIndex % photoPoolPaths.size) + photoPoolPaths.size) % photoPoolPaths.size
        return photoPoolPaths[idx]
    }

    fun activePhotoName(): String? {
        if (photoPoolNames.isEmpty()) return null
        val idx = ((activePhotoIndex % photoPoolNames.size) + photoPoolNames.size) % photoPoolNames.size
        return photoPoolNames[idx]
    }

    fun activeImagePath(landscapePathProvider: (BuiltInLandscapeItem) -> String?): String? =
        when (sourceKind) {
            WallpaperSourceKind.BUILT_IN_LANDSCAPES -> landscapePathProvider(activeLandscape())
            WallpaperSourceKind.UPLOADED_PHOTOS -> activePhotoPath()
            else -> activePhotoPath()
        }

    fun activeSourceSummary(): String = when (sourceKind) {
        WallpaperSourceKind.BUILT_IN_LANDSCAPES -> {
            val item = activeLandscape()
            val pos = ((activeLandscapeIndex % BuiltInLandscapeCatalog.items.size) + BuiltInLandscapeCatalog.items.size) %
                BuiltInLandscapeCatalog.items.size + 1
            "${item.title} ($pos/${BuiltInLandscapeCatalog.items.size})"
        }
        WallpaperSourceKind.UPLOADED_PHOTOS -> {
            val count = photoPoolPaths.size
            if (count > 1) {
                val pos = ((activePhotoIndex % count) + count) % count + 1
                "$count photos • Photo $pos"
            } else {
                activePhotoName() ?: "Uploaded Photo"
            }
        }
        WallpaperSourceKind.VIDEO -> activeVideoName ?: "Uploaded Video"
        else -> "Default Scene"
    }
}

object WallpaperShuffleResolver {
    fun localEpochDay(nowMs: Long = System.currentTimeMillis()): Long {
        val tz = TimeZone.getDefault()
        val offsetMs = tz.getOffset(nowMs).toLong()
        return (nowMs + offsetMs) / 86_400_000L
    }

    fun rotateIfNewDay(
        state: WallpaperHubState,
        nowMs: Long = System.currentTimeMillis(),
    ): WallpaperHubState {
        val today = localEpochDay(nowMs)
        if (state.lastShuffleEpochDay <= 0L) {
            return state.copy(lastShuffleEpochDay = today)
        }
        if (today <= state.lastShuffleEpochDay) {
            return state
        }
        return when (state.sourceKind) {
            WallpaperSourceKind.UPLOADED_PHOTOS -> if (state.photoPoolPaths.size > 1) {
                state.copy(
                    activePhotoIndex = (state.activePhotoIndex + 1) % state.photoPoolPaths.size,
                    lastShuffleEpochDay = today,
                )
            } else {
                state.copy(lastShuffleEpochDay = today)
            }
            WallpaperSourceKind.BUILT_IN_LANDSCAPES -> {
                val count = BuiltInLandscapeCatalog.items.size.coerceAtLeast(1)
                state.copy(
                    activeLandscapeIndex = (state.activeLandscapeIndex + 1) % count,
                    lastShuffleEpochDay = today,
                )
            }
            else -> state.copy(lastShuffleEpochDay = today)
        }
    }

    fun advanceNext(
        state: WallpaperHubState,
        nowMs: Long = System.currentTimeMillis(),
    ): WallpaperHubState {
        val today = localEpochDay(nowMs)
        return when (state.sourceKind) {
            WallpaperSourceKind.UPLOADED_PHOTOS -> if (state.photoPoolPaths.size > 1) {
                state.copy(
                    activePhotoIndex = (state.activePhotoIndex + 1) % state.photoPoolPaths.size,
                    lastShuffleEpochDay = today,
                )
            } else {
                state.copy(lastShuffleEpochDay = today)
            }
            WallpaperSourceKind.BUILT_IN_LANDSCAPES -> {
                val count = BuiltInLandscapeCatalog.items.size.coerceAtLeast(1)
                state.copy(
                    activeLandscapeIndex = (state.activeLandscapeIndex + 1) % count,
                    lastShuffleEpochDay = today,
                )
            }
            else -> state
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
    val tracksHubSource: Boolean = false,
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
)

