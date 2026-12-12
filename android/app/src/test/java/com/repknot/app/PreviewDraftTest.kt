package com.repknot.app

import com.repknot.data.SessionExerciseRow
import com.repknot.domain.TimePlan
import org.junit.Assert.*
import org.junit.Test

class PreviewDraftTest {
    private val rows = List(3) { i -> SessionExerciseRow("row$i", "draft", i, "lift$i", "Lift $i",
        4, 6, 9, 1, 2, 12.0, "kg") }
    private val draft = PreviewDraft("p", "a", rows, mapOf(20 to TimePlan(listOf(2, 0, 1), 18, true),
        30 to TimePlan(listOf(3, 2, 2), 29, true)))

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
