package com.example.data

import java.time.DayOfWeek
import java.time.ZonedDateTime
import kotlin.random.Random

/** One screen of the viewer: which set it came from and which part. */
data class Step(val setId: String, val part: FuturePartEntity)

/** Every decision about what comes up, as plain functions of saved state and the clock. */
object FutureRules {
    /** Closing and reopening within this time gives the same set, so the app can't be scrolled. */
    const val SAME_SET_MS = 2 * 3_600_000L
    /** "Let's go" is forgotten after this long. Nothing asks about it later. */
    const val GO_STALE_MS = 18 * 3_600_000L
    const val MAX_SINGLES = 3

    fun pick(sets: List<FutureSet>, away: Boolean, now: Long, random: Random = Random.Default): FutureSet? {
        val usable = sets.filter { it.filled.isNotEmpty() }
        usable.filter { s ->
            val shown = s.set.lastShownAtEpochMs ?: return@filter false
            now - shown in 0 until SAME_SET_MS && (s.set.lastDoneAtEpochMs ?: 0L) < shown
        }.maxByOrNull { it.set.lastShownAtEpochMs!! }?.let { return it }
        val starred = usable.filter { it.set.starred }
        return leastSeen(if (away && starred.isNotEmpty()) starred else usable, random)
    }

    /** Nothing repeats until everything has been seen. */
    private fun leastSeen(sets: List<FutureSet>, random: Random): FutureSet? {
        val fresh = sets.filter { it.set.lastShownAtEpochMs == null }
        return if (fresh.isNotEmpty()) fresh.random(random) else sets.minByOrNull { it.set.lastShownAtEpochMs!! }
    }

    /** A set goes up part by part and stops before its ending. Single cards lead to other single cards. */
    fun steps(first: FutureSet, sets: List<FutureSet>, random: Random = Random.Default): List<Step> {
        if (first.hasEnding) return first.open.map { Step(first.id, it) }
        val rest = sets.filter { it.id != first.id && it.filled.size == 1 }.toMutableList()
        val chosen = mutableListOf(first)
        while (chosen.size < MAX_SINGLES) {
            val next = leastSeen(rest, random) ?: break
            rest.remove(next)
            chosen += next
        }
        return chosen.map { Step(it.id, it.filled.first()) }
    }

    fun isWaiting(slot: SlotEntity, now: Long): Boolean =
        slot.goAtEpochMs != null && now - slot.goAtEpochMs in 0 until GO_STALE_MS

    /** What "I did it" unlocks: the set they left on, or else the last one they saw. */
    fun earned(slot: SlotEntity, sets: List<FutureSet>, now: Long): FutureSet? {
        if (isWaiting(slot, now) && slot.goSetId != null) return sets.firstOrNull { it.id == slot.goSetId && it.hasEnding }
        return sets.filter { s ->
            val shown = s.set.lastShownAtEpochMs ?: return@filter false
            s.hasEnding && now - shown in 0 until GO_STALE_MS && (s.set.lastDoneAtEpochMs ?: 0L) < shown
        }.maxByOrNull { it.set.lastShownAtEpochMs!! }
    }

    fun isAway(slot: SlotEntity, now: Long, thresholdDays: Int): Boolean =
        slot.lastSavedAtEpochMs != null && now - slot.lastSavedAtEpochMs >= thresholdDays.coerceAtLeast(1) * 86_400_000L

    fun move(slot: SlotEntity, now: Long, thresholdDays: Int): String =
        if (isAway(slot, now, thresholdDays)) slot.easiestAction.ifBlank { slot.nextMove } else slot.nextMove
}

object ReminderRules {
    fun isOn(mask: Int, day: DayOfWeek): Boolean = mask and (1 shl (day.value - 1)) != 0

    fun next(now: ZonedDateTime, minuteOfDay: Int, daysMask: Int): ZonedDateTime? {
        for (d in 0L..7L) {
            val date = now.toLocalDate().plusDays(d)
            if (!isOn(daysMask, date.dayOfWeek)) continue
            val at = date.atTime(minuteOfDay / 60, minuteOfDay % 60).atZone(now.zone)
            if (at.isAfter(now)) return at
        }
        return null
    }

    fun clock(minuteOfDay: Int): String = "%02d:%02d".format(minuteOfDay / 60, minuteOfDay % 60)
}
