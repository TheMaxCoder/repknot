package com.repknot.app

import com.repknot.data.SessionRow
import com.repknot.data.UploadFailure
import org.junit.Assert.*
import org.junit.Test

class PendingUploadsTest {
    private fun row(id: String, status: String = "finished", local: Long = 2, pushed: Long = 1, upload: Boolean = true) =
        SessionRow(id, "2026-01-01", "", null, status, local, pushed, null, null, null, null, uploadRequested = upload)

    @Test fun homeCountsOnlyFinishedRequestedWorkoutsWithUnuploadedChangesThatAreNotOpen() {
        // F044: the row lists workouts not yet uploaded until they upload.
        assertTrue(waitingToUpload(row("a"), null))
        assertFalse(waitingToUpload(row("a"), "a"))                     // open in the logger
        assertFalse(waitingToUpload(row("a", status = "in_progress"), null))
        assertFalse(waitingToUpload(row("a", status = "pushed"), null))
        assertFalse(waitingToUpload(row("a", status = "conflict"), null))
        assertFalse(waitingToUpload(row("a", upload = false), null))    // Upload never requested
        assertFalse(waitingToUpload(row("a", local = 1, pushed = 1), null)) // uploaded: the row disappears
    }

    @Test fun theRowCountsWaitingWorkoutsKeepsWhyAndPointsAtARefusedOne() {
        val rows = listOf(row("a"), row("b"), row("c", status = "pushed"), row("open"))
        assertEquals(PendingUploads(2, UploadFailure.OFFLINE, false, null),
            pendingUploads(rows, "open", UploadFailure.OFFLINE, false, emptySet()))
        // Task 100: a refused workout that is still waiting is the one Home's row opens.
        assertEquals("b", pendingUploads(rows, "open", UploadFailure.REJECTED, false, setOf("b")).refusedId)
        // A refused id that no longer waits (uploaded, discarded or open) is not offered.
        assertNull(pendingUploads(rows, "open", UploadFailure.REJECTED, false, setOf("c", "open")).refusedId)
        assertEquals(PendingUploads(), pendingUploads(emptyList(), null, null, false, emptySet()))
    }

    /** Task 102: after Done, a conflict is reachable only if Home hears of it. */
    @Test fun aConflictedWorkoutThatIsNotOpenIsReported() {
        for (status in listOf("conflict", "conflict_deleted")) {
            val rows = listOf(row("old", status = status), row("open", status = "in_progress"))
            assertEquals(status, "old", pendingUploads(rows, "open", null, false, emptySet()).conflictId)
            assertNull("the logger shows its own", pendingUploads(rows, "old", null, false, emptySet()).conflictId)
        }
    }
}
