package com.example.data

interface TimeProvider {
    fun nowEpochMs(): Long
}

object SystemTimeProvider : TimeProvider {
    override fun nowEpochMs(): Long = System.currentTimeMillis()
}

object GapCalculator {
    const val MILLIS_PER_DAY = 86_400_000L

    fun fullDaysElapsed(lastSavedAtEpochMs: Long?, nowEpochMs: Long): Int? {
        if (lastSavedAtEpochMs == null) return null
        val diff = (nowEpochMs - lastSavedAtEpochMs).coerceAtLeast(0L)
        return (diff / MILLIS_PER_DAY).toInt()
    }

    fun isGapReentry(
        lastSavedAtEpochMs: Long?,
        nowEpochMs: Long,
        thresholdDays: Int
    ): Boolean {
        val elapsed = fullDaysElapsed(lastSavedAtEpochMs, nowEpochMs) ?: return false
        return elapsed >= thresholdDays.coerceAtLeast(1)
    }

    fun formatDurationMmSs(seconds: Long): String {
        val clamped = seconds.coerceAtLeast(0L)
        val hours = clamped / 3600L
        val mins = (clamped % 3600L) / 60L
        val secs = clamped % 60L
        return if (hours > 0L) {
            "%d:%02d:%02d".format(hours, mins, secs)
        } else {
            "%02d:%02d".format(mins, secs)
        }
    }
}
