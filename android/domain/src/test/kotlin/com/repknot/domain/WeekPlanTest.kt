package com.repknot.domain

import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.SATURDAY
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class WeekPlanTest {
    private val monday = LocalDate.of(2026, 11, 2)
    private val thursday = monday.plusDays(3)
    private val keys = listOf("a", "b", "c", "d", "e", "f")
    private val program = Program("p2",
        keys.mapIndexed { i, key -> ProgramWorkout(key, key.uppercase(), i, emptyList()) }.reversed(), setOf("p1", "p2"))

    private fun done(key: String?, on: LocalDate, programId: String? = "p2", light: Boolean = false,
                     finished: Boolean = true) = PastSession("$key-$on", programId, key,
        if (finished) on.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() else null, emptyList(), light)

    private fun plan(today: LocalDate, vararg sessions: PastSession) = weekPlan(program, sessions.toList(), today)

    @Test fun mondayAfterAMissedSaturdayOffersTheFirstWorkout() {
        val lastWeek = keys.take(5).mapIndexed { i, key -> done(key, monday.minusDays(7L - i)) }
        val plan = weekPlan(program, lastWeek, monday)
        assertEquals("a", plan.suggestedKey)
        assertEquals(0, plan.done)
        assertEquals(keys, plan.slots.map { it.key })
    }

    @Test fun aSkippedWednesdayIsOfferedOnThursday() {
        val plan = plan(thursday, done("a", monday), done("b", monday.plusDays(1)))
        assertEquals("c", plan.suggestedKey)
        assertEquals(2, plan.done)
        assertEquals(WeekSlot("a", "A", monday, 1), plan.slots[0])
        assertEquals(WeekSlot("c", "C", null, 0), plan.slots[2])
        assertEquals(mapOf("d" to FRIDAY, "e" to SATURDAY), plannedDays(plan, null))
    }

    @Test fun onlyRecordedSessionsOfThisProgramCountOlderVersionsAndLightOnesIncluded() {
        val plan = plan(thursday,
            done("a", monday, programId = "p1"), done("b", monday, programId = "other"),
            done("c", monday, programId = null), done("d", monday, finished = false),
            done("unknown", monday), done(null, monday), done("e", monday, light = true))
        assertEquals(listOf(1, 0, 0, 0, 1, 0), plan.slots.map { it.timesDone })
        assertEquals(2, plan.done)
        assertEquals("b", plan.suggestedKey)
    }

    @Test fun theFirstWorkoutWithTheFewestSessionsIsSuggested() {
        val twice = plan(thursday, done("a", monday.plusDays(1)), done("a", monday), done("b", monday.plusDays(2)))
        assertEquals(WeekSlot("a", "A", monday.plusDays(1), 2), twice.slots[0])
        assertEquals(2, twice.done)
        assertEquals("c", twice.suggestedKey)
        val all = keys.mapIndexed { i, key -> done(key, monday.plusDays(i.toLong())) } + done("a", monday.plusDays(5))
        assertEquals("b", weekPlan(program, all, monday.plusDays(5)).suggestedKey)
    }

    @Test fun theWeekRunsFromMondayToSundayAndSundayRests() {
        val sunday = monday.plusDays(6)
        val plan = plan(sunday, done("a", monday.minusDays(1)), done("b", monday), done("c", sunday),
            done("d", sunday.plusDays(1)))
        assertEquals(listOf(0, 1, 1, 0, 0, 0), plan.slots.map { it.timesDone })
        assertNull(plan.suggestedKey)
        assertTrue(plannedDays(plan, null).isEmpty())
        assertTrue(plannedDays(plan, "a").isEmpty())
    }

    @Test fun theSelectedWorkoutIsTodaysAndTheOtherOpenOnesFollow() {
        val plan = plan(thursday, done("a", monday), done("b", monday.plusDays(1)))
        assertEquals(mapOf("c" to FRIDAY, "e" to SATURDAY), plannedDays(plan, "d"))
        // Picking a done workout again leaves every open one for later days.
        assertEquals(mapOf("c" to FRIDAY, "d" to SATURDAY), plannedDays(plan, "a"))
    }

    @Test fun tomorrowIsWhatHomeWouldSuggestThen() {
        val sessions = listOf(done("a", thursday))
        assertEquals("b", tomorrowKey(program, sessions, thursday))
        assertNull(tomorrowKey(program, sessions, monday.plusDays(5)))
        assertEquals("a", tomorrowKey(program, sessions, monday.plusDays(6)))
    }
}
