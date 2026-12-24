package com.repknot.app

import com.repknot.data.SessionExerciseRow
import com.repknot.data.SetRow
import com.repknot.domain.LoadUnit
import com.repknot.domain.PastSet
import com.repknot.domain.Prefill
import com.repknot.domain.SetDelta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class LoggerTableTest {
    private val planned = SessionExerciseRow("r", "s", 0, "e", "Press", plannedSets = 3, plannedRepMin = 6,
        plannedRepMax = 10, plannedRirMin = 1, plannedRirMax = 2, plannedLoad = 20.0, plannedUnit = "kg")
    private fun past(reps: Double? = 8.0, load: Double? = 20.0, rir: Int? = 1, unit: LoadUnit = LoadUnit.KG, duration: Int? = null) =
        PastSet(0, load, unit, reps, duration, rir)
    private fun logged(position: Int, reps: Double? = 9.0, load: Double? = 20.0, rir: Int? = 1, unit: String? = "kg", duration: Int? = null) =
        SetRow("set$position", "s", "r", position, load, unit, reps, duration, rir)
    private fun table(row: SessionExerciseRow = planned, sets: List<SetRow> = emptyList(), last: List<PastSet>? = null,
        unit: LoadUnit = LoadUnit.KG, deltas: List<SetDelta> = sets.map { SetDelta.NONE }) = loggerTable(ExerciseUi(
        row, sets, last?.let { Prefill.Previous("old", it) } ?: Prefill.StartLoad(null, unit),
        // The prefill is never shown in the table.
        SetSuggestion(99.0, unit, 99.0), null, null, deltas, null))

    @Test fun planLineAndAnEmptyToday() {
        val table = table()
        assertEquals("6–10 reps", table.plan.reps)
        assertEquals("1–2 RIR", table.plan.rir)
        assertEquals("20 kg", table.plan.load)
        assertEquals("Plan: 3 sets, 6–10 reps, RIR 1–2, 20 kg", table.plan.spoken)
        assertEquals(false, table.hasLast)
        assertEquals(List(3) { null }, table.rows.map { it.today })
        assertEquals("Set 1. Today: not logged.", table.rows.first().spoken)
    }

    @Test fun rowsCoverThePlanLastTimeAndToday() {
        assertEquals(3, table(last = listOf(past())).rows.size)
        assertEquals(4, table(last = List(4) { past() }).rows.size)
        assertEquals(5, table(sets = List(5) { logged(it) }, last = listOf(past())).rows.size)
        assertEquals(1, table(row = planned.copy(plannedSets = null)).rows.size)
    }

    @Test fun valuesLineUpBySetNumberAndCarryTheDelta() {
        val table = table(sets = listOf(logged(0, reps = 9.0, rir = 2), logged(1, reps = 7.5, rir = null)),
            last = listOf(past(), past(reps = 7.0, rir = null)), deltas = listOf(SetDelta.UP, SetDelta.DOWN))
        assertEquals(LoggerSet("8", "1", null), table.rows[0].last)
        assertEquals(LoggerSet("9", "2", null, SetDelta.UP), table.rows[0].today)
        assertEquals(LoggerSet("7", null, null), table.rows[1].last)
        assertEquals(LoggerSet("7.5", null, null, SetDelta.DOWN), table.rows[1].today)
        assertNull(table.rows[2].last)
        assertEquals("Set 1. Last: 8 reps, RIR 1, 20 kg. Today: 9 reps, RIR 2, 20 kg, better than last time.", table.rows[0].spoken)
        assertEquals("Set 3. Last: none. Today: not logged.", table.rows[2].spoken)
    }

    @Test fun mixedLoadsShowOnlyWhereTheyDifferFromThePlan() {
        val table = table(sets = listOf(logged(0), logged(1, load = 22.5)), last = listOf(past(load = 17.5), past()))
        assertEquals(listOf("17.5 kg", null), table.rows.take(2).map { it.last!!.load })
        assertEquals(listOf(null, "22.5 kg"), table.rows.take(2).map { it.today!!.load })
    }

    @Test fun mixedUnitsAlwaysShow() {
        val table = table(unit = LoadUnit.LB, sets = listOf(logged(0, load = 20.0, unit = "lb"), logged(1, load = 45.0, unit = "stone")),
            last = listOf(past(load = 9.0, unit = LoadUnit.PLATES)))
        assertEquals("20 kg", table.plan.load)
        assertEquals("9 plates", table.rows[0].last!!.load)
        assertEquals("20 lb", table.rows[0].today!!.load)
        assertEquals("45?", table.rows[1].today!!.load)
    }

    @Test fun withoutAPlanLoadEveryLoadShows() {
        val table = table(row = planned.copy(plannedLoad = null, plannedUnit = null), sets = listOf(logged(0)), last = listOf(past()))
        assertEquals("–", table.plan.load)
        assertEquals("20 kg", table.rows[0].last!!.load)
        assertEquals("20 kg", table.rows[0].today!!.load)
        val substitute = table(row = planned.copy(substitutedFor = "other"), sets = listOf(logged(0)))
        assertEquals("–", substitute.plan.load)
        assertEquals("20 kg", substitute.rows[0].today!!.load)
        // A set without a load beside a plan that has one says so.
        assertEquals("no load", table(sets = listOf(logged(0, load = null))).rows[0].today!!.load)
    }

    @Test fun bodyweightAndTimed() {
        val table = table(row = planned.copy(plannedLoad = null, plannedUnit = "bodyweight"), unit = LoadUnit.BODYWEIGHT,
            sets = listOf(logged(0, reps = null, load = null, unit = "bodyweight", duration = 45),
                logged(1, load = 5.0, unit = "bodyweight")))
        assertEquals("BW", table.plan.load)
        assertEquals("45s", table.rows[0].today!!.value)
        assertNull(table.rows[0].today!!.load)
        assertEquals("BW+5", table.rows[1].today!!.load)
        assertEquals("Set 1. Today: 45 seconds, RIR 1, bodyweight.", table.rows[0].spoken)
    }

    @Test fun moreSetsThanPlanned() {
        val table = table(sets = List(4) { logged(it) })
        assertEquals(4, table.rows.size)
        assertEquals("9", table.rows[3].today!!.value)
    }

    @Test fun exerciseWithoutAPlan() {
        val table = table(row = SessionExerciseRow("r", "s", 0, "e", "Added"))
        assertEquals("–", table.plan.reps)
        assertEquals("–", table.plan.rir)
        assertEquals("–", table.plan.load)
        assertEquals("Plan: none", table.plan.spoken)
        assertEquals(1, table.rows.size)
    }

    @Test fun lastSessionAges() {
        val today = LocalDate.of(2026, 3, 31)
        assertNull(lastAge(null, today))
        assertEquals("today", lastAge(today, today))
        assertEquals("yesterday", lastAge(today.minusDays(1), today))
        assertEquals("4 days ago", lastAge(today.minusDays(4), today))
        assertEquals("30 days ago", lastAge(today.minusDays(30), today))
        assertEquals("Feb 28", lastAge(today.minusDays(31), today))
        assertEquals("Mar 1, 2025", lastAge(LocalDate.of(2025, 3, 1), today))
    }

    @Test fun upNextAndListSummaries() {
        assertEquals("20 kg, 3 sets of 6–10", upNextText(planned))
        assertEquals("3 sets, 20 kg", listPlanText(planned))
        val swapped = planned.copy(substitutedFor = "other")
        assertEquals("3 sets of 6–10", upNextText(swapped))
        assertEquals("3 sets", listPlanText(swapped))
        val bodyweight = planned.copy(plannedSets = 1, plannedLoad = null, plannedUnit = "bodyweight")
        assertEquals("BW, 1 set of 6–10", upNextText(bodyweight))
        assertEquals("1 set, BW", listPlanText(bodyweight))
        val added = SessionExerciseRow("r", "s", 0, "e", "Added")
        assertEquals("", upNextText(added))
        assertEquals("", listPlanText(added))
    }

    private fun listed(id: String, plannedSets: Int?, logged: Int) = ExerciseUi(planned.copy(id = id, plannedSets = plannedSets),
        List(logged) { logged(it) }, Prefill.StartLoad(null, LoadUnit.KG), SetSuggestion(null, LoadUnit.KG, null), null, null,
        List(logged) { SetDelta.NONE }, null)

    @Test fun exerciseListMarksFinishedCurrentAndTheRest() {
        val rows = exerciseListRows(listOf(listed("a", 2, 2), listed("b", 3, 1), listed("c", 3, 0)), "b")
        assertEquals(listOf("9  9", "2 sets left", "3 sets, 20 kg"), rows.map { it.summary })
        assertEquals(listOf(true, false, false), rows.map { it.finished })
        assertEquals(listOf(true, false, false), rows.map { it.dividerAfter })
        assertEquals("1. Press, done, 9  9", rows[0].spoken)
        assertEquals("2. Press, current, 2 sets left", rows[1].spoken)
        assertEquals("3. Press, 3 sets, 20 kg", rows[2].spoken)
    }

    @Test fun listShowsSetsLeftForAStartedExerciseThatIsNotOnScreen() {
        val rows = exerciseListRows(listOf(listed("a", 3, 2), listed("b", 3, 0), listed("c", null, 0)), "b")
        assertEquals(listOf("1 set left", "3 sets left", "20 kg"), rows.map { it.summary })
    }

    @Test fun noLineWhenFinishedOnesDoNotAllComeFirst() {
        val rows = exerciseListRows(listOf(listed("a", 1, 1), listed("b", 3, 0), listed("c", 1, 1)), "b")
        assertEquals(listOf(false, false, false), rows.map { it.dividerAfter })
        assertEquals(listOf(false), exerciseListRows(listOf(listed("a", 1, 1)), "a").map { it.dividerAfter })
    }
}
