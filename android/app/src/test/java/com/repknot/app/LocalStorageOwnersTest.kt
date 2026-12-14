package com.repknot.app

import com.repknot.data.CloudState
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalStorageOwnersTest {
    @get:Rule val directory = TemporaryFolder()
    private val context = QuestionContext("session", "row", "exercise")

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

    @Test fun quickInputReloadAndFailureRetainPriorItems() = runBlocking {
        val store = QuickInputStore(directory.root)
        val owner = QuickInputOwner(store, context, QuickInputCategory.Idea, this, Dispatchers.Unconfined)
        owner.load()
        yield()
        assertEquals(emptyList<QuickInput>(), owner.state.items)
        var saved = false
        owner.save("Synthetic idea") { saved = true }
        yield()
        assertTrue(saved)
        val item = owner.state.items!!.single()
        val reopened = QuickInputOwner(store, context, QuickInputCategory.Idea, this, Dispatchers.Unconfined)
        reopened.load()
        yield()
        assertEquals(listOf(item), reopened.state.items)
        File(directory.root, "app-ideas.v1").writeBytes(byteArrayOf(1))
        reopened.load()
        yield()
        assertTrue(reopened.state.failed)
        assertEquals(listOf(item), reopened.state.items)
        owner.close()
        reopened.close()
    }
}
