package com.repknot.domain

import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class ExerciseTrendTest {
    private val start = LocalDate.of(2026, 11, 2)
    private fun date(day: Long) = start.plusDays(day)
    private fun set(load: Double?, reps: Double? = 8.0, unit: LoadUnit = LoadUnit.KG, durationS: Int? = null) =
        PastSet(0, load, unit, reps, durationS, null)
    private fun session(day: Long, vararg sets: PastSet, light: Boolean = false, finished: Boolean = true) =
        PastSession("s$day", "p", "a",
            if (finished) date(day).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() else null,
            listOf(PastExercise(0, "lift", sets.mapIndexed { i, s -> s.copy(position = i) })), light)
    private fun trend(vararg sessions: PastSession) = exerciseTrend(sessions.toList(), "lift")

    @Test fun nothingRecordedGivesNoTrend() {
        assertNull(trend())
        assertNull(trend(session(0, set(20.0), finished = false)))
        assertNull(trend(session(0)))
        assertNull(exerciseTrend(listOf(session(0, set(20.0))), "other"))
    }

    @Test fun pointsAreTheTopSetOfEachSessionOldestFirstInTheLatestUnit() {
        val result = trend(
            session(14, set(20.0, 12.0), set(22.5, 5.0), set(22.5, 6.0)),
            session(0, set(50.0, 5.0, LoadUnit.LB)),
            session(7, set(20.0, 9.0), set(20.0, 10.0)),
        )!!
        assertEquals(LoadUnit.KG, result.unit)
        assertEquals(listOf("s7", "s14"), result.points.map { it.sessionId })
        assertEquals(10.0, result.points[0].reps!!, 0.0)
        assertEquals(TopSet("s14", date(14), 22.5, 6.0, null, false), result.last)
        assertEquals(result.last, result.best)
    }

    @Test fun timedSetsRankByDurationAndHaveNoLoadToStayAt() {
        fun held(seconds: Int) = set(null, null, LoadUnit.BODYWEIGHT, seconds)
        val result = trend(session(0, held(40), held(60)), session(7, held(45)))!!
        assertEquals(60, result.points[0].durationS)
        assertEquals("s0", result.best.sessionId)
        assertEquals("s7", result.last.sessionId)
        assertEquals(0, result.atLoadSessions)
        assertNull(result.atLoadSince)
    }

    @Test fun aLightSessionIsTheBestOnlyWhenEverySessionIsLight() {
        val mixed = trend(session(0, set(20.0)), session(7, set(30.0), light = true))!!
        assertEquals("s0", mixed.best.sessionId)
        assertEquals("s7", mixed.last.sessionId)
        assertTrue(mixed.last.light)
        val light = trend(session(0, set(20.0), light = true), session(7, set(15.0), light = true))!!
        assertEquals("s0", light.best.sessionId)
        assertEquals(0, light.atLoadSessions)
        assertNull(light.atLoadSince)
    }

    @Test fun sessionsAtTheLatestLoadAreCountedPastLightOnes() {
        val result = trend(
            session(0, set(25.0)), session(7, set(22.5)), session(14, set(25.0)),
            session(21, set(15.0), light = true), session(28, set(25.0, 6.0)), session(35, set(10.0), light = true),
        )!!
        assertEquals(2, result.atLoadSessions)
        assertEquals(date(14), result.atLoadSince)
        assertEquals("s0", result.best.sessionId)
    }
}
