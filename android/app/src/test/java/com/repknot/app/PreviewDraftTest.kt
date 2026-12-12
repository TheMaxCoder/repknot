package com.repknot.app

import com.repknot.data.SessionExerciseRow
import com.repknot.domain.LoadUnit
import com.repknot.domain.Prescription
import com.repknot.domain.Program
import com.repknot.domain.ProgramWorkout
import com.repknot.domain.TimePlan
import com.repknot.domain.timePlan
import org.junit.Assert.*
import org.junit.Test

class PreviewDraftTest {
    private val rows = List(3) { i -> SessionExerciseRow("row$i", "draft", i, "lift$i", "Lift $i",
        4, 6, 9, 1, 2, 12.0, "kg") }
    private val draft = PreviewDraft("p", "a", rows, mapOf(20 to TimePlan(listOf(2, 0, 1), 18, true),
        30 to TimePlan(listOf(3, 2, 2), 29, true)))

    private fun attach(original: List<SessionExerciseRow>, plans: Map<Int, TimePlan>): PreviewDraft {
        val request = PreviewDraft("p", "a", original)
        return requireNotNull(request.withEstimates(request, plans))
    }

    @Test fun invalidOptionsLeaveTheFullWorkout() {
        val valid = TimePlan(listOf(2, 0, 4), 20, true)
        fun reject(plan: TimePlan, original: List<SessionExerciseRow> = rows, limit: Int = 20) {
            val full = attach(original, mapOf(limit to plan))
            assertTrue("$limit: $plan", full.plans.isEmpty())
            assertSame(full, full.select(limit))
            assertEquals(original, full.rows)
        }
        for (limit in listOf(19, 21, 40, 60)) reject(valid.copy(minutes = 10), limit = limit)
        for (minutes in listOf(-1, 0, 21)) reject(valid.copy(minutes = minutes))
        reject(valid.copy(counts = emptyList()), emptyList())
        for (sets in listOf(null, -1, 0)) {
            reject(valid, listOf(rows[0], rows[1].copy(plannedSets = sets), rows[2]))
        }
        for (counts in listOf(listOf(2, 0), listOf(2, 0, 4, 0), listOf(2, -1, 4),
            listOf(2, 0, 5), listOf(1, 2, 3), listOf(0, 2, 3))) {
            reject(valid.copy(counts = counts))
        }
        reject(TimePlan(listOf(0), 1, false), listOf(rows.first().copy(plannedSets = 1)))
    }

    @Test fun filtersIndependentlyAndSnapshotsAcceptedCounts() {
        val counts = mutableListOf(2, 0, 4)
        val short = TimePlan(counts, 1, false)
        val long = TimePlan(listOf(4, 4, 4), 45, true)
        val full = attach(rows, mapOf(20 to short, 30 to short.copy(minutes = 31), 45 to long))
        counts.clear()
        assertEquals(mapOf(20 to short.copy(counts = listOf(2, 0, 4)), 45 to long), full.plans)
        assertEquals(listOf(2, 4), full.select(20).rows.map { it.plannedSets })
        assertSame(full, full.select(30))
    }

    @Test fun localTimePlansRoundTripAcrossWorkoutsAndBudgets() {
        val budgets = listOf(20, 30, 45)
        for (sets in listOf(listOf(1), listOf(2, 3, 1), listOf(5, 4, 3, 4, 2, 3))) {
            val exercises = sets.mapIndexed { i, count ->
                Prescription(i, "lift${i % 3}", "Lift ${i % 3}", count, 5 + i, 8 + i, i % 2, 2,
                    10.0 + i, if (i % 2 == 0) LoadUnit.KG else LoadUnit.LB)
            }
            val workout = ProgramWorkout("a", "A", 0, exercises)
            val program = Program("p", listOf(workout))
            val original = exercises.map { e ->
                SessionExerciseRow("row${e.position}", "draft", e.position, e.exerciseId, e.exerciseName,
                    e.sets, e.repMin, e.repMax, e.rirMin, e.rirMax, e.load, e.unit.name.lowercase())
            }
            val options = budgets.associateWith { limit ->
                requireNotNull(timePlan(workout, program, limit, emptyMap(), emptyMap(), emptyMap()))
            }
            val full = attach(original, options)
            assertEquals(options, full.plans)
            for ((limit, option) in options) {
                val selected = full.select(limit)
                assertEquals(option, selected.plan)
                assertTrue(selected.matches(program.id, workout.key))
                val kept = original.indices.filter { option.counts[it] > 0 }
                assertEquals(kept.mapIndexed { position, i ->
                    original[i].copy(position = position, plannedSets = option.counts[i])
                }, selected.rows)
                assertEquals(full, selected.select(null))
                assertSame(original, selected.select(null).rows)
                val edited = selected.edited(selected.rows.map { it.copy(plannedLoad = 15.0) })
                assertTrue(edited.plans.isEmpty())
                assertNull(edited.plan)
                budgets.forEach { assertSame(edited, edited.select(it)) }
            }
        }
    }

    @Test fun changingBudgetRestoresRemovedRowsAndPreservesDetails() {
        val short = draft.select(20)
        assertEquals(listOf(rows[0].copy(plannedSets = 2), rows[2].copy(position = 1, plannedSets = 1)), short.rows)
        assertEquals(draft.select(30).rows, short.select(30).rows)
        assertEquals(rows, short.select(null).rows)
        assertEquals(listOf(4, 4, 4), draft.rows.map { it.plannedSets })
    }

    @Test fun manualEditsAreNeverReplacedByAnOldOption() {
        val edited = draft.edited(draft.select(20).rows.reversed())
        assertEquals("p", edited.programId)
        assertEquals("a", edited.workoutKey)
        assertSame(edited, edited.select(30))
        assertNull(edited.plan)
    }

    @Test fun aSharedWorkoutKeyCannotCarryAnEditedPlanAcrossVersions() {
        val edited = draft.select(20).let { it.edited(it.rows.reversed()) }
        assertTrue(edited.matches("p", "a"))
        assertFalse(edited.matches("new", "a"))
        assertFalse(edited.matches(null, "a"))
        assertFalse(edited.matches("p", "b"))
    }

    @Test fun delayedEstimatesCannotReopenAStartedPreviewOrOverwriteEdits() {
        val request = draft.copy(plans = emptyMap())
        val closed: PreviewDraft? = null
        val edited = request.edited(rows.reversed())
        val reopened = request.copy()
        assertNull(closed.withEstimates(request, draft.plans))
        assertSame(edited, edited.withEstimates(request, draft.plans))
        assertSame(reopened, reopened.withEstimates(request, draft.plans))
        assertEquals(draft, request.withEstimates(request, draft.plans))
    }
}
