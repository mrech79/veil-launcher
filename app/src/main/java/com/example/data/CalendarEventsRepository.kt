package com.example.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.database.sqlite.SQLiteException
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Provides read-only access to Android's CalendarProvider across all synced calendars
 * and launches the system Calendar app anchored at a specific epoch timestamp.
 */
object CalendarEventsRepository {
    private const val PREFS_NAME = "obsidian_calendar_prefs"
    private const val KEY_AUTO_PROMPTED = "read_calendar_auto_prompted"
    private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L

    private val INSTANCE_PROJECTION = arrayOf(
        CalendarContract.Instances.BEGIN,
        CalendarContract.Instances.END,
        CalendarContract.Instances.ALL_DAY,
    )

    fun hasReadCalendarPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR,
        ) == PackageManager.PERMISSION_GRANTED

    fun hasAutoPromptedPermission(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_PROMPTED, false)

    fun markAutoPromptedPermission(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_PROMPTED, true)
            .apply()
    }

    /**
     * Queries [CalendarContract.Instances] across all synced calendars for `[startMillis, endMillis]`
     * and returns a map of local `"YYYY-MM-DD"` date keys to event counts.
     *
     * Returns an empty map safely if `READ_CALENDAR` is denied or the provider throws.
     */
    suspend fun queryEventCountsForRange(
        context: Context,
        startMillis: Long,
        endMillis: Long,
    ): Map<String, Int> = withContext(Dispatchers.IO) {
        if (endMillis < startMillis || !hasReadCalendarPermission(context)) {
            return@withContext emptyMap()
        }

        val appContext = context.applicationContext
        val localTz = TimeZone.getDefault()
        val utcTz = TimeZone.getTimeZone("UTC")
        val rangeStartKey = formatDateKey(startMillis, localTz)
        val rangeEndKey = formatDateKey(endMillis, localTz)

        // Pad the query window by one day on each side so UTC-aligned all-day events
        // at week/month boundaries are never missed.
        val queryStart = (startMillis - ONE_DAY_MS).coerceAtLeast(0L)
        val queryEnd = endMillis + ONE_DAY_MS
        val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(uriBuilder, queryStart)
        ContentUris.appendId(uriBuilder, queryEnd)

        val counts = HashMap<String, Int>()
        val selection = "${CalendarContract.Instances.STATUS} != ?"
        val selectionArgs = arrayOf(CalendarContract.Events.STATUS_CANCELED.toString())

        try {
            appContext.contentResolver.query(
                uriBuilder.build(),
                INSTANCE_PROJECTION,
                selection,
                selectionArgs,
                null,
            )?.use { cursor ->
                val beginCol = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val endCol = cursor.getColumnIndex(CalendarContract.Instances.END)
                val allDayCol = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
                if (beginCol < 0 || endCol < 0) return@use

                val localCal = Calendar.getInstance(localTz)
                val utcCal = Calendar.getInstance(utcTz)

                while (cursor.moveToNext()) {
                    val rawBegin = cursor.getLong(beginCol)
                    val rawEnd = cursor.getLong(endCol).coerceAtLeast(rawBegin)
                    val isAllDay = allDayCol >= 0 && cursor.getInt(allDayCol) != 0

                    if (isAllDay) {
                        // All-day instances are stored in UTC midnight boundaries.
                        utcCal.timeInMillis = rawBegin
                        val startYear = utcCal.get(Calendar.YEAR)
                        val startMonth = utcCal.get(Calendar.MONTH)
                        val startDay = utcCal.get(Calendar.DAY_OF_MONTH)

                        val effectiveEnd = if (rawEnd > rawBegin) rawEnd - 1L else rawBegin
                        utcCal.timeInMillis = effectiveEnd
                        val endYear = utcCal.get(Calendar.YEAR)
                        val endMonth = utcCal.get(Calendar.MONTH)
                        val endDay = utcCal.get(Calendar.DAY_OF_MONTH)

                        incrementDaySpan(
                            counts = counts,
                            localCal = localCal,
                            startYear = startYear,
                            startMonth = startMonth,
                            startDay = startDay,
                            endYear = endYear,
                            endMonth = endMonth,
                            endDay = endDay,
                            rangeStartKey = rangeStartKey,
                            rangeEndKey = rangeEndKey,
                        )
                    } else {
                        localCal.timeInMillis = rawBegin
                        val startYear = localCal.get(Calendar.YEAR)
                        val startMonth = localCal.get(Calendar.MONTH)
                        val startDay = localCal.get(Calendar.DAY_OF_MONTH)

                        val effectiveEnd = if (rawEnd > rawBegin) rawEnd - 1L else rawBegin
                        localCal.timeInMillis = effectiveEnd
                        val endYear = localCal.get(Calendar.YEAR)
                        val endMonth = localCal.get(Calendar.MONTH)
                        val endDay = localCal.get(Calendar.DAY_OF_MONTH)

                        incrementDaySpan(
                            counts = counts,
                            localCal = localCal,
                            startYear = startYear,
                            startMonth = startMonth,
                            startDay = startDay,
                            endYear = endYear,
                            endMonth = endMonth,
                            endDay = endDay,
                            rangeStartKey = rangeStartKey,
                            rangeEndKey = rangeEndKey,
                        )
                    }
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyMap()
        } catch (_: IllegalArgumentException) {
            return@withContext emptyMap()
        } catch (_: SQLiteException) {
            return@withContext emptyMap()
        }

        counts
    }

    /**
     * Emits whenever Android's calendar events table changes while `READ_CALENDAR` is granted.
     */
    fun observeCalendarChanges(context: Context): Flow<Unit> = callbackFlow {
        if (!hasReadCalendarPermission(context)) {
            close()
            return@callbackFlow
        }
        val appContext = context.applicationContext
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        val registered = runCatching {
            appContext.contentResolver.registerContentObserver(
                CalendarContract.Events.CONTENT_URI,
                true,
                observer,
            )
            true
        }.getOrDefault(false)

        if (!registered) {
            close()
            return@callbackFlow
        }

        awaitClose {
            runCatching { appContext.contentResolver.unregisterContentObserver(observer) }
        }
    }

    /**
     * Launches the Calendar app at [epochMillis] via `content://com.android.calendar/time/<epochMillis>`,
     * falling back safely to [Intent.CATEGORY_APP_CALENDAR] if no time-URI handler is registered.
     */
    fun openCalendarAt(context: Context, epochMillis: Long): Boolean {
        val safeMillis = epochMillis.coerceAtLeast(0L)
        val timeUri = CalendarContract.CONTENT_URI.buildUpon()
            .appendPath("time")
            .appendPath(safeMillis.toString())
            .build()
        val viewIntent = Intent(Intent.ACTION_VIEW, timeUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(viewIntent); true }.getOrDefault(false)) {
            return true
        }

        val fallbackIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_CALENDAR)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(fallbackIntent); true }.getOrDefault(false)
    }

    fun formatDateKey(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = millis }
        return formatDateKey(
            year = cal.get(Calendar.YEAR),
            monthZeroBased = cal.get(Calendar.MONTH),
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    private fun formatDateKey(year: Int, monthZeroBased: Int, dayOfMonth: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, monthZeroBased + 1, dayOfMonth)

    private fun incrementDaySpan(
        counts: MutableMap<String, Int>,
        localCal: Calendar,
        startYear: Int,
        startMonth: Int,
        startDay: Int,
        endYear: Int,
        endMonth: Int,
        endDay: Int,
        rangeStartKey: String,
        rangeEndKey: String,
    ) {
        val endKey = formatDateKey(endYear, endMonth, endDay)
        val startKey = formatDateKey(startYear, startMonth, startDay)
        if (endKey < rangeStartKey || startKey > rangeEndKey) return

        localCal.clear()
        localCal.set(startYear, startMonth, startDay, 12, 0, 0)
        // Guard against unreasonably long recurring spans.
        var iterations = 0
        while (iterations < 400) {
            val key = formatDateKey(
                year = localCal.get(Calendar.YEAR),
                monthZeroBased = localCal.get(Calendar.MONTH),
                dayOfMonth = localCal.get(Calendar.DAY_OF_MONTH),
            )
            if (key > endKey || key > rangeEndKey) break
            if (key >= rangeStartKey) {
                counts[key] = (counts[key] ?: 0) + 1
            }
            localCal.add(Calendar.DAY_OF_YEAR, 1)
            iterations++
        }
    }
}
