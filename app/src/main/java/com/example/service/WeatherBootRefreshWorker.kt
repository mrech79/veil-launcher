package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.WeatherRepository
import com.example.model.WeatherState
import java.util.concurrent.TimeUnit

/**
 * Schedules a deduplicated, network-constrained, expedited one-time weather refresh so
 * Veil weather widgets and dynamic weather wallpapers update immediately after device boot
 * or cold startup instead of waiting for the next 30-minute periodic cycle.
 */
object WeatherRefreshScheduler {
    const val UNIQUE_BOOT_WEATHER_REFRESH_WORK = "veil_boot_weather_refresh"
    private const val MAX_RETRY_ATTEMPTS = 3

    fun enqueueImmediateRefresh(context: Context) {
        val appContext = context.applicationContext
        val weatherRepo = WeatherRepository(appContext)
        if (!weatherRepo.hasLocationPermission()) return

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<WeatherBootRefreshWorker>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15L, TimeUnit.SECONDS)
            .build()

        runCatching {
            WorkManager.getInstance(appContext).enqueueUniqueWork(
                UNIQUE_BOOT_WEATHER_REFRESH_WORK,
                ExistingWorkPolicy.KEEP,
                request,
            )
        }
    }

    internal fun shouldRetryOnUnavailable(runAttemptCount: Int): Boolean =
        runAttemptCount < MAX_RETRY_ATTEMPTS
}

class WeatherBootRefreshWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val weatherRepo = WeatherRepository(applicationContext)
        if (!weatherRepo.hasLocationPermission()) {
            return Result.success()
        }
        return when (weatherRepo.fetchCurrentWeather()) {
            is WeatherState.Loaded -> Result.success()
            WeatherState.NeedsPermission -> Result.success()
            WeatherState.Unavailable,
            WeatherState.Loading -> {
                if (WeatherRefreshScheduler.shouldRetryOnUnavailable(runAttemptCount)) {
                    Result.retry()
                } else {
                    Result.success()
                }
            }
        }
    }
}

class WeatherBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        WeatherRefreshScheduler.enqueueImmediateRefresh(context.applicationContext)
    }
}
