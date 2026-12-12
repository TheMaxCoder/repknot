package com.repknot.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.repknot.domain.LoadUnit
import com.repknot.domain.Prescription
import com.repknot.domain.Program
import com.repknot.domain.ProgramWorkout
import com.repknot.domain.todaysWorkout
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class OfflineReconnectTest {
    private lateinit var db: WorkoutDatabase

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext,
            WorkoutDatabase::class.java).build()
    }

    @After fun close() = db.close()

    @Test fun reconnectPreservesShortenedWorkoutAndAdvancesRotationOnlyOnFinish() = runBlocking {
        val dao = db.sessions()
        val press = Prescription(0, "press", "Press", 3, 8, 12, 1, 2, 20.0, LoadUnit.KG)
        val pull = Prescription(0, "row", "Row", 3, 8, 12, 1, 2, 25.0, LoadUnit.KG)
        val first = ProgramWorkout("a", "A", 0, listOf(press))
        val second = ProgramWorkout("b", "B", 1, listOf(pull, press.copy(position = 1)))
        val original = Program("v1", listOf(first, second))
        val current = Program("v2", original.workouts, setOf(original.id, "v2"))
        val prior = ServerSession("prior", 1, "2026-04-01", first.name, revision = 1,
            programId = original.id, programWorkoutKey = first.key,
            exercises = listOf(ServerSessionExercise("prior-ex", 0, press.exerciseId, press.exerciseName,
                sets = listOf(ServerSet("prior-set", 0, 20.0, "kg", 9.0)))))
        val cache = listOf(prior)
        dao.replaceCache(cache)
        val priorSets = dao.sets(prior.id)
        assertEquals(prior.setRows(), priorSets)
        assertEquals(second, todaysWorkout(current, dao.history()))

        val edited = second.copy(exercises = listOf(pull.copy(sets = 1, load = 15.0)))
        val (row, exercises) = startRows("local", LocalDate.of(2026, 4, 3), current, edited) { "local-ex" }
        assertTrue(dao.start(row, exercises))
        val set = SetRow("local-set", row.id, exercises.single().id, 0, 15.0, "kg", 10.0)
        dao.saveSet(set)

        suspend fun assertState(expected: SessionSnapshot, next: ProgramWorkout) {
            assertEquals(expected, dao.snapshot(row.id))
            assertEquals(priorSets, dao.sets(prior.id))
            assertFalse(expected.row.uploadRequested)
            assertTrue(dao.pending().isEmpty())
            val history = dao.history()
            assertEquals(listOf(prior.id, row.id), history.map { it.id })
            assertEquals(next, todaysWorkout(current, history))
        }

        val active = dao.snapshot(row.id)!!
        assertEquals("in_progress", active.row.status)
        assertEquals(1, active.exercises.single().plannedSets)
        assertEquals(15.0, active.exercises.single().plannedLoad!!, 0.0)
        assertEquals(listOf(set), active.sets)
        assertState(active, second)
        dao.replaceCache(cache)
        assertState(active, second)

        dao.finish(row.id)
        val finished = dao.snapshot(row.id)!!
        assertEquals("finished", finished.row.status)
        assertEquals(active.exercises, finished.exercises)
        assertEquals(active.sets, finished.sets)
        assertState(finished, first)
        repeat(2) {
            dao.replaceCache(cache)
            assertState(finished, first)
        }
    }
}
