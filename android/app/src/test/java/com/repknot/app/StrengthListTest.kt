package com.repknot.app

import com.repknot.domain.ExerciseProgress
import com.repknot.domain.LoadUnit
import com.repknot.domain.PastExercise
import com.repknot.domain.PastSession
import com.repknot.domain.PastSet
import com.repknot.domain.ProgressReason
import com.repknot.domain.ProgressStatus
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class StrengthListTest {
    private val today = LocalDate.of(2026, 11, 20)

    private fun item(id: String, status: ProgressStatus, streak: Int = 0, days: Long = 2) =
        ExerciseProgress(id, "Lift $id", LoadUnit.KG, status, ProgressReason.FewSessions(1), streak, days, emptyList(), emptySet())

    private fun session(n: Int, id: String, load: Double, reps: Double, light: Boolean = false): PastSession {
        val at = today.minusDays(20L - n).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        return PastSession("$id-$n", "p", "push", at,
            listOf(PastExercise(0, id, listOf(PastSet(0, load, LoadUnit.KG, reps, null, 1)))), light)
    }

    @Test fun groupsFollowProgressAndHoldEveryRecordedExercise() {
        val items = listOf(item("fall", ProgressStatus.POSSIBLE_DECLINE), item("up", ProgressStatus.IMPROVING, streak = 2),
            item("better", ProgressStatus.IMPROVING), item("flat", ProgressStatus.MAINTAINING),
            item("new", ProgressStatus.NOT_ENOUGH_DATA), item("stale", ProgressStatus.MAINTAINING, days = 20))
        // Recorded without a unit, so Progress has nothing on it: recent, and long ago.
        val recorded = listOf(HistoryExercise("flat", "Lift flat", today.toString()),
            HistoryExercise("odd", "Odd one", today.minusDays(3).toString()),
            HistoryExercise("gone", "Gone one", today.minusDays(30).toString()))
        val groups = strengthGroups(items, recorded, emptyList(), today, "")
        assertEquals(listOf(ProgressGroup.NEEDS_A_LOOK, ProgressGroup.READY, ProgressGroup.IMPROVING,
            ProgressGroup.HOLDING, ProgressGroup.NOT_ENOUGH, ProgressGroup.NOT_RECENT), groups.map { it.group })
        assertEquals(listOf(listOf("fall"), listOf("up"), listOf("better"), listOf("flat"), listOf("new", "odd"),
            listOf("stale", "gone")), groups.map { group -> group.rows.map { it.id } })
    }

    @Test fun searchFindsAnyExerciseByName() {
        val items = listOf(item("squat", ProgressStatus.MAINTAINING))
        val recorded = listOf(HistoryExercise("odd", "Squat jump", today.toString()),
            HistoryExercise("curl", "Curl", today.toString()))
        assertEquals(listOf("squat", "odd"), strengthGroups(items, recorded, emptyList(), today, " SQUAT ")
            .flatMap { it.rows }.map { it.id })
        assertEquals(emptyList<StrengthGroup>(), strengthGroups(items, recorded, emptyList(), today, "press"))
    }

    @Test fun eachRowDrawsItsNormalTopLoadsAndItsLastOne() {
        val history = (1..14).map { session(it, "squat", 80.0 + it, 8.0) } + session(15, "squat", 40.0, 12.0, light = true)
        val row = strengthGroups(listOf(item("squat", ProgressStatus.MAINTAINING)), emptyList(), history, today, "")
            .single().rows.single()
        assertEquals((3..14).map { 80.0 + it }, row.spark)
        assertEquals(TopSetParts("94", "kg", "8", null), row.last)
    }
}
