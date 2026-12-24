package com.repknot.app

import com.repknot.data.CloudState
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class LocalStorageOwnersTest {
    @Test fun reviewDeniesMissingOrDifferentBinding() {
        val signedIn = CloudState.SignedIn("", "owner")
        assertFalse(reviewAccess(CloudState.Loading, "owner"))
        assertFalse(reviewAccess(signedIn, null))
        assertFalse(reviewAccess(signedIn, "other"))
        assertFalse(reviewAccess(CloudState.SignedIn("", ""), ""))
        assertTrue(reviewAccess(signedIn, "owner"))
    }

    @Test fun deniedReviewNeverReadsHistory() = runBlocking {
        var read = false
        var state = LocalReviewState()
        LocalWorkoutReviewOwner(flowOf(CloudState.SignedIn("", "owner")), { null }, { flowOf(Unit) },
            { read = true; null }).observe { state = it }
        assertFalse(read)
        assertNotNull(state.message)
    }
}
