package com.repknot.app

import com.repknot.data.SessionRow
import com.repknot.data.SessionSnapshot
import com.repknot.data.SetRow
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class PastWeeksTest {
    private val monday = LocalDate.of(2026, 11, 16)

    private fun workout(id: String, date: LocalDate, status: String = "pushed", marked: Boolean = true, sets: Int = 2,
                        light: Boolean = false, title: String = "Push"): SessionSnapshot {
        val start = date.toEpochDay() * 86_400_000
        val row = SessionRow(id, date.toString(), title, null, status, 1, 0, null, null, null, null, light = light,
            startedAt = start, finishedAt = start + 40 * 60_000, uploadRequested = marked)
        return SessionSnapshot(row, emptyList(), List(sets) { SetRow("$id-$it", id, "e", it, 1.0, "kg", 1.0) })
    }

    @Test fun workoutsGroupByTheirMondayNewestFirst() {
        val weeks = pastWeeks(completedHistory(listOf(workout("sun", monday.minusDays(1)), workout("mon", monday),
            workout("sat", monday.plusDays(5), title = "2026-11-21 - Legs"), workout("running", monday, "in_progress"),
            workout("older", monday.minusDays(12), sets = 0, light = true))), setOf("mon"))
        assertEquals(listOf(monday, monday.minusWeeks(1), monday.minusWeeks(2)), weeks.map { it.monday })
        assertEquals(listOf(listOf("sat", "mon"), listOf("sun"), listOf("older")),
            weeks.map { week -> week.workouts.map { it.id } })
        assertEquals("Legs", weeks[0].workouts[0].title)
        assertEquals(PastWorkout("mon", "Push", monday, 40, 2, light = false, dip = true, state = null), weeks[0].workouts[1])
        assertEquals(PastWorkout("older", "Push", monday.minusDays(12), 40, 0, light = true, dip = false, state = null),
            weeks[2].workouts.single())
    }

    @Test fun onlyAWorkoutStillOnThePhoneSaysWhy() {
        val states = pastWeeks(completedHistory(listOf(workout("a", monday, "finished"),
            workout("b", monday, "finished", marked = false), workout("c", monday, "conflict"),
            workout("d", monday, "conflict_deleted"), workout("e", monday))), emptySet())
            .single().workouts.associate { it.id to it.state }
        assertEquals(mapOf("a" to UploadState.WAITING, "b" to UploadState.ON_PHONE, "c" to UploadState.CONFLICT,
            "d" to UploadState.DELETED_ELSEWHERE, "e" to null), states)
    }
}
