package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.example.model.HealthConnectAvailability
import com.example.model.HealthMetricsSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

class HealthConnectRepository(
    private val context: Context,
) {
    companion object {
        const val HEALTH_CONNECT_PACKAGE = "com.google.android.apps.healthdata"

        val PERMISSION_READ_STEPS: String =
            HealthPermission.getReadPermission(StepsRecord::class)
        val PERMISSION_READ_HEART_RATE: String =
            HealthPermission.getReadPermission(HeartRateRecord::class)
        val PERMISSION_READ_SLEEP: String =
            HealthPermission.getReadPermission(SleepSessionRecord::class)
        val PERMISSION_READ_ACTIVE_CALORIES: String =
            HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class)
        val PERMISSION_READ_DISTANCE: String =
            HealthPermission.getReadPermission(DistanceRecord::class)

        val REQUIRED_PERMISSIONS: Set<String> = setOf(
            PERMISSION_READ_STEPS,
            PERMISSION_READ_HEART_RATE,
            PERMISSION_READ_SLEEP,
            PERMISSION_READ_ACTIVE_CALORIES,
            PERMISSION_READ_DISTANCE,
        )
    }

    fun getAvailability(): HealthConnectAvailability {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return HealthConnectAvailability.UNAVAILABLE
        }
        return when (runCatching { HealthConnectClient.getSdkStatus(context) }.getOrDefault(HealthConnectClient.SDK_UNAVAILABLE)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectAvailability.UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }
    }

    fun createInstallOrOpenIntent(): Intent {
        return when (getAvailability()) {
            HealthConnectAvailability.AVAILABLE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    Intent("android.health.connect.action.HEALTH_HOME_SETTINGS")
                } else {
                    context.packageManager.getLaunchIntentForPackage(HEALTH_CONNECT_PACKAGE)
                        ?: Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$HEALTH_CONNECT_PACKAGE"))
                }
            }
            HealthConnectAvailability.UPDATE_REQUIRED -> {
                val onboardingUri = "market://details?id=$HEALTH_CONNECT_PACKAGE&url=healthconnect%3A%2F%2Fonboarding"
                Intent(Intent.ACTION_VIEW, Uri.parse(onboardingUri)).apply {
                    setPackage("com.android.vending")
                    putExtra("overlay", true)
                    putExtra("callerId", context.packageName)
                }
            }
            HealthConnectAvailability.UNAVAILABLE -> {
                Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$HEALTH_CONNECT_PACKAGE"))
            }
        }
    }

    suspend fun readTodayMetrics(): HealthMetricsSnapshot = withContext(Dispatchers.IO) {
        val availability = getAvailability()
        if (availability != HealthConnectAvailability.AVAILABLE || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return@withContext HealthMetricsSnapshot(
                availability = availability,
                lastUpdatedMs = System.currentTimeMillis(),
            )
        }
        readTodayMetricsApi26(availability)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private suspend fun readTodayMetricsApi26(
        availability: HealthConnectAvailability,
    ): HealthMetricsSnapshot {
        val client = runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull()
            ?: return HealthMetricsSnapshot(
                availability = availability,
                lastUpdatedMs = System.currentTimeMillis(),
            )

        val granted = runCatching {
            client.permissionController.getGrantedPermissions()
        }.getOrDefault(emptySet())

        val hasAny = granted.any { it in REQUIRED_PERMISSIONS }
        if (!hasAny) {
            return HealthMetricsSnapshot(
                availability = availability,
                grantedPermissions = granted,
                hasAnyReadPermission = false,
                lastUpdatedMs = System.currentTimeMillis(),
            )
        }

        val nowZoned = ZonedDateTime.now()
        val now = nowZoned.toInstant()
        val startOfDay = nowZoned.truncatedTo(ChronoUnit.DAYS).toInstant()
        val sleepWindowStart = startOfDay.minus(18, ChronoUnit.HOURS)
        val heartRateWindowStart = now.minus(24, ChronoUnit.HOURS)

        val stepsToday: Long? = if (PERMISSION_READ_STEPS in granted) {
            runCatching {
                val response = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(startOfDay, now),
                    ),
                )
                response[StepsRecord.COUNT_TOTAL] ?: 0L
            }.getOrNull()
        } else {
            null
        }

        val latestHeartRateBpm: Long? = if (PERMISSION_READ_HEART_RATE in granted) {
            runCatching {
                val response = client.readRecords(
                    ReadRecordsRequest(
                        recordType = HeartRateRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(heartRateWindowStart, now),
                        ascendingOrder = false,
                        pageSize = 20,
                    ),
                )
                response.records
                    .asSequence()
                    .flatMap { it.samples.asSequence() }
                    .maxByOrNull { it.time }
                    ?.beatsPerMinute
            }.getOrNull()
        } else {
            null
        }

        val sleepDurationMinutes: Long? = if (PERMISSION_READ_SLEEP in granted) {
            runCatching {
                val aggregateResponse = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(SleepSessionRecord.SLEEP_DURATION_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(sleepWindowStart, now),
                    ),
                )
                val aggregatedMinutes = aggregateResponse[SleepSessionRecord.SLEEP_DURATION_TOTAL]?.toMinutes()
                if (aggregatedMinutes != null) {
                    aggregatedMinutes
                } else {
                    val sessions = client.readRecords(
                        ReadRecordsRequest(
                            recordType = SleepSessionRecord::class,
                            timeRangeFilter = TimeRangeFilter.between(sleepWindowStart, now),
                            ascendingOrder = false,
                            pageSize = 10,
                        ),
                    ).records
                    if (sessions.isEmpty()) {
                        0L
                    } else {
                        val latestSession = sessions.maxByOrNull { it.endTime }
                        latestSession?.let {
                            ChronoUnit.MINUTES.between(it.startTime, it.endTime).coerceAtLeast(0L)
                        } ?: 0L
                    }
                }
            }.getOrNull()
        } else {
            null
        }

        val activeCaloriesKcal: Double? = if (PERMISSION_READ_ACTIVE_CALORIES in granted) {
            runCatching {
                val response = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(startOfDay, now),
                    ),
                )
                response[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories ?: 0.0
            }.getOrNull()
        } else {
            null
        }

        val distanceKm: Double? = if (PERMISSION_READ_DISTANCE in granted) {
            runCatching {
                val response = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(DistanceRecord.DISTANCE_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(startOfDay, now),
                    ),
                )
                response[DistanceRecord.DISTANCE_TOTAL]?.inKilometers ?: 0.0
            }.getOrNull()
        } else {
            null
        }

        return HealthMetricsSnapshot(
            availability = availability,
            grantedPermissions = granted,
            hasAnyReadPermission = true,
            stepsToday = stepsToday,
            latestHeartRateBpm = latestHeartRateBpm,
            sleepDurationMinutes = sleepDurationMinutes,
            activeCaloriesKcal = activeCaloriesKcal,
            distanceKm = distanceKm,
            lastUpdatedMs = Instant.now().toEpochMilli(),
        )
    }
}
