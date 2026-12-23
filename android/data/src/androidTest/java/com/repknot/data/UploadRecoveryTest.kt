package com.repknot.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

/** Task 102: an upload whose reply is lost, and what a history refresh does before the retry. */
class UploadRecoveryTest {
    private val db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext,
        WorkoutDatabase::class.java).build()
    private val backend = FakeBackend()
    private val id = UUID.randomUUID().toString()
    private val setId = UUID.randomUUID().toString()

    @After fun close() { backend.close(); db.close() }

    private suspend fun finishOneWorkout() {
        db.logSet(id, setId, 32.5)
        db.sessions().finishAndRequestUpload(id, 1_000)
    }

    @Test fun aRequestedFirstUploadStaysPendingWhenHistoryAlreadyHasIt() = runBlocking {
        finishOneWorkout()
        val exercise = db.sessions().exercises(id).single()
        db.sessions().replaceCache(listOf(ServerSession(id, 1, "2026-10-31", "Push", revision = 1, clientRevision = 1,
            exercises = listOf(ServerSessionExercise(exercise.id, 0, exercise.exerciseId, exercise.exerciseName,
                sets = listOf(ServerSet(setId, 0, 32.5, "kg", 7.0, rir = 3)))))))
        assertEquals("finished", db.sessions().get(id)!!.status)
        assertEquals(listOf(id), db.sessions().pending().map { it.id })
    }

    @Test fun aLostReplyIsAcknowledgedByTheNextSync() = runBlocking {
        finishOneWorkout()
        val sync = SessionSync(backend.signedIn(), db.sessions(), db.reference())
        backend.loseNextReply = true
        assertTrue(runCatching { sync.refreshAndPush() }.isFailure)
        assertTrue(backend.has(id))
        sync.refreshAndPush()
        val row = db.sessions().get(id)!!
        assertEquals("pushed", row.status)
        assertEquals(1L, row.baseRevision)
    }

    @Test fun aLostReplyFollowedByAServerEditIsAConflictThatKeepsThePhonesSets() = runBlocking {
        finishOneWorkout()
        val sync = SessionSync(backend.signedIn(), db.sessions(), db.reference())
        backend.loseNextReply = true
        assertTrue(runCatching { sync.refreshAndPush() }.isFailure)
        backend.edit(id, "server note")
        sync.refreshAndPush()
        val row = db.sessions().get(id)!!
        assertEquals("conflict", row.status)
        assertNotNull(row.serverSnapshot)
        assertEquals(32.5, db.sessions().getSet(setId)!!.load!!, 0.0)
    }

    /** Task 103: app open and reconnect call the sync directly; its outcome must still be readable. */
    @Test fun aSyncNoScreenStartedPublishesARefusalAndClearsItOnSuccess() = runBlocking {
        finishOneWorkout()
        val sync = SessionSync(backend.signedIn(), db.sessions(), db.reference())
        backend.refuse = true
        assertTrue(runCatching { sync.refreshAndPush() }.isFailure)
        assertEquals(UploadFailure.REJECTED, sync.failure.value)
        backend.refuse = false
        sync.refreshAndPush()
        assertNull(sync.failure.value)
    }
}
