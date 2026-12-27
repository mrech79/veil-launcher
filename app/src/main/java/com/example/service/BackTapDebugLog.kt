package com.example.service

import com.example.model.BackTapTolerance
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Single feature-flag gate for the live Back-Tap diagnostic readout.
 * Set to `false` (or delete this file, BackTapDebugCard.kt, and its call sites) to remove.
 */
const val ENABLE_BACK_TAP_DEBUG: Boolean = true

enum class BackTapDebugVerdict(val label: String) {
    PASS("PASS"),
    WAIT("WAIT"),
    FAIL("FAIL"),
}

enum class BackTapDebugGesture(val label: String) {
    DOUBLE("Double"),
    TRIPLE("Triple"),
}

data class BackTapDebugEntry(
    val id: Long,
    val timestampFormatted: String,
    val peakMagMps2: Float,
    val minPeakFloorMps2: Float,
    val intervalMs: Long?,
    val peakGyroRadPerSec: Float,
    val tolerance: BackTapTolerance,
    val gesture: BackTapDebugGesture,
    val verdict: BackTapDebugVerdict,
    val reason: String,
    val zRatio: Float = 0f,
    val pulseWidthMs: Long? = null,
) {
    fun toleranceLabel(): String = when (tolerance) {
        BackTapTolerance.STRICT -> "Strict"
        BackTapTolerance.BALANCED -> "Balanced"
        BackTapTolerance.RELAXED -> "Relaxed"
    }

    fun toPlainTextLine(): String {
        val intervalStr = intervalMs?.let { "${it}ms" } ?: "--"
        val pulseWidthStr = pulseWidthMs?.let { "${it}ms" } ?: "--"
        return String.format(
            Locale.US,
            "[%s] %s (%s) | %s · %s | Peak %.2f/%.2f m/s² | Gap %s | Gyro %.2f rad/s | Z %.2f | W %s",
            timestampFormatted,
            verdict.label,
            reason,
            toleranceLabel(),
            gesture.label,
            peakMagMps2,
            minPeakFloorMps2,
            intervalStr,
            peakGyroRadPerSec,
            zRatio,
            pulseWidthStr,
        )
    }
}

/**
 * Standalone, easily removable in-memory rolling 6-event debug buffer for live Back-Tap evaluation.
 */
object BackTapDebugLog {
    const val MAX_ENTRIES: Int = 6

    private val lock = Any()
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
    private val ringBuffer = ArrayDeque<BackTapDebugEntry>(MAX_ENTRIES + 1)
    private var nextId: Long = 1L

    private val _showReadout = MutableStateFlow(ENABLE_BACK_TAP_DEBUG)
    val showReadout: StateFlow<Boolean> = _showReadout.asStateFlow()

    private val _entries = MutableStateFlow<List<BackTapDebugEntry>>(emptyList())
    val entries: StateFlow<List<BackTapDebugEntry>> = _entries.asStateFlow()

    fun setShowReadout(show: Boolean) {
        if (!ENABLE_BACK_TAP_DEBUG) return
        _showReadout.value = show
    }

    fun record(
        peakMagMps2: Float,
        minPeakFloorMps2: Float,
        intervalMs: Long?,
        peakGyroRadPerSec: Float,
        tolerance: BackTapTolerance,
        gesture: BackTapDebugGesture,
        verdict: BackTapDebugVerdict,
        reason: String,
        wallClockMs: Long = System.currentTimeMillis(),
        zRatio: Float = 0f,
        pulseWidthMs: Long? = null,
    ) {
        if (!ENABLE_BACK_TAP_DEBUG) return
        val snapshot: List<BackTapDebugEntry>
        synchronized(lock) {
            val formattedTime = timeFormat.format(Date(wallClockMs))
            val entry = BackTapDebugEntry(
                id = nextId++,
                timestampFormatted = formattedTime,
                peakMagMps2 = peakMagMps2.takeIf { it.isFinite() } ?: 0f,
                minPeakFloorMps2 = minPeakFloorMps2.takeIf { it.isFinite() } ?: 0f,
                intervalMs = intervalMs?.takeIf { it >= 0L },
                peakGyroRadPerSec = peakGyroRadPerSec.takeIf { it.isFinite() } ?: 0f,
                tolerance = tolerance,
                gesture = gesture,
                verdict = verdict,
                reason = reason,
                zRatio = zRatio.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f,
                pulseWidthMs = pulseWidthMs?.takeIf { it >= 0L },
            )
            ringBuffer.addFirst(entry)
            while (ringBuffer.size > MAX_ENTRIES) {
                ringBuffer.removeLast()
            }
            snapshot = ringBuffer.toList()
        }
        _entries.value = snapshot
    }

    fun clear() {
        if (!ENABLE_BACK_TAP_DEBUG) return
        synchronized(lock) {
            ringBuffer.clear()
        }
        _entries.value = emptyList()
    }

    fun formatAsPlainText(items: List<BackTapDebugEntry> = _entries.value): String {
        if (items.isEmpty()) return "Veil Back-Tap Debug Log (empty)"
        return buildString {
            appendLine("Veil Back-Tap Debug Log (newest first, ${items.size}/$MAX_ENTRIES)")
            items.forEach { entry ->
                appendLine(entry.toPlainTextLine())
            }
        }.trimEnd()
    }
}
