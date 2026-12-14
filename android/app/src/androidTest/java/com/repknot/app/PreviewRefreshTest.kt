package com.repknot.app

import android.content.ContextWrapper
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import com.repknot.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test

class PreviewRefreshTest {
    @Test fun newVersionWithSameKeyRetiresEditedPreview() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, WorkoutDatabase::class.java).build()
        val settings = AppSettings(object : ContextWrapper(context) {
            override fun getSharedPreferences(name: String, mode: Int) =
                super.getSharedPreferences("preview_refresh_test", mode)
        })
        val ref = db.reference()
        val current = object : CurrentSession {
            private var value: String? = null
            override fun get() = value
            override fun set(id: String?) { value = id }
        }
        val vm = WorkoutViewModel(db.sessions(), ref, SessionSync(CloudAccount("", ""), db.sessions(), ref),
            current, settings)
        try {
            suspend fun publish(version: Int) = db.withTransaction {
                ref.deletePrograms()
                ref.insertPrograms(listOf(ProgramRow("p$version", "rotation", "Program", version, "2025-01-01", null, true)))
                ref.insertWorkouts(listOf(ProgramWorkoutRow("w$version", "p$version", "a", "Day $version", 0, null)))
                ref.insertPrescriptions(listOf(ProgramExerciseRow("r$version", "w$version", 0, "lift",
                    6, 6, 8, 1, 2, 120, 180, version.toDouble(), "kg", null)))
            }
            ref.insertExercises(listOf(ExerciseRow("lift", "lift", "Lift", "kg", false)))
            publish(1)
            vm.preview("a")
            val preview = withTimeout(10000) {
                vm.state.first { it is WorkoutUiState.Preview && 20 in it.limits } as WorkoutUiState.Preview
            }
            vm.selectBudget(preview, 20)
            withTimeout(10000) { vm.state.first { it is WorkoutUiState.Preview && it.selected == 20 } }
            publish(2)
            val refreshed = withTimeout(10000) {
                vm.state.first { (it is WorkoutUiState.Today && it.programId == "p2") ||
                    (it is WorkoutUiState.Preview && it.workout.name == "Day 2") }
            }
            assertTrue("A new program must retire rows from the prior version", refreshed is WorkoutUiState.Today)
            assertTrue(db.sessions().allSnapshots().isEmpty())
        } finally {
            vm.viewModelScope.coroutineContext.job.cancelAndJoin()
            db.close()
            context.deleteSharedPreferences("preview_refresh_test")
        }
    }
}
