package com.repknot.data

import org.junit.Assert.assertEquals
import org.junit.Test

class RefusedUploadsTest {
    @Test fun onlyARefusalListsAWorkoutAndOnlySuccessClearsIt() {
        // Task 100: a refusal means retrying cannot help, so the workout may be discarded.
        val refused = refusedAfter(emptySet(), "a", UploadFailure.REJECTED)
        assertEquals(setOf("a"), refused)
        // Offline, signed out or an unknown error says nothing about the data: the listing stays.
        for (failure in listOf(UploadFailure.OFFLINE, UploadFailure.ACCOUNT, UploadFailure.OTHER)) {
            assertEquals(setOf("a"), refusedAfter(refused, "a", failure))
            assertEquals(setOf("a"), refusedAfter(refused, "b", failure))
        }
        assertEquals(setOf("a", "b"), refusedAfter(refused, "b", UploadFailure.REJECTED))
        assertEquals(emptySet<String>(), refusedAfter(refused, "a", null))
    }
}
