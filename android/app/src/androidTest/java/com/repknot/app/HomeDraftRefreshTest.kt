package com.repknot.app

import android.content.Context
import android.content.ContextWrapper
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import com.repknot.data.*
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test

/** Home's draft against a real database (tasks 058, 059 and 109). */
class HomeDraftRefreshTest {
    private val monday = LocalDate.of(2026, 11, 16)

    @Test fun aNewVersionOrDayDropsTheDraftAndStartStoresWhatHomeShows() = runBlocking {
        var day = monday
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, WorkoutDatabase::class.java).build()
        val settings = AppSettings(object : ContextWrapper(context) {
            override fun getSharedPreferences(name: String, mode: Int) =
                super.getSharedPreferences("home_draft_test", mode)
        })
        val ref = db.reference()
        val current = object : CurrentSession {
            private var value: String? = null
            override fun get() = value
            override fun set(id: String?) { value = id }
        }
        val vm = WorkoutViewModel(db.sessions(), ref, SessionSync(CloudAccount("", ""), db.sessions(), ref),
            current, settings, today = { day })
        suspend fun home(matching: (WorkoutUiState.Home) -> Boolean) = withTimeout(10000) {
            vm.state.first { it is WorkoutUiState.Home && matching(it) } as WorkoutUiState.Home
        }
        try {
            suspend fun publish(version: Int) = db.withTransaction {
                ref.deletePrescriptions()
                ref.deleteWorkouts()
                ref.deletePrograms()
                ref.insertPrograms(listOf(ProgramRow("p$version", "rotation", "Program", version, "2025-01-01", null, true)))
                ref.insertWorkouts(listOf(ProgramWorkoutRow("w$version", "p$version", "a", "Day $version", 0, null)))
                ref.insertPrescriptions(listOf("lift", "row").mapIndexed { i, exercise ->
                    ProgramExerciseRow("r$i$version", "w$version", i, exercise, 3, 6, 8, 1, 2, 120, 180, 10.0, "kg", null)
                })
            }
            ref.insertExercises(listOf(ExerciseRow("lift", "lift", "Lift", "kg", false), ExerciseRow("row", "row", "Row", "kg", false)))
            publish(1)
            vm.edit(home { it.week.programId == "p1" }.workout!!)
            home { it.editing }
            vm.removeExercise("a:0")
            val edited = home { it.workout?.edited == true }.workout!!
            assertEquals(listOf("Row"), edited.rows.map { it.exerciseName })

            publish(2)
            val refreshed = home { it.week.programId == "p2" }
            assertFalse("The editor closes with its draft", refreshed.editing)
            assertFalse(refreshed.workout!!.edited)
            assertEquals("Day 2", refreshed.workout.name)
            assertEquals(R.string.home_program_changed, withTimeout(10000) { vm.error.first { it != null } })

            // A tap queued from the old screen starts nothing; the next action proves it has run.
            vm.start(edited)
            vm.select("a")
            val picked = home { it.picked == "a" }
            assertTrue(db.sessions().allSnapshots().isEmpty())

            vm.edit(picked.workout!!)
            val yesterday = home { it.editing }.workout!!
            day = monday.plusDays(1)
            vm.refreshDate()
            val next = home { it.week.plan.today == day }
            assertFalse(next.editing)
            assertNull(next.picked)
            assertNull("A new day needs no message", vm.error.value)
            vm.start(yesterday)
            vm.select("a")
            val again = home { it.picked == "a" }
            assertTrue(db.sessions().allSnapshots().isEmpty())

            vm.edit(again.workout!!)
            home { it.editing }
            vm.moveExerciseTo("a:1", 0)
            vm.closeEditor()
            val moved = home { !it.editing && it.workout?.edited == true }.workout!!
            vm.start(moved)
            val session = withTimeout(10000) { vm.state.first { it is WorkoutUiState.Session } as WorkoutUiState.Session }
            assertEquals(listOf("Row", "Lift"), session.exercises.map { it.row.exerciseName })
            assertEquals("p2" to "a", session.row.programId to session.row.programWorkoutKey)
            assertEquals(day.toString(), session.row.performedOn)
            assertEquals("p2", session.week?.programId)
            // The server takes only real ids, never the ones Home compares screens by.
            session.exercises.forEach { UUID.fromString(it.row.id) }
        } finally {
            vm.viewModelScope.coroutineContext.job.cancelAndJoin()
            db.close()
            context.deleteSharedPreferences("home_draft_test")
        }
    }

    /** What was tapped can be out of date by the time the action lock is free (task 109). */
    @Test fun aQueuedReorderCannotBringBackResetRows() = queuedTaps {
        vm.edit(home { true }.workout!!)
        home { it.editing }
        vm.removeExercise("a:0")
        vm.closeEditor()
        val edited = home { !it.editing && it.workout?.edited == true }.workout!!
        // Reorder is tapped before the Reset ahead of it has reached the card.
        vm.resetDraft()
        vm.edit(edited)
        assertEquals(listOf("Lift", "Row"), home { it.editing }.workout!!.rows.map { it.exerciseName })
    }

    @Test fun startLooksAgainBeforeItWrites() = queuedTaps {
        // Midnight passes while Start reads: nothing is stored for the day that ended.
        val beforeMidnight = home { true }.workout!!
        val nextDay = monday.plusDays(1)
        whileReading = { day = nextDay }
        vm.start(beforeMidnight)
        state { it is WorkoutUiState.Session || it is WorkoutUiState.Home && it.week.plan.today == nextDay }
        vm.select("a")  // runs after Start, so its pick showing means Start is over
        state { it is WorkoutUiState.Session || it is WorkoutUiState.Home && it.picked == "a" }
        assertTrue("Start stored the day that ended", db.sessions().allSnapshots().isEmpty())

        // A sync publishes a new version while Start reads.
        val tuesday = home { it.picked == "a" }.workout!!
        whileReading = { publish(2) }
        vm.start(tuesday)
        withTimeout(10000) { combine(vm.state, vm.error) { state, error -> state is WorkoutUiState.Session || error != null }.first { it } }
        assertTrue("Start stored the replaced version", db.sessions().allSnapshots().isEmpty())
        assertEquals(R.string.home_program_changed, vm.error.value)
    }

    /** A view model on a two-exercise program; [Queued.whileReading] runs once inside Start's reads. */
    private fun queuedTaps(block: suspend Queued.() -> Unit) = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, WorkoutDatabase::class.java).build()
        val queued = Queued(db, context)
        try {
            queued.seed()
            queued.block()
        } finally {
            queued.vm.viewModelScope.coroutineContext.job.cancelAndJoin()
            db.close()
            context.deleteSharedPreferences("home_guard_test")
        }
    }

    private inner class Queued(val db: WorkoutDatabase, context: Context) {
        var day = monday
        var whileReading: suspend () -> Unit = {}
        private val ref = db.reference()
        // Home's state comes from the observed rows, so only Start and Reorder read them this way.
        private val sessions = object : SessionDao by db.sessions() {
            override suspend fun allSessions(): List<SessionRow> {
                val change = whileReading
                whileReading = {}
                change()
                return db.sessions().allSessions()
            }
        }
        private val current = object : CurrentSession {
            private var value: String? = null
            override fun get() = value
            override fun set(id: String?) { value = id }
        }
        val vm = WorkoutViewModel(sessions, ref, SessionSync(CloudAccount("", ""), db.sessions(), ref), current,
            AppSettings(object : ContextWrapper(context) {
                override fun getSharedPreferences(name: String, mode: Int) =
                    super.getSharedPreferences("home_guard_test", mode)
            }), today = { day })

        suspend fun state(matching: (WorkoutUiState) -> Boolean) = withTimeout(10000) { vm.state.first(matching) }
        suspend fun home(matching: (WorkoutUiState.Home) -> Boolean) =
            state { it is WorkoutUiState.Home && matching(it) } as WorkoutUiState.Home

        suspend fun seed() {
            ref.insertExercises(listOf(ExerciseRow("lift", "lift", "Lift", "kg", false), ExerciseRow("row", "row", "Row", "kg", false)))
            publish(1)
        }

        suspend fun publish(version: Int) = db.withTransaction {
            ref.deletePrescriptions()
            ref.deleteWorkouts()
            ref.deletePrograms()
            ref.insertPrograms(listOf(ProgramRow("p$version", "rotation", "Program", version, "2025-01-01", null, true)))
            ref.insertWorkouts(listOf(ProgramWorkoutRow("w$version", "p$version", "a", "Day $version", 0, null)))
            ref.insertPrescriptions(listOf("lift", "row").mapIndexed { i, exercise ->
                ProgramExerciseRow("r$i$version", "w$version", i, exercise, 3, 6, 8, 1, 2, 120, 180, 10.0, "kg", null)
            })
        }
    }
}
