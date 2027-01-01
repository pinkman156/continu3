package com.example

import com.example.data.*
import org.junit.Assert.*
import org.junit.Test
import java.time.ZonedDateTime
import kotlin.random.Random

class RulesTest {
    private val now = 1_800_000_000_000L
    private val hour = 3_600_000L
    private val day = 24 * hour

    private fun set(id: String, parts: Int = 1, starred: Boolean = false, shown: Long? = null, done: Long? = null) = FutureSet(
        FutureSetEntity(id, "gym", starred, 0, 0, shown, done),
        List(parts) { FuturePartEntity("$id-$it", id, it, "text $it") }
    )

    private fun slot(last: Long? = null, goSet: String? = null, goAt: Long? = null) = SlotEntity(
        id = "gym", title = "Gym", iconKey = "gym", nextMove = "shoes", easiestAction = "cap",
        lastSavedAtEpochMs = last, goSetId = goSet, goAtEpochMs = goAt, createdAtEpochMs = 0, updatedAtEpochMs = 0
    )

    @Test fun nothingRepeatsUntilAllAreSeen() {
        var sets = List(6) { set("s$it") }
        var t = now
        val seen = List(12) {
            t += 3 * hour
            val pick = FutureRules.pick(sets, false, t, Random(it))!!
            sets = sets.map { s -> if (s.id == pick.id) set(s.id, shown = t) else s }
            pick.id
        }
        assertEquals(6, seen.take(6).toSet().size)
        assertEquals(seen.take(6), seen.drop(6))
    }

    @Test fun reopeningSoonGivesTheSameSet() {
        val sets = listOf(set("a"), set("b", shown = now - hour), set("c"))
        repeat(20) { assertEquals("b", FutureRules.pick(sets, false, now, Random(it))!!.id) }
        val done = listOf(set("a"), set("b", shown = now - hour, done = now - 60_000))
        assertEquals("a", FutureRules.pick(done, false, now)!!.id)
    }

    @Test fun starsComeUpOnlyAfterABreak() {
        val sets = List(9) { set("s$it") } + set("star", starred = true, shown = now - day)
        assertEquals("star", FutureRules.pick(sets, true, now)!!.id)
        assertNotEquals("star", FutureRules.pick(sets, false, now)!!.id)
        assertNotNull(FutureRules.pick(listOf(set("a")), true, now))
    }

    @Test fun theEndingIsNeverAmongTheSteps() {
        val s = set("a", parts = 4)
        assertEquals(listOf(0, 1, 2), FutureRules.steps(s, listOf(s, set("b"))).map { it.part.position })
    }

    @Test fun singlesLeadToOtherSinglesAndStop() {
        val sets = List(5) { set("s$it") } + set("long", parts = 3)
        val steps = FutureRules.steps(sets[0], sets)
        assertEquals(3, steps.map { it.setId }.toSet().size)
        assertFalse(steps.any { it.setId == "long" })
        assertEquals(1, FutureRules.steps(sets[0], sets.take(1)).size)
        assertNull(FutureRules.pick(emptyList(), false, now))
    }

    @Test fun didItUnlocksTheSetTheyLeftOn() {
        val sets = listOf(set("a", 3, shown = now - 2 * hour), set("b", 3, shown = now - hour))
        assertEquals("a", FutureRules.earned(slot(goSet = "a", goAt = now - hour), sets, now)!!.id)
        assertEquals("b", FutureRules.earned(slot(), sets, now)!!.id)
        assertNull(FutureRules.earned(slot(), sets, now + 2 * day))
        assertNull(FutureRules.earned(slot(goSet = "x", goAt = now), listOf(set("x")), now))
    }

    @Test fun lettingGoOfALetsGo() {
        assertTrue(FutureRules.isWaiting(slot(goAt = now - hour), now))
        assertFalse(FutureRules.isWaiting(slot(goAt = now - 19 * hour), now))
        assertFalse(FutureRules.isWaiting(slot(), now))
    }

    @Test fun easierMoveAfterABreak() {
        assertEquals("shoes", FutureRules.move(slot(now - 2 * day), now, 3))
        assertEquals("cap", FutureRules.move(slot(now - 3 * day), now, 3))
        assertEquals("shoes", FutureRules.move(slot(), now, 3))
    }

    @Test fun reminderTimes() {
        val friday = ZonedDateTime.parse("2027-01-01T18:00+05:30[Asia/Kolkata]")
        fun next(minute: Int, mask: Int = ReminderEntity.ALL_DAYS) = ReminderRules.next(friday, minute, mask)?.toLocalDateTime()?.toString()
        assertEquals("2027-01-01T18:30", next(18 * 60 + 30))
        assertEquals("2027-01-02T18:00", next(18 * 60))
        assertEquals("2027-01-04T07:00", next(7 * 60, 1))
        assertEquals("2027-01-08T07:00", next(7 * 60, 1 shl 4))
        assertNull(next(7 * 60, 0))
    }
}
