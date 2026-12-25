package com.repknot.app

import com.repknot.app.PageAction.CHOOSE_VERSION
import com.repknot.app.PageAction.COPY
import com.repknot.app.PageAction.DISCARD_REFUSED
import com.repknot.app.PageAction.DONE
import com.repknot.app.PageAction.RETRY
import com.repknot.app.PageAction.UPLOAD
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutPageActionsTest {
    private data class Case(val status: String, val current: Boolean, val uploadRequested: Boolean, val refused: Boolean)

    private val statuses = listOf("in_progress", "finished", "pushed", "conflict", "conflict_deleted")
    private val flags = listOf(false, true)

    /** Every status, current or not, marked for upload or not, refused or not. */
    private val cases = statuses.flatMap { status ->
        flags.flatMap { current ->
            flags.flatMap { marked -> flags.map { refused -> Case(status, current, marked, refused) } }
        }
    }

    private fun expected(case: Case): Set<PageAction> = when (case.status) {
        "in_progress" -> emptySet()
        "finished" -> if (!case.current) setOfNotNull(COPY, DISCARD_REFUSED.takeIf { case.refused })
            // A refused current workout is discarded after Done, from its page (as before task 109).
            else if (case.uploadRequested) setOf(RETRY, DONE) else setOf(UPLOAD)
        "pushed" -> if (case.current) setOf(DONE) else setOf(COPY)
        else -> if (case.current) setOf(CHOOSE_VERSION) else setOf(CHOOSE_VERSION, COPY)
    }

    @Test fun everyStatusCurrentAndRefusedOffersItsOwnActions() {
        assertEquals(40, cases.size)
        cases.forEach { case ->
            assertEquals(case.toString(), expected(case),
                workoutPageActions(case.status, case.current, case.uploadRequested, case.refused))
        }
    }

    @Test fun theCurrentWorkoutHasNoCopyAndNoOtherCanBeClosed() {
        cases.forEach { case ->
            val actions = workoutPageActions(case.status, case.current, case.uploadRequested, case.refused)
            val closing = actions intersect setOf(UPLOAD, RETRY, DONE)
            if (case.current) assertEquals(case.toString(), false, COPY in actions || DISCARD_REFUSED in actions)
            else assertEquals(case.toString(), emptySet<PageAction>(), closing)
        }
    }
}
