package com.repknot.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Task 103: what a finished sync leaves for Home and the logger to say. */
class UploadOutcomeTest {
    @Test fun aWorkoutPushFailureIsShownAsItIs() {
        for (failure in UploadFailure.entries) assertEquals(failure, lastFailure(true, failure))
    }

    @Test fun pushingEveryWorkoutClearsTheOldReason() = assertNull(lastFailure(true, null))

    @Test fun aSyncThatStoppedBeforeTheWorkoutsNeverSaysRefused() {
        assertEquals(UploadFailure.OTHER, lastFailure(false, UploadFailure.REJECTED))
        for (failure in listOf(UploadFailure.OFFLINE, UploadFailure.ACCOUNT, UploadFailure.OTHER))
            assertEquals(failure, lastFailure(false, failure))
    }
}
