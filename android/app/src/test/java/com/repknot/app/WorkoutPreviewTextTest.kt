package com.repknot.app

import com.repknot.domain.LoadUnit
import com.repknot.domain.PastSet
import com.repknot.domain.Prefill
import com.repknot.domain.Prescription
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutPreviewTextTest {
    private val prescription = Prescription(0, "id", "Press", 3, 8, 12, 1, 2, 25.0, LoadUnit.KG)
    private fun set(position: Int, load: Double? = 25.0, unit: LoadUnit = LoadUnit.KG,
                    reps: Double? = 10.0, seconds: Int? = null, rir: Int? = 1) =
        PastSet(position, load, unit, reps, seconds, rir)

    @Test fun planShowsBoundsAndUnits() {
        assertEquals(PreviewValues("3 × 8–12", "1–2", "25 kg"), previewPlan(prescription))
        assertEquals(PreviewValues("3 × 12", "–", "7.5 lb"), previewPlan(prescription.copy(repMin = null, rirMin = null, rirMax = null, load = 7.5, unit = LoadUnit.LB)))
        assertEquals(PreviewValues("3 × –", "1", "12p"), previewPlan(prescription.copy(repMin = null, repMax = null, rirMax = null, load = 12.0, unit = LoadUnit.PLATES)))
        assertEquals("bodyweight", previewPlan(prescription.copy(load = null, unit = LoadUnit.BODYWEIGHT)).load)
        assertEquals("5 bodyweight", previewPlan(prescription.copy(load = 5.0, unit = LoadUnit.BODYWEIGHT)).load)
        assertEquals("–", previewPlan(prescription.copy(load = null)).load)
    }

    @Test fun sessionPlanLoadHidesASubstitutesInheritedLoad() {
        assertEquals("25 kg", sessionPlanLoad(25.0, "kg", substituted = false))
        assertEquals("12p", sessionPlanLoad(12.0, "plates", substituted = false))
        assertEquals("bodyweight", sessionPlanLoad(null, "bodyweight", substituted = false))
        assertEquals("7.5", sessionPlanLoad(7.5, null, substituted = false))
        assertEquals(null, sessionPlanLoad(null, "kg", substituted = false))
        // The slot's load belongs to the exercise that was replaced.
        assertEquals(null, sessionPlanLoad(25.0, "kg", substituted = true))
        assertEquals(null, sessionPlanLoad(null, "bodyweight", substituted = true))
    }

    private fun last(vararg sets: PastSet) = previewLast(Prefill.Previous("s", sets.toList()))
    private fun lastLoad(vararg loads: Pair<Double?, LoadUnit>) =
        PreviewValues(loads.joinToString(", ") { "10" }, loads.joinToString(", ") { "1" }, "") to
            loads.mapIndexed { i, (load, unit) -> set(i + 1, load = load, unit = unit) }.toTypedArray()

    private fun assertLastLoad(expected: String, vararg loads: Pair<Double?, LoadUnit>) {
        val (row, sets) = lastLoad(*loads)
        assertEquals(row.copy(load = expected), last(*sets))
    }

    @Test fun lastPreservesAllValuesAndPositions() {
        assertEquals(PreviewValues("10, 30 s, 8.5 / 20 s", "1, –, 0", "25 kg"),
            last(set(1), set(2, reps = null, seconds = 30, rir = null), set(3, reps = 8.5, seconds = 20, rir = 0)))
    }

    @Test fun lastIsAbsentWithoutSets() {
        assertEquals(null, previewLast(Prefill.StartLoad(null, LoadUnit.KG)))
        assertEquals(null, last())
    }

    @Test fun equalLoadsShowTheLoadOnce() {
        assertLastLoad("25 kg", 25.0 to LoadUnit.KG, 25.0 to LoadUnit.KG)
        assertLastLoad("12p", 12.0 to LoadUnit.PLATES, 12.0 to LoadUnit.PLATES)
        assertLastLoad("bodyweight", null to LoadUnit.BODYWEIGHT, null to LoadUnit.BODYWEIGHT)
        assertLastLoad("–", null to LoadUnit.KG, null to LoadUnit.KG)
    }

    @Test fun differentLoadsInOneUnitShareTheUnit() {
        assertLastLoad("7, 7, 6p", 7.0 to LoadUnit.PLATES, 7.0 to LoadUnit.PLATES, 6.0 to LoadUnit.PLATES)
        assertLastLoad("25, 25, 22.5 kg", 25.0 to LoadUnit.KG, 25.0 to LoadUnit.KG, 22.5 to LoadUnit.KG)
        assertLastLoad("50, 45, 50 lb", 50.0 to LoadUnit.LB, 45.0 to LoadUnit.LB, 50.0 to LoadUnit.LB)
    }

    @Test fun mixedUnitsMissingLoadsAndBodyweightListEachLoad() {
        assertLastLoad("25 kg, 25 lb, bodyweight", 25.0 to LoadUnit.KG, 25.0 to LoadUnit.LB, null to LoadUnit.BODYWEIGHT)
        assertLastLoad("25 kg, –, 20 kg", 25.0 to LoadUnit.KG, null to LoadUnit.KG, 20.0 to LoadUnit.KG)
        assertLastLoad("5 bodyweight, 10 bodyweight", 5.0 to LoadUnit.BODYWEIGHT, 10.0 to LoadUnit.BODYWEIGHT)
        assertLastLoad("bodyweight, 5 bodyweight", null to LoadUnit.BODYWEIGHT, 5.0 to LoadUnit.BODYWEIGHT)
    }

    @Test fun mixedLoadsKeepEverySetInPosition() {
        assertEquals(PreviewValues("8, –, 12", "0, –, 2", "20, 25, 20 kg"),
            last(set(1, load = 20.0, reps = 8.0, rir = 0), set(2, reps = null, rir = null), set(3, load = 20.0, reps = 12.0, rir = 2)))
    }

    @Test fun datesAreCompactAndUnambiguous() {
        val today = LocalDate.of(2026, 11, 1)
        assertEquals("–", previewDate(null, today))
        assertEquals("today", previewDate(today, today))
        for (days in 1L..6L) assertEquals("${days}d ago", previewDate(today.minusDays(days), today))
        assertEquals("Oct 25", previewDate(today.minusDays(7), today))
        assertEquals("Dec 31, 2025", previewDate(LocalDate.of(2025, 12, 31), today))
        assertEquals("Nov 2", previewDate(today.plusDays(1), today))
        assertEquals("Jan 1, 2027", previewDate(LocalDate.of(2027, 1, 1), today))
    }
}
