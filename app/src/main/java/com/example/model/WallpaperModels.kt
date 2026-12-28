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
    BOTH;

    fun appliesTo(slot: WallpaperTarget): Boolean =
        this == BOTH || this == slot

    companion object {
        fun fromStored(raw: String?): WallpaperTarget =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BOTH
    }
}

object WallpaperKind {
    const val SYSTEM = "system"
    const val PHOTO = "photo"
    const val VIDEO = "video"
    const val DARK_GRADIENT = "dark_gradient"

    val allKinds = setOf(SYSTEM, PHOTO, VIDEO, DARK_GRADIENT)
}

/**
 * Returns true if [rawPath] references a removed bundled APK asset or raw resource URI
 * (`android.resource://`, `asset://`, or `file:///android_asset/`).
 */
fun isRemovedBundledWallpaperUri(rawPath: String?): Boolean {
    val value = rawPath?.trim() ?: return false
    if (value.isEmpty()) return false
    return value.startsWith("android.resource://", ignoreCase = true) ||
        value.startsWith("asset://", ignoreCase = true) ||
        value.startsWith("file:///android_asset/", ignoreCase = true) ||
        value.startsWith("file://android_asset/", ignoreCase = true)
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
    const val NIGHT = "night"

    val cycleOrder = listOf(
        AUTO,
        SUNNY,
        CLOUDY,
        OVERCAST_PRE_STORM,
        FOG,
        RAIN,
        STORM,
        NIGHT,
    )

    fun sanitize(mode: String): String =
        if (mode in cycleOrder) mode else AUTO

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
        NIGHT -> "Clear Night"
        else -> "Auto"
    }
}

object DynamicPreviewLightMode {
    const val AUTO = "auto"
    const val DAWN = "dawn"
    const val DUSK = "dusk"

    val cycleOrder = listOf(
        AUTO,
        DAWN,
        DUSK,
    )

    fun sanitize(mode: String): String =
        if (mode in cycleOrder) mode else AUTO

    fun next(current: String): String {
        val idx = cycleOrder.indexOf(current)
        return if (idx < 0) DAWN else cycleOrder[(idx + 1) % cycleOrder.size]
    }

    fun label(mode: String): String = when (mode) {
        DAWN -> "Dawn"
        DUSK -> "Dusk"
        else -> "Auto"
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
    const val DEFAULT_SUNRISE_MINUTES = 6 * 60
    const val DEFAULT_SUNSET_MINUTES = 19 * 60
    const val EVENING_LEAD_MINUTES = 2 * 60
    const val BASE_DAWN_BEFORE_SUNRISE_MINS = 30f
    const val BASE_DAWN_AFTER_SUNRISE_MINS = 45f
    const val BASE_DUSK_BEFORE_SUNSET_MINS = 45f
    const val BASE_DUSK_AFTER_SUNSET_MINS = 30f
    const val PLATEAU_FLOOR_WEIGHT = 0.85f
    private const val MIN_OUTER_TAPER_BASE_MINS = 30f
    private const val OUTER_TAPER_OFFSET_SLOPE = 0.20f
    private const val MAX_OUTER_TAPER_FRACTION = 0.65f
    private const val MINUTES_PER_DAY = 24 * 60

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

    fun isTwilightFromWeatherOrClock(
        weatherState: WeatherState,
        nowMs: Long = System.currentTimeMillis(),
        cachedSunriseMinutes: Int? = null,
        cachedSunsetMinutes: Int? = null,
        offsetMinutes: Int = DEFAULT_OFFSET_MINUTES,
    ): Boolean {
        val snapshot = resolveSnapshot(
            weatherState = weatherState,
            cachedSunriseMinutes = cachedSunriseMinutes,
            cachedSunsetMinutes = cachedSunsetMinutes,
            offsetMinutes = offsetMinutes,
            nowMs = nowMs,
        )
        return snapshot.isDawnActive || snapshot.isDuskActive
    }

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

    /**
     * C1-smooth plateau-and-taper envelope measured outward from the true sunrise/sunset anchor.
     *
     * Holds gently between `1.0f` and [PLATEAU_FLOOR_WEIGHT] through the inner portion of the active
     * window (expanding with [offsetMinutes] so larger offsets stay clearly visible past sunrise
     * and ahead of sunset), then tapers smoothly via `smoothstep` to `0f` at the window edge.
     */
    private fun plateauTaperFromAnchor(
        distanceFromAnchor: Float,
        span: Float,
        offsetMinutes: Int,
    ): Float {
        if (span <= 0.0001f || distanceFromAnchor >= span) return 0f
        if (distanceFromAnchor <= 0f) return 1f

        val maxTaperByOffset = MIN_OUTER_TAPER_BASE_MINS + offsetMinutes * OUTER_TAPER_OFFSET_SLOPE
        val taperSpan = minOf(span * MAX_OUTER_TAPER_FRACTION, maxTaperByOffset)
            .coerceIn(0.0001f, span)
        val plateauSpan = (span - taperSpan).coerceAtLeast(0f)

        return if (distanceFromAnchor <= plateauSpan) {
            if (plateauSpan <= 0.0001f) {
                PLATEAU_FLOOR_WEIGHT
            } else {
                1f - (1f - PLATEAU_FLOOR_WEIGHT) * smoothstep(0f, plateauSpan, distanceFromAnchor)
            }
        } else {
            PLATEAU_FLOOR_WEIGHT * (1f - smoothstep(plateauSpan, span, distanceFromAnchor))
        }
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
        val safeOffset = bounds.offsetMinutes

        return when {
            currentMinutes < bounds.dawnStartMinutes -> TwilightWeights(0f, 0f)
            currentMinutes < sunrise -> TwilightWeights(
                dawn = plateauTaperFromAnchor(
                    distanceFromAnchor = sunrise - currentMinutes,
                    span = sunrise - bounds.dawnStartMinutes,
                    offsetMinutes = safeOffset,
                ),
                dusk = 0f,
            )
            currentMinutes < bounds.dawnEndMinutes -> TwilightWeights(
                dawn = plateauTaperFromAnchor(
                    distanceFromAnchor = currentMinutes - sunrise,
                    span = bounds.dawnEndMinutes - sunrise,
                    offsetMinutes = safeOffset,
                ),
                dusk = 0f,
            )
            currentMinutes < bounds.duskStartMinutes -> TwilightWeights(0f, 0f)
            currentMinutes < sunset -> TwilightWeights(
                dawn = 0f,
                dusk = plateauTaperFromAnchor(
                    distanceFromAnchor = sunset - currentMinutes,
                    span = sunset - bounds.duskStartMinutes,
                    offsetMinutes = safeOffset,
                ),
            )
            currentMinutes < bounds.duskEndMinutes -> TwilightWeights(
                dawn = 0f,
                dusk = plateauTaperFromAnchor(
                    distanceFromAnchor = currentMinutes - sunset,
                    span = bounds.duskEndMinutes - sunset,
                    offsetMinutes = safeOffset,
                ),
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
        val liveSun = extractSunMinutes(weatherState)
        val isLiveSunTimes = liveSun != null
        val (sunrise, sunset) = liveSun ?: resolveSunMinutes(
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
    val previewLightMode: String = DynamicPreviewLightMode.AUTO,
    val activeVideoPath: String? = null,
    val activeVideoName: String? = null,
    val videoPoolPaths: List<String> = emptyList(),
    val videoPoolNames: List<String> = emptyList(),
    val videoBrightnessScores: Map<String, Float> = emptyMap(),
    val activeVideoIndex: Int = 0,
    val isVideoPinned: Boolean = false,
    val dayNightSplitPercent: Int = WallpaperShuffleResolver.DEFAULT_DAY_SPLIT_PERCENT,
    val twilightOffsetMinutes: Int = TwilightScheduleResolver.DEFAULT_OFFSET_MINUTES,
    val photoShuffleTarget: String = WallpaperTarget.BOTH.name,
    val videoShuffleTarget: String = WallpaperTarget.BOTH.name,
) {
    fun resolvedPhotoShuffleTarget(): WallpaperTarget =
        WallpaperTarget.fromStored(photoShuffleTarget)

    fun resolvedVideoShuffleTarget(): WallpaperTarget =
        WallpaperTarget.fromStored(videoShuffleTarget)

    fun shuffleTargetFor(kind: String): WallpaperTarget = when (kind) {
        WallpaperSourceKind.UPLOADED_PHOTOS -> resolvedPhotoShuffleTarget()
        WallpaperSourceKind.VIDEO -> resolvedVideoShuffleTarget()
        else -> WallpaperTarget.BOTH
    }

    /**
     * Replaces conflicting pinned/target state on the opposing media source when [activeSourceKind]
     * takes over [activeTarget], instead of stacking stale "Pinned" badges across Home/Lock/Both.
     */
    fun clearingConflictingModeFor(
        activeSourceKind: String,
        activeTarget: WallpaperTarget,
    ): WallpaperHubState = when (activeSourceKind) {
        WallpaperSourceKind.VIDEO -> {
            val photoTarget = resolvedPhotoShuffleTarget()
            val nextPhotoPinned = when {
                activeTarget == WallpaperTarget.BOTH -> false
                activeTarget == photoTarget -> false
                else -> isPhotoPinned
            }
            val nextPhotoTarget = when {
                activeTarget == WallpaperTarget.HOME && photoTarget == WallpaperTarget.BOTH ->
                    WallpaperTarget.LOCK.name
                activeTarget == WallpaperTarget.LOCK && photoTarget == WallpaperTarget.BOTH ->
                    WallpaperTarget.HOME.name
                else -> photoTarget.name
            }
            copy(
                isPhotoPinned = nextPhotoPinned,
                photoShuffleTarget = nextPhotoTarget,
            )
        }
        WallpaperSourceKind.UPLOADED_PHOTOS -> {
            val videoTarget = resolvedVideoShuffleTarget()
            val nextVideoPinned = when {
                activeTarget == WallpaperTarget.BOTH -> false
                activeTarget == videoTarget -> false
                else -> isVideoPinned
            }
            val nextVideoTarget = when {
                activeTarget == WallpaperTarget.HOME && videoTarget == WallpaperTarget.BOTH ->
                    WallpaperTarget.LOCK.name
                activeTarget == WallpaperTarget.LOCK && videoTarget == WallpaperTarget.BOTH ->
                    WallpaperTarget.HOME.name
                else -> videoTarget.name
            }
            copy(
                isVideoPinned = nextVideoPinned,
                videoShuffleTarget = nextVideoTarget,
            )
        }
        else -> this
    }

    /**
     * Reconciles [sourceKind], shuffle targets, and pinned flags against the actual Home and Lock
     * slot specs so direct overrides (`tracksHubSource = false`) never leave conflicting pool
     * badges or "Both" targets active for the overridden screen.
     */
    fun reconcilingWithSlots(
        home: WallpaperSlotSpec,
        lock: WallpaperSlotSpec,
    ): WallpaperHubState {
        val homeTracksPhoto = home.tracksHubSource && home.kind == WallpaperKind.PHOTO
        val lockTracksPhoto = lock.tracksHubSource && lock.kind == WallpaperKind.PHOTO
        val homeTracksVideo = home.tracksHubSource && home.kind == WallpaperKind.VIDEO
        val lockTracksVideo = lock.tracksHubSource && lock.kind == WallpaperKind.VIDEO
        val anyPhotoTracked = homeTracksPhoto || lockTracksPhoto
        val anyVideoTracked = homeTracksVideo || lockTracksVideo

        val nextPhotoTarget = when {
            homeTracksPhoto && lockTracksPhoto -> WallpaperTarget.BOTH.name
            homeTracksPhoto -> WallpaperTarget.HOME.name
            lockTracksPhoto -> WallpaperTarget.LOCK.name
            else -> resolvedPhotoShuffleTarget().name
        }
        val nextVideoTarget = when {
            homeTracksVideo && lockTracksVideo -> WallpaperTarget.BOTH.name
            homeTracksVideo -> WallpaperTarget.HOME.name
            lockTracksVideo -> WallpaperTarget.LOCK.name
            else -> resolvedVideoShuffleTarget().name
        }
        val nextSourceKind = when (sourceKind) {
            WallpaperSourceKind.VIDEO -> when {
                anyVideoTracked -> WallpaperSourceKind.VIDEO
                anyPhotoTracked -> WallpaperSourceKind.UPLOADED_PHOTOS
                else -> WallpaperSourceKind.SYSTEM
            }
            WallpaperSourceKind.UPLOADED_PHOTOS -> when {
                anyPhotoTracked -> WallpaperSourceKind.UPLOADED_PHOTOS
                anyVideoTracked -> WallpaperSourceKind.VIDEO
                else -> WallpaperSourceKind.SYSTEM
            }
            else -> sourceKind
        }
        return copy(
            sourceKind = nextSourceKind,
            photoShuffleTarget = nextPhotoTarget,
            videoShuffleTarget = nextVideoTarget,
            isPhotoPinned = if (anyPhotoTracked) isPhotoPinned else false,
            isVideoPinned = if (anyVideoTracked) isVideoPinned else false,
        )
    }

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
        val (sunrise, sunset) = TwilightScheduleResolver.extractSunMinutes(weatherState) ?: return this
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
        val cleanedPhotos = sanitizeMediaPool(
            paths = photoPoolPaths,
            names = photoPoolNames,
            scores = photoBrightnessScores,
            activeIndex = activePhotoIndex,
        )
        val cleanedVideos = sanitizeMediaPool(
            paths = videoPoolPaths,
            names = videoPoolNames,
            scores = videoBrightnessScores,
            activeIndex = activeVideoIndex,
        )
        val safeActiveVideoPath = activeVideoPath?.takeIf {
            it.isNotBlank() && !isRemovedBundledWallpaperUri(it)
        }
        val safeActiveVideoName = if (safeActiveVideoPath == null) {
            null
        } else if (cleanedVideos.paths.isNotEmpty() && cleanedVideos.paths.size != videoPoolPaths.size) {
            cleanedVideos.names.getOrNull(cleanedVideos.activeIndex) ?: activeVideoName
        } else {
            activeVideoName
        }
        val resolvedActiveVideoPath = when {
            cleanedVideos.paths.isNotEmpty() -> {
                if (safeActiveVideoPath != null && safeActiveVideoPath in cleanedVideos.paths) {
                    safeActiveVideoPath
                } else {
                    cleanedVideos.paths[cleanedVideos.activeIndex]
                }
            }
            else -> safeActiveVideoPath
        }
        val resolvedActiveVideoName = when {
            cleanedVideos.paths.isNotEmpty() -> {
                val idx = cleanedVideos.paths.indexOf(resolvedActiveVideoPath).takeIf { it >= 0 }
                    ?: cleanedVideos.activeIndex
                cleanedVideos.names.getOrNull(idx) ?: safeActiveVideoName
            }
            else -> safeActiveVideoName
        }
        val rawSafeSource = if (sourceKind in WallpaperSourceKind.allSources) {
            sourceKind
        } else {
            WallpaperSourceKind.SYSTEM
        }
        val safeSource = when (rawSafeSource) {
            WallpaperSourceKind.UPLOADED_PHOTOS -> {
                if (photoPoolPaths.isNotEmpty() && cleanedPhotos.paths.isEmpty()) {
                    WallpaperSourceKind.SYSTEM
                } else {
                    rawSafeSource
                }
            }
            WallpaperSourceKind.VIDEO -> {
                val hadVideoRef = videoPoolPaths.isNotEmpty() || !activeVideoPath.isNullOrBlank()
                val hasVideoRef = cleanedVideos.paths.isNotEmpty() || !resolvedActiveVideoPath.isNullOrBlank()
                if (hadVideoRef && !hasVideoRef) {
                    WallpaperSourceKind.SYSTEM
                } else {
                    rawSafeSource
                }
            }
            else -> rawSafeSource
        }
        val safePhotoPinned = if (cleanedPhotos.paths.isEmpty()) false else isPhotoPinned
        val safeVideoPinned = if (cleanedVideos.paths.isEmpty() && resolvedActiveVideoPath == null) false else isVideoPinned
        val safeOffset = TwilightScheduleResolver.sanitizeOffsetMinutes(twilightOffsetMinutes)
        val safePreviewWeather = DynamicPreviewWeatherMode.sanitize(previewWeatherMode)
        val safePreviewLight = DynamicPreviewLightMode.sanitize(previewLightMode)
        val safePhotoTarget = WallpaperTarget.fromStored(photoShuffleTarget).name
        val safeVideoTarget = WallpaperTarget.fromStored(videoShuffleTarget).name
        val unchanged = safeSource == sourceKind &&
            safeOffset == twilightOffsetMinutes &&
            safePreviewWeather == previewWeatherMode &&
            safePreviewLight == previewLightMode &&
            safePhotoTarget == photoShuffleTarget &&
            safeVideoTarget == videoShuffleTarget &&
            !cleanedPhotos.changed &&
            !cleanedVideos.changed &&
            resolvedActiveVideoPath == activeVideoPath &&
            resolvedActiveVideoName == activeVideoName &&
            safePhotoPinned == isPhotoPinned &&
            safeVideoPinned == isVideoPinned
        return if (unchanged) {
            this
        } else {
            copy(
                sourceKind = safeSource,
                photoPoolPaths = cleanedPhotos.paths,
                photoPoolNames = cleanedPhotos.names,
                photoBrightnessScores = cleanedPhotos.scores,
                activePhotoIndex = cleanedPhotos.activeIndex,
                isPhotoPinned = safePhotoPinned,
                previewWeatherMode = safePreviewWeather,
                previewLightMode = safePreviewLight,
                activeVideoPath = resolvedActiveVideoPath,
                activeVideoName = resolvedActiveVideoName,
                videoPoolPaths = cleanedVideos.paths,
                videoPoolNames = cleanedVideos.names,
                videoBrightnessScores = cleanedVideos.scores,
                activeVideoIndex = cleanedVideos.activeIndex,
                isVideoPinned = safeVideoPinned,
                twilightOffsetMinutes = safeOffset,
                photoShuffleTarget = safePhotoTarget,
                videoShuffleTarget = safeVideoTarget,
            )
        }
    }

    private data class SanitizedPool(
        val paths: List<String>,
        val names: List<String>,
        val scores: Map<String, Float>,
        val activeIndex: Int,
        val changed: Boolean,
    )

    private fun sanitizeMediaPool(
        paths: List<String>,
        names: List<String>,
        scores: Map<String, Float>,
        activeIndex: Int,
    ): SanitizedPool {
        val removedAnyPath = paths.any { isRemovedBundledWallpaperUri(it) }
        val removedAnyScore = scores.keys.any { isRemovedBundledWallpaperUri(it) }
        if (!removedAnyPath && !removedAnyScore) {
            return SanitizedPool(
                paths = paths,
                names = names,
                scores = scores,
                activeIndex = activeIndex,
                changed = false,
            )
        }
        val keptPaths = ArrayList<String>(paths.size)
        val keptNames = ArrayList<String>(paths.size)
        var nextActiveIndex = 0
        val clampedActive = if (paths.isEmpty()) 0 else ((activeIndex % paths.size) + paths.size) % paths.size
        paths.forEachIndexed { idx, path ->
            if (!isRemovedBundledWallpaperUri(path)) {
                if (idx == clampedActive) {
                    nextActiveIndex = keptPaths.size
                }
                keptPaths.add(path)
                keptNames.add(names.getOrNull(idx) ?: path.substringAfterLast('/'))
            }
        }
        val finalActiveIndex = if (keptPaths.isEmpty()) 0 else nextActiveIndex.coerceIn(0, keptPaths.lastIndex)
        val keptScores = if (removedAnyScore) {
            scores.filterKeys { !isRemovedBundledWallpaperUri(it) }
        } else {
            scores
        }
        return SanitizedPool(
            paths = keptPaths,
            names = keptNames,
            scores = keptScores,
            activeIndex = finalActiveIndex,
            changed = true,
        )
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
        val windowInfo = TwilightScheduleResolver.resolveSolarWindowForState(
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
        val windowInfo = TwilightScheduleResolver.resolveSolarWindowForState(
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
        val windowInfo = TwilightScheduleResolver.resolveSolarWindowForState(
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
        ).clearingConflictingModeFor(
            activeSourceKind = WallpaperSourceKind.UPLOADED_PHOTOS,
            activeTarget = synced.resolvedPhotoShuffleTarget(),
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
        val windowInfo = TwilightScheduleResolver.resolveSolarWindowForState(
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
        ).clearingConflictingModeFor(
            activeSourceKind = WallpaperSourceKind.VIDEO,
            activeTarget = synced.resolvedVideoShuffleTarget(),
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
    val updatedAtMs: Long = 0L,
    val tracksHubSource: Boolean = false,
    val brightnessScore: Float? = null,
    val skyLuminance: Float? = null,
) {
    /**
     * Migrates any slot referencing a removed bundled APK URI (`android.resource://`, `asset://`,
     * `file:///android_asset/`) to a clean theme-matched dark gradient fallback.
     */
    fun sanitizedForBundledRemoval(): WallpaperSlotSpec =
        if (isRemovedBundledWallpaperUri(mediaPath)) {
            WallpaperSlotSpec(
                kind = WallpaperKind.DARK_GRADIENT,
                mediaPath = null,
                displayName = "Dark Gradient",
                fitMode = WallpaperFitMode.COVER,
                updatedAtMs = updatedAtMs,
                tracksHubSource = false,
                brightnessScore = null,
                skyLuminance = null,
            )
        } else {
            this
        }
}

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
    val tracksHubSource: Boolean = false,
    val brightnessScore: Float? = null,
    val skyLuminance: Float? = null,
)

