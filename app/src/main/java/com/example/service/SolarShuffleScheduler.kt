package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.LauncherPreferencesRepository
import com.example.data.WeatherRepository
import com.example.model.SeasonalDynamicWeatherMapper
import com.example.model.WallpaperHubState
import com.example.model.WallpaperShuffleResolver
import com.example.model.WeatherState
import com.example.wallpaper.WallpaperBrightnessScorer
import com.example.wallpaper.WallpaperMediaManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Schedules exact (with inexact fallback) [AlarmManager] triggers at Sunrise and 2 hours before
 * Sunset so Brightness-Based Solar Shuffle automatically rotates the wallpaper at each solar
 * window transition whenever Solar Shuffle is active.
 */
object SolarShuffleScheduler {
    const val ACTION_SOLAR_SHUFFLE_TRANSITION = "com.example.ACTION_SOLAR_SHUFFLE_TRANSITION"
    private const val REQUEST_CODE = 44071
    private const val TRANSITION_BUFFER_MS = 1_500L

    fun computeNextTransitionTimeMs(
        sunriseMinutes: Int,
        sunsetMinutes: Int,
        nowMs: Long = System.currentTimeMillis(),
    ): Long {
        val safeSunrise = sunriseMinutes.coerceIn(0, 23 * 60 + 58)
        val safeSunset = sunsetMinutes.coerceIn(safeSunrise + 1, 23 * 60 + 59)
        val eveningStart = (safeSunset - SeasonalDynamicWeatherMapper.EVENING_LEAD_MINUTES)
            .coerceAtLeast(safeSunrise + 1)

        fun calendarAtMinute(dayOffset: Int, totalMinutes: Int): Long {
            return Calendar.getInstance().apply {
                timeInMillis = nowMs
                if (dayOffset != 0) {
                    add(Calendar.DAY_OF_YEAR, dayOffset)
                }
                set(Calendar.HOUR_OF_DAY, totalMinutes / 60)
                set(Calendar.MINUTE, totalMinutes % 60)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        val todaySunriseMs = calendarAtMinute(0, safeSunrise)
        val todayEveningStartMs = calendarAtMinute(0, eveningStart)
        val tomorrowSunriseMs = calendarAtMinute(1, safeSunrise)

        val targetMs = when {
            nowMs < todaySunriseMs -> todaySunriseMs
            nowMs < todayEveningStartMs -> todayEveningStartMs
            else -> tomorrowSunriseMs
        }
        return targetMs + TRANSITION_BUFFER_MS
    }

    fun syncSchedule(
        context: Context,
        hubState: WallpaperHubState,
        weatherState: WeatherState = WeatherState.Loading,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        if (!hubState.isActiveSolarShuffle) {
            cancel(context)
            return
        }
        val (sunriseMinutes, sunsetMinutes) = SeasonalDynamicWeatherMapper.resolveSunMinutes(
            weatherState = weatherState,
            cachedSunriseMinutes = hubState.cachedSunriseMinutes,
            cachedSunsetMinutes = hubState.cachedSunsetMinutes,
        )
        val triggerAtMs = computeNextTransitionTimeMs(
            sunriseMinutes = sunriseMinutes,
            sunsetMinutes = sunsetMinutes,
            nowMs = nowMs,
        )
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildPendingIntent(context)

        runCatching {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                alarmManager.canScheduleExactAlarms()
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMs,
                    pendingIntent,
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMs,
                    pendingIntent,
                )
            }
        }
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching {
            alarmManager.cancel(buildPendingIntent(context))
        }
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, SolarShuffleReceiver::class.java).apply {
            action = ACTION_SOLAR_SHUFFLE_TRANSITION
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

class SolarShuffleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != SolarShuffleScheduler.ACTION_SOLAR_SHUFFLE_TRANSITION &&
            action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) {
            return
        }
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val repo = LauncherPreferencesRepository(appContext)
                val prefs = repo.preferencesFlow.first()
                var hub = WallpaperBrightnessScorer.ensureCachedScores(prefs.wallpaperHubState)

                val weatherRepo = WeatherRepository(appContext)
                val weatherState = if (weatherRepo.hasLocationPermission()) {
                    weatherRepo.fetchCurrentWeather()
                } else {
                    WeatherState.NeedsPermission
                }

                val rotated = WallpaperShuffleResolver.rotateIfSolarWindowChanged(
                    state = hub,
                    weatherState = weatherState,
                )
                hub = rotated

                if (hub != prefs.wallpaperHubState) {
                    WallpaperMediaManager.syncTrackingSlotsWithHub(
                        context = appContext,
                        hubState = hub,
                        weatherState = weatherState,
                        currentHome = prefs.homeWallpaperSpec,
                        currentLock = prefs.lockWallpaperSpec,
                        prefsRepository = repo,
                    )
                }

                SolarShuffleScheduler.syncSchedule(
                    context = appContext,
                    hubState = hub,
                    weatherState = weatherState,
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
