package com.repknot.app

import android.content.ContextWrapper
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import com.repknot.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource

class RestOverrideTest {
    private val context = object : ContextWrapper(InstrumentationRegistry.getInstrumentation().targetContext) {
        override fun getSharedPreferences(name: String, mode: Int) = super.getSharedPreferences("rest_test", mode)
    }
    @get:Rule val preferences: ExternalResource = object : ExternalResource() {
        override fun before() { context.deleteSharedPreferences("rest_test") }
        override fun after() { context.deleteSharedPreferences("rest_test") }
    }

    @Test fun laterTapReplacesTheEarlierChoiceEvenAfterRestart() {
        val settings = AppSettings(context)
        settings.setRestOverride("lift", 180, 120)
        settings.setRestOverride("lift", 120, 180)
        for (saved in listOf(settings, AppSettings(context))) {
            assertEquals(180, restTargetS("lift", 180, saved.restOverrides.value))
            assertEquals(180, restTargetS("lift", 120, saved.restOverrides.value))
        }
    }

    @Test fun aTargetChosenWithoutAPlanSurvivesAProgramReload() = runBlocking {
        // Task 099: the exercise is planned on another day; reloading that program kept
        // clearing the target chosen on a day where it was unplanned.
        val db = Room.inMemoryDatabaseBuilder(context, WorkoutDatabase::class.java).build()
        val ref = db.reference()
        val settings = AppSettings(context)
        val current = object : CurrentSession {
            override fun get(): String? = null
            override fun set(id: String?) = Unit
        }
        val vm = WorkoutViewModel(db.sessions(), ref, SessionSync(CloudAccount("", ""), db.sessions(), ref), current, settings)
        try {
            ref.insertExercises(listOf(ExerciseRow("lift", "lift", "Lift", "kg", false)))
            suspend fun publish(version: Int) {
                db.withTransaction {
                    ref.deletePrescriptions()
                    ref.deleteWorkouts()
                    ref.deletePrograms()
                    ref.insertPrograms(listOf(ProgramRow("p$version", "rotation", "Program", version, "2025-01-01", null, true)))
                    ref.insertWorkouts(listOf(ProgramWorkoutRow("w", "p$version", "a", "Day", 0, null)))
                    ref.insertPrescriptions(listOf(ProgramExerciseRow("r", "w", 0, "lift", 3, 5, 8, 1, 2, 180, 180, null, "kg", null)))
                }
                withTimeout(10000) { vm.state.first { it is WorkoutUiState.Home && it.week.programId == "p$version" } }
            }
            publish(1)
            settings.setRestOverride("lift", null, 150)
            publish(2)
            // Retiring runs after the program row arrives; give a wrong clear time to happen.
            withTimeoutOrNull(3000) { settings.restOverrides.first { it.isEmpty() } }
            assertEquals(150, restTargetS("lift", null, settings.restOverrides.value))
            assertEquals(150, restTargetS("lift", null, AppSettings(context).restOverrides.value))
        } finally {
            vm.viewModelScope.coroutineContext.job.cancelAndJoin()
            db.close()
        }
    }

    @Test fun tappingBackToTheProgramRestLeavesOtherDaysOnTheirPlan() = runBlocking {
        // Change review of 099: tapping back to the day's program rest pinned it on every day.
        val db = Room.inMemoryDatabaseBuilder(context, WorkoutDatabase::class.java).build()
        val ref = db.reference()
        val settings = AppSettings(context)
        val current = object : CurrentSession {
            override fun get(): String? = null
            override fun set(id: String?) = Unit
        }
        val vm = WorkoutViewModel(db.sessions(), ref, SessionSync(CloudAccount("", ""), db.sessions(), ref), current, settings)
        try {
            vm.toggleRestTarget("lift", 180)
            assertEquals(120, restTargetS("lift", 120, settings.restOverrides.value))
            vm.toggleRestTarget("lift", 180)
            assertEquals(180, restTargetS("lift", 180, settings.restOverrides.value))
            assertEquals(120, restTargetS("lift", 120, settings.restOverrides.value))
            assertEquals(120, restTargetS("lift", 120, AppSettings(context).restOverrides.value))
            // On a day without a plan, 2:00 is only the app default: a tap to it is a choice
            // that holds on planned days too (second change review of 099).
            settings.setRestOverride("lift", 150, 180)
            vm.toggleRestTarget("lift", null)
            assertEquals(120, restTargetS("lift", 150, settings.restOverrides.value))
        } finally {
            vm.viewModelScope.coroutineContext.job.cancelAndJoin()
            db.close()
        }
    }

    @Test fun programChangeRetiresTheOverrideEvenWithoutAnotherTap() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, WorkoutDatabase::class.java).build()
        val ref = db.reference()
        val settings = AppSettings(context)
        val current = object : CurrentSession {
            override fun get(): String? = null
            override fun set(id: String?) = Unit
        }
        val vm = WorkoutViewModel(db.sessions(), ref, SessionSync(CloudAccount("", ""), db.sessions(), ref), current, settings)
        try {
            ref.insertExercises(listOf(ExerciseRow("lift", "lift", "Lift", "kg", false)))
            suspend fun publish(version: Int, rest: Int) {
                db.withTransaction {
                    ref.deletePrescriptions()
                    ref.deleteWorkouts()
                    ref.deletePrograms()
                    ref.insertPrograms(listOf(ProgramRow("p$version", "rotation", "Program", version, "2025-01-01", null, true)))
                    ref.insertWorkouts(listOf(ProgramWorkoutRow("w", "p$version", "a", "Day", 0, null)))
                    ref.insertPrescriptions(listOf(ProgramExerciseRow("r", "w", 0, "lift", 3, 5, 8, 1, 2, rest, rest, null, "kg", null)))
                }
                withTimeout(10000) { vm.state.first { it is WorkoutUiState.Home && it.week.programId == "p$version" } }
            }
            publish(1, 180)
            settings.setRestOverride("lift", 180, 120)
            publish(2, 180)
            assertEquals(120, restTargetS("lift", 180, settings.restOverrides.value))
            publish(3, 150)
            // Retiring runs after the program row arrives, not before the state above.
            withTimeout(3000) { settings.restOverrides.first { it.isEmpty() } }
            publish(4, 180)
            assertEquals(180, restTargetS("lift", 180, AppSettings(context).restOverrides.value))
        } finally {
            vm.viewModelScope.coroutineContext.job.cancelAndJoin()
            db.close()
        }
    }
}
