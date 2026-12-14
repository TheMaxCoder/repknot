package com.repknot.app

import com.repknot.domain.*
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class WorkoutReviewTest {
    private val end = LocalDate.of(2025, 5, 18)

    private fun exercise(name: String, reps: Double, position: Int = 0, planned: Int = 1) =
        PastExercise(position, name, listOf(PastSet(0, 18.0, LoadUnit.KG, reps, null, null)), name, planned)

    private fun day(ago: Long, vararg lifts: PastExercise, light: Boolean = false): ReviewSession {
        val time = end.minusDays(ago).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        return ReviewSession(PastSession("day-$ago", null, null, time, lifts.toList(), light))
    }

    private fun result(vararg sessions: ReviewSession) = workoutReview(weeklyReview(sessions.toList(), end), "day-0")

    @Test fun sessionIsSeparateFromWeeklyLatestAndKeepsEvidence() {
        val ui = result(day(9, exercise("A", 7.0), exercise("B", 6.0, 1)),
            day(5, exercise("C", 5.0)), day(4, exercise("A", 6.0)),
            day(2, exercise("C", 5.0)), day(0, exercise("A", 8.0), exercise("B", 4.0, 1)))
        assertEquals("1 up · 1 down", ui.summary)
        assertEquals("1 up · 1 steady · 1 down", ui.week)
        assertEquals(listOf("A", "B"), ui.session.map { it.exerciseId })
        assertEquals("C", ui.other.single().exerciseId)
        assertEquals(listOf("day-9", "day-4", "day-0"), ui.session.first().evidence.map { it.sessionId })
    }

    @Test fun partialAndLightWorkDoNotCountAsDeclines() {
        val previous = day(3, exercise("A", 10.0))
        val partial = result(previous, day(0, exercise("A", 5.0, planned = 2)))
        assertEquals("No complete, comparable sets", partial.summary)
        assertTrue(partial.session.isEmpty())
        val light = result(previous, day(0, exercise("A", 4.0), light = true))
        assertTrue(light.summary.startsWith("Light day"))
        assertEquals("1 eligible workout", light.week)
    }

    @Test fun noMatchIsDifferentFromSteady() {
        val ui = result(day(0, exercise("A", 7.0)))
        assertTrue(ui.summary.startsWith("No matching"))
        assertTrue(ui.session.isEmpty())
        assertEquals("1 eligible workout", ui.week)
    }

    @Test fun longGapIsNotReportedAsMissingHistory() {
        val lift = exercise("A", 7.0)
        val ui = result(day(14, lift), day(0, lift))
        assertTrue(ui.summary.contains("14 days"))
        assertFalse(ui.summary.startsWith("No matching"))
        assertEquals("1 steady", result(day(13, lift), day(0, lift)).summary)
    }

    @Test fun eligibleCountRequiresSomeCompleteWork() {
        val empty = exercise("A", 7.0).copy(sets = emptyList())
        assertEquals("No eligible workouts", result(day(0, empty)).week)
        assertEquals("1 eligible workout", result(day(0, empty, exercise("B", 5.0, 1))).week)
    }

    @Test fun sustainedFlatRunPreservesItsReason() {
        val ui = result(*listOf(21L, 14L, 7L, 0L).map { day(it, exercise("A", 8.0)) }.toTypedArray())
        assertEquals("1 steady", ui.summary)
        assertEquals("Steady for at least 3 weeks", ui.session.single().resultLabel())
    }
}
