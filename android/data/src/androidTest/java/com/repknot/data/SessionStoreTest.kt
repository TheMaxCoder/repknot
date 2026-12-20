package com.repknot.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.repknot.domain.LoadUnit
import com.repknot.domain.Prescription
import com.repknot.domain.Program
import com.repknot.domain.ProgramWorkout
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class SessionStoreTest {
    private lateinit var db: WorkoutDatabase
    private val id = "00000000-0000-4000-a000-000000000001"
    private val setId = "00000000-0000-4000-a000-000000000002"
    @Before fun open() { db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, WorkoutDatabase::class.java).build() }
    @After fun close() = db.close()
    private fun exercise(id: String, name: String, vararg sets: ServerSet, position: Int = 0) =
        ServerSessionExercise(id, position, "$name-id", name, sets = sets.toList())
    private fun remote(revision: Long, client: Long? = null) = ServerSession(id, 42, "2026-10-31", "Push", "session note", revision, client,
        exercises = listOf(exercise("ex-remote", "Bench", ServerSet("00000000-0000-4000-a000-000000000003", 0, 32.5, "kg", 7.0, rir = 3, notes = "set note"))))
    private suspend fun edit(load: Double) = db.logSet(id, db.sessions().sets(id).firstOrNull()?.id ?: setId, load)

    @Test fun structuralEditsKeepSetsAndFinishedSessionsAreImmutable() = runBlocking {
        val dao = db.sessions()
        dao.put(draft(id))
        val a = SessionExerciseRow("a", id, 0, "a", "A", notes = "note")
        val b = SessionExerciseRow("b", id, 1, "b", "B")
        val c = SessionExerciseRow("c", id, 2, "c", "C")
        dao.putExercises(listOf(a, b, c))
        dao.putSets(listOf(SetRow("set-a", id, "a", 0, null, null, 8.0),
            SetRow("set-b", id, "b", 0, null, null, 8.0)))
        val revision = dao.get(id)!!.localRevision
        dao.moveExerciseTo("a", 2)
        assertEquals(listOf("b", "c", "a"), dao.exercises(id).map { it.id })
        assertEquals("a", dao.getSet("set-a")!!.sessionExerciseId)
        assertEquals(revision + 1, dao.get(id)!!.localRevision)
        val d = SessionExerciseRow("d", id, 0, "d", "D")
        dao.insertExercise(d, 1)
        assertEquals(listOf("b", "d", "c", "a"), dao.exercises(id).map { it.id })
        assertEquals(listOf(0, 1, 2, 3), dao.exercises(id).map { it.position })
        dao.removeExercise("b")
        assertNull(dao.getSet("set-b"))
        assertNotNull(dao.getSet("set-a"))
        dao.finish(id)
        val before = dao.snapshot(id)!!
        dao.moveExerciseTo("a", 0)
        dao.insertExercise(b, 0)
        dao.addExercise(b)
        dao.removeExercise("a")
        dao.substituteExercise("a", "x", "X")
        assertEquals(before, dao.snapshot(id))
    }

    @Test fun restChangesAreScopedToTheCurrentSetAndTravelOnlyOnUpload() = runBlocking {
        val dao = db.sessions()
        dao.put(draft(id))
        dao.putExercises(listOf(SessionExerciseRow("a", id, 0, "a", "A")))
        val first = SetRow("first", id, "a", 0, 10.0, "kg", 8.0, loggedAt = 1000, restTargetS = 120, restExtraS = 0)
        dao.saveSet(first)
        dao.recordRest(id, "first", 1000, 150, 30)
        assertEquals(first.copy(restTargetS = 150, restExtraS = 30), dao.getSet("first"))
        dao.recordRest(id, "first", 1000, 120, 0)
        assertEquals(first, dao.getSet("first"))
        dao.recordRest(id, "first", 1000, 180, 0)
        dao.saveSet(first.copy(id = "second", position = 1, loggedAt = 2000))
        val snapshot = dao.snapshot(id)!!
        dao.recordRest(id, "first", 1000, 150, 30)
        dao.recordRest(id, "second", 1999, 150, 30)
        assertEquals(snapshot, dao.snapshot(id))
        dao.finish(id)
        dao.recordRest(id, "second", 2000, 150, 30)
        assertTrue(dao.pending().isEmpty())
        dao.requestUpload(id)
        val sets = dao.snapshot(id)!!.pushPayload().exercises.single().sets
        assertEquals(listOf(180, 120), sets.map { it.restTargetS })
        assertEquals(listOf(0, 0), sets.map { it.restExtraS })
    }

    @Test fun aWorkoutStartedAndFinishedWithoutSetsStillUploads() = runBlocking {
        val workout = ProgramWorkout("push-1", "Push 1", 0, listOf(Prescription(0, "press-id", "DB press", 3, 8, 12, 1, 2, 25.0, LoadUnit.KG)))
        var next = 0
        val (row, exercises) = startRows(id, LocalDate.of(2026, 10, 31), Program("p1", listOf(workout)), workout) { "ex${next++}" }
        assertTrue(db.sessions().start(row, exercises))
        db.sessions().finish(id)
        assertEquals(0, db.sessions().pending().size)  // Upload not tapped yet
        assertEquals(1, db.sessions().requestUpload(id))
        assertEquals(listOf(id), db.sessions().pending().map { it.id })
    }

    @Test fun replacingAnExerciseWithLoggedSetsIsRefused() = runBlocking {
        edit(20.0)
        val exercise = db.sessions().exercises(id).single()
        val before = db.sessions().snapshot(id)!!
        db.sessions().substituteExercise(exercise.id, "row-id", "Row")
        assertEquals(before, db.sessions().snapshot(id))
        db.sessions().deleteSet(setId)
        db.sessions().substituteExercise(exercise.id, "row-id", "Row")
        assertEquals("Row", db.sessions().exercises(id).single().exerciseName)
    }

    @Test fun resumeReopensOnlyAFinishedWorkoutThatWasNeverUploaded() = runBlocking {
        edit(20.0); db.sessions().finishAt(id, 1000L)
        assertEquals(1, db.sessions().resume(id))
        val row = db.sessions().get(id)!!
        assertEquals("in_progress", row.status); assertNull(row.finishedAt)
        assertEquals(0, db.sessions().pending().size)
        assertTrue(db.sessions().discard(id))
        // Uploaded once (server number + base revision): it cannot be reopened.
        edit(20.0); db.sessions().finish(id); db.sessions().acknowledge(id, 1, 5, 42)
        assertEquals(0, db.sessions().resume(id)); assertEquals("pushed", db.sessions().get(id)!!.status)
    }
    @Test fun aRefusedWorkoutCanBeDiscardedOnlyWhileItsChangesAreUnuploaded() = runBlocking {
        // Task 100: in progress or already uploaded, nothing is deleted.
        edit(20.0)
        assertFalse(db.sessions().discardUnuploaded(id))
        db.sessions().finishAndRequestUpload(id, 1000L)
        db.sessions().acknowledge(id, db.sessions().get(id)!!.localRevision, 5, 42)
        assertFalse(db.sessions().discardUnuploaded(id))
        assertEquals("pushed", db.sessions().get(id)!!.status)
        // Finished with Upload requested but never acknowledged: the row, exercises and sets go.
        val other = "refused"
        db.sessions().put(draft(other).copy(status = "finished", localRevision = 2, pushedLocalRevision = 0, uploadRequested = true))
        db.sessions().putExercises(listOf(SessionExerciseRow("rx", other, 0, "press-id", "DB press")))
        db.sessions().putSets(listOf(SetRow("rs", other, "rx", 0, 20.0, "kg", 8.0, rir = 2)))
        assertTrue(db.sessions().discardUnuploaded(other))
        assertNull(db.sessions().get(other))
        assertTrue(db.sessions().exercises(other).isEmpty())
        assertTrue(db.sessions().sets(other).isEmpty())
        assertNotNull(db.sessions().get(id))
    }
    @Test fun acknowledgementDoesNotClearAnEditMadeDuringUpload() = runBlocking {
        edit(20.0); db.sessions().finish(id)
        val uploading = db.sessions().snapshot(id)!!.row.localRevision
        edit(22.5)
        db.sessions().acknowledge(id, uploading, 5, 42)
        val row = db.sessions().get(id)!!
        assertEquals(2L, row.localRevision); assertEquals(1L, row.pushedLocalRevision)
        assertEquals("finished", row.status); assertEquals(1, db.sessions().pending().size)
    }
    @Test fun refreshPreservesDraftAndRefreshesPushedWithoutResettingRevision() = runBlocking {
        edit(20.0); db.sessions().replaceCache(listOf(remote(5, 9)))
        assertEquals(20.0, db.sessions().sets(id).first().load!!, 0.0)
        db.sessions().finish(id); db.sessions().acknowledge(id, 1, 5, 42)
        db.sessions().replaceCache(listOf(remote(7, 9)))
        assertEquals(9L, db.sessions().get(id)!!.localRevision)
        assertEquals(32.5, db.sessions().sets(id).first().load!!, 0.0)
        assertEquals("set note", db.sessions().sets(id).first().notes)
        edit(35.0); assertEquals(10L, db.sessions().get(id)!!.localRevision)
    }
    @Test fun sharedUnchangedIsAdoptedButAnEditAfterSharingConflicts() = runBlocking {
        edit(20.0); db.sessions().shareSnapshot(id); db.sessions().finish(id)
        db.sessions().replaceCache(listOf(remote(2)))
        assertEquals("pushed", db.sessions().get(id)!!.status)
        assertEquals(32.5, db.sessions().sets(id).first().load!!, 0.0)
        db.sessions().put(draft(id)); edit(20.0); db.sessions().shareSnapshot(id); edit(25.0); db.sessions().finish(id)
        db.sessions().replaceCache(listOf(remote(2)))
        assertEquals("conflict", db.sessions().get(id)!!.status)
        assertEquals(25.0, db.sessions().sets(id).first().load!!, 0.0)
    }
    @Test fun keepMineUsesANewRevisionEvenAfterLostAcknowledgement() = runBlocking {
        edit(20.0); db.sessions().finish(id)
        db.sessions().conflict(id, remote(8, 1).json())
        db.sessions().keepMine(id, 8, 1)
        val row = db.sessions().get(id)!!
        assertEquals(2L, row.localRevision)
        assertEquals(8L, row.baseRevision)
        assertEquals("finished", row.status)
    }
    @Test fun adoptionKeepsServerIdsWithTheirContentsAfterReordering() = runBlocking {
        val first = ServerSet("first", 0, 20.0, "kg", 8.0)
        val second = ServerSet("second", 1, 40.0, "kg", 10.0)
        val bench = exercise("bench", "Bench", first, second)
        val row = exercise("row", "Row", position = 1)
        db.sessions().adopt(remote(2).copy(exercises = listOf(bench, row)), 0)
        db.sessions().adopt(remote(3).copy(exercises = listOf(row.copy(position = 0),
            bench.copy(position = 1, sets = listOf(second.copy(position = 0), first.copy(position = 1))))), 0)
        assertEquals(listOf("row", "bench"), db.sessions().exercises(id).map { it.id })
        val sets = db.sessions().sets(id)
        assertEquals(listOf("second", "first"), sets.map { it.id })
        assertEquals(listOf(40.0, 20.0), sets.map { it.load })
        assertTrue(sets.all { it.sessionExerciseId == "bench" })
        db.sessions().adopt(remote(4).copy(exercises = listOf(bench.copy(sets = listOf(first)))), 0)
        assertEquals(listOf("bench"), db.sessions().exercises(id).map { it.id })
        assertEquals(listOf("first"), db.sessions().sets(id).map { it.id })
    }
}
