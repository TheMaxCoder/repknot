package com.repknot.app

import com.repknot.data.SessionExerciseRow
import com.repknot.data.SessionRow
import com.repknot.data.SessionSnapshot
import com.repknot.data.SetRow
import com.repknot.domain.ExerciseTrend
import com.repknot.domain.LoadUnit
import com.repknot.domain.TopSet
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ExercisePageModelTest {
    private val start = LocalDate.of(2026, 10, 5)

    private fun point(n: Int, load: Double?, reps: Double?, seconds: Int? = null, light: Boolean = false) =
        TopSet("s$n", start.plusWeeks(n.toLong()), load, reps, seconds, light)

    private fun trend(vararg points: TopSet, unit: LoadUnit = LoadUnit.KG, best: Int = 0, at: Int = 1) =
        ExerciseTrend(unit, points.toList(), points[best], points.last(), at,
            points.filterNot { it.light }.takeLast(at).firstOrNull()?.date)

    @Test fun theStuckLineNeedsTwoSessionsAtTheLoad() {
        val stuck = trend(point(0, 90.0, 6.0), point(1, 92.5, 5.0), point(2, 92.5, 6.0), at = 2)
        assertEquals(AtLoad("92.5 kg", 2, start.plusWeeks(1)), atLoad(stuck))
        assertNull(atLoad(stuck.copy(atLoadSessions = 1)))
        // A light day after it does not change the load it stands at.
        val rested = trend(point(0, 14.0, 9.0), point(1, 14.0, 9.0), point(2, 9.0, 12.0, light = true),
            unit = LoadUnit.PLATES, at = 2)
        assertEquals(AtLoad("14p", 2, start), atLoad(rested))
        assertNull(atLoad(trend(point(0, null, 8.0), unit = LoadUnit.BODYWEIGHT).copy(atLoadSessions = 0, atLoadSince = null)))
    }

    @Test fun theChartShowsTheLastTwelveLoadsWithTheirRepsAndTheBestOne() {
        val points = (0..13).map { point(it, 80.0 + it, (10 - it % 3).toDouble()) }.toTypedArray()
        val chart = exerciseChart(trend(*points, best = 13))!!
        assertEquals(ChartValue.LOAD to ChartValue.REPS, chart.line to chart.marks)
        assertEquals((2..13).map { 80.0 + it }, chart.points.map { it.value })
        assertEquals("9", chart.points.last().mark)
        assertEquals(listOf(true), chart.points.filter { it.best }.map { it.value == 93.0 })
        // A light day is not compared, so it is not drawn; a session before it is.
        val rested = exerciseChart(trend(*points, point(14, 40.0, 12.0, light = true)))!!
        assertEquals(chart.points.map { it.value }, rested.points.map { it.value })
        // A best older than the chart is not marked.
        assertTrue(exerciseChart(trend(*points, best = 0))!!.points.none { it.best })
    }

    @Test fun timedSetsCountSecondsAndSetsWithoutALoadDrawTheirReps() {
        val held = exerciseChart(trend(point(0, 10.0, null, 30), point(1, 10.0, null, 45), best = 1))!!
        assertEquals(ChartValue.LOAD to ChartValue.SECONDS, held.line to held.marks)
        assertEquals(listOf("30", "45"), held.points.map { it.mark })
        val plank = exerciseChart(trend(point(0, null, null, 40), unit = LoadUnit.BODYWEIGHT))!!
        assertEquals(ChartValue.SECONDS to ChartValue.SECONDS, plank.line to plank.marks)
        val dips = exerciseChart(trend(point(0, null, 8.0), point(1, null, 9.5), unit = LoadUnit.BODYWEIGHT))!!
        assertEquals(ChartValue.REPS to ChartValue.REPS, dips.line to dips.marks)
        assertEquals(listOf(8.0, 9.5), dips.points.map { it.value })
        assertEquals("9.5", dips.points.last().mark)
        assertNull(exerciseChart(trend(point(0, null, null), unit = LoadUnit.BODYWEIGHT)))
    }

    @Test fun aTopSetSplitsIntoLoadUnitAndAmount() {
        assertEquals(TopSetParts("92.5", "kg", "7", null), topSetParts(point(0, 92.5, 7.0), LoadUnit.KG))
        assertEquals(TopSetParts("14p", null, "15", null), topSetParts(point(0, 14.0, 15.0), LoadUnit.PLATES))
        assertEquals(TopSetParts(null, null, "12", null), topSetParts(point(0, null, 12.0), LoadUnit.BODYWEIGHT))
        assertEquals(TopSetParts("20", "lb", null, "30"), topSetParts(point(0, 20.0, null, 30), LoadUnit.LB))
    }

    private fun session(id: String, day: Int, vararg sets: SetRow, light: Boolean = false, source: String? = null,
                        exercise: String = "squat"): SessionSnapshot {
        val row = SessionRow(id, start.plusDays(day.toLong()).toString(), "2026-10-05 - Legs", "session note", "pushed", 0,
            0, null, null, null, null, light = light, source = source)
        val slot = SessionExerciseRow("$id-e", id, 0, exercise, "Squat", notes = "belt on")
        return SessionSnapshot(row, listOf(slot), sets.map { it.copy(sessionId = id, sessionExerciseId = "$id-e") })
    }

    private fun set(position: Int, load: Double?, unit: String?, reps: Double? = 6.0, note: String? = null) =
        SetRow("set-$position-$load-$unit", "", "", position, load, unit, reps, rir = 1, notes = note)

    @Test fun everyRecordedSetIsListedInAllUnitsWithImportedNotesHidden() {
        val kilos = session("new", 7, set(1, 92.5, "kg"), set(0, 92.5, "kg", note = "easy"))
        val imported = session("old", 0, set(0, 40.0, null), set(1, 200.0, "lb"), source = "import", light = true)
        val other = session("other", 3, set(0, 10.0, "kg"), exercise = "curl")
        val empty = session("empty", 2)
        val listed = exerciseSessions(completedHistory(listOf(imported, other, empty, kilos)), "squat")
        assertEquals(listOf("new", "old"), listed.map { it.id })
        assertEquals(listOf(SetLine(1, "92.5 kg", 6.0, null, 1, "easy"), SetLine(2, "92.5 kg", 6.0, null, 1, null)),
            listed[0].sets)
        assertEquals(listOf("belt on"), listed[0].notes)
        assertEquals(listOf("40 (unit unknown)", "200 lb"), listed[1].sets.map { it.load })
        assertEquals(emptyList<String>(), listed[1].notes)
        assertTrue(listed[1].light)
        assertEquals("Legs", listed[1].title)
    }
}
