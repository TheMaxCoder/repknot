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

    @Test fun planRowAndAnEmptyToday() {
        val table = table()
        assertEquals("kg", table.unit)
        assertEquals("3 × 6–10", table.plan.reps)
        assertEquals("1–2", table.plan.rir)
        assertEquals("20", table.plan.load)
        assertNull(table.last)
        assertEquals(listOf("–", "–", "–"), table.today.reps.map { it.text })
        assertEquals(listOf("–"), table.today.loads)
        assertEquals("Today: nothing logged", table.today.spoken)
    }

    @Test fun slotsCoverThePlanLastTimeAndToday() {
        assertEquals(3, table(last = listOf(past())).slots)
        assertEquals(4, table(last = List(4) { past() }).slots)
        assertEquals(5, table(sets = List(5) { logged(it) }, last = listOf(past())).slots)
        assertEquals(1, table(row = planned.copy(plannedSets = null)).slots)
    }

    @Test fun valuesLineUpBySetNumberAndCarryTheDelta() {
        val table = table(sets = listOf(logged(0, reps = 9.0, rir = 2), logged(1, reps = 7.5, rir = null)),
            last = listOf(past(), past(reps = 7.0, rir = null)), deltas = listOf(SetDelta.UP, SetDelta.DOWN))
        assertEquals(listOf("8", "7", "–"), table.last!!.reps.map { it.text })
        assertEquals(listOf("1", "–", "–"), table.last!!.rir)
        assertEquals(listOf(LoggerCell("9", SetDelta.UP), LoggerCell("7.5", SetDelta.DOWN), LoggerCell("–")), table.today.reps)
        assertEquals("Today: set 1, 9 reps, RIR 2, 20 kg, better than last time; set 2, 7.5 reps, 20 kg, below last time", table.today.spoken)
    }

    @Test fun oneLoadWhenShared_otherwiseEachInOrder() {
        assertEquals(listOf("20"), table(sets = listOf(logged(0), logged(1))).today.loads)
        assertEquals(listOf("20", "22.5"), table(sets = listOf(logged(0), logged(1, load = 22.5))).today.loads)
        assertEquals(listOf("20", "45 lb"), table(sets = listOf(logged(0), logged(1, load = 45.0, unit = "lb"))).today.loads)
    }

    @Test fun anotherUnitCarriesItsOwn() {
        val table = table(unit = LoadUnit.LB, last = listOf(past(load = 9.0, unit = LoadUnit.PLATES)))
        assertEquals("lb", table.unit)
        assertEquals("20 kg", table.plan.load)
        assertEquals(listOf("9p"), table.last!!.loads)
    }

    @Test fun bodyweightTimedAndSubstitute() {
        val bodyweight = table(row = planned.copy(plannedLoad = null, plannedUnit = "bodyweight"), unit = LoadUnit.BODYWEIGHT,
            sets = listOf(logged(0, reps = null, load = null, unit = "bodyweight", duration = 45)))
        assertEquals("Load", bodyweight.unit)
        assertEquals("BW", bodyweight.plan.load)
        assertEquals(listOf("BW"), bodyweight.today.loads)
        assertEquals("45s", bodyweight.today.reps.first().text)
        assertEquals("–", table(row = planned.copy(substitutedFor = "other")).plan.load)
    }

    @Test fun exerciseWithoutAPlan() {
        val table = table(row = SessionExerciseRow("r", "s", 0, "e", "Added"))
        assertEquals("–", table.plan.reps)
        assertEquals("–", table.plan.rir)
        assertEquals("–", table.plan.load)
    }
}
