package com.example.data

interface TimeProvider {
    fun nowEpochMs(): Long
}

object SystemTimeProvider : TimeProvider {
    override fun nowEpochMs(): Long = System.currentTimeMillis()
}

fun formatDurationMmSs(seconds: Long): String {
    val s = seconds.coerceAtLeast(0L)
    return if (s >= 3600L) "%d:%02d:%02d".format(s / 3600L, s % 3600L / 60L, s % 60L) else "%02d:%02d".format(s / 60L, s % 60L)
}
