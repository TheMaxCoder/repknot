package com.repknot.app

import com.repknot.data.ProgramExerciseRow
import com.repknot.data.ProgramWorkoutRow
import com.repknot.data.SessionExerciseRow
import com.repknot.data.SessionRow
import com.repknot.data.SetRow
import com.repknot.domain.LoadUnit
import com.repknot.domain.Prefill
import org.junit.Assert.*
import org.junit.Test

class WorkoutTimingTest {
    private val workout = ProgramWorkoutRow("w", "p", "key", "Workout", 0, null)
    private val prescription = ProgramExerciseRow("a", "w", 1, "x", 3, null, null, null, null, null, 180, null, "kg", null)
    private val set = SetRow("a", "s", "e", 0, null, null, null, loggedAt = 1000)

    @Test fun programLookupAndMissingBranches() {
        fun find(key: String?, program: String?, workouts: List<ProgramWorkoutRow>, rows: List<ProgramExerciseRow>, id: String = "x") =
            programRestS(key, program, workouts, rows, id)
        val workouts = listOf(workout)
        val rows = listOf(prescription)
        assertNull(find(null, "p", workouts, rows))
        assertNull(find("key", null, workouts, rows))
        assertNull(find("other", "p", workouts, rows))
        assertNull(find("key", "other", workouts, rows))
        assertNull(find("key", "p", emptyList(), rows))
        assertNull(find("key", "p", workouts, emptyList()))
        assertNull(find("key", "p", workouts, rows, "other"))
        assertNull(find("key", "p", workouts, listOf(prescription.copy(workoutId = "other"))))
        assertNull(find("key", "p", workouts, listOf(prescription.copy(restSMax = null))))
        assertEquals(180, find("key", "p", workouts, rows))
        assertEquals(120, find("key", "p", workouts, rows + prescription.copy(id = "b", position = 0, restSMax = 120)))
        assertNull(find("key", "p", workouts, rows + prescription.copy(id = "b", position = 0, restSMax = null)))
    }

    @Test fun targetAndToggle() {
        assertEquals(120, restTargetS("x", null, emptyMap()))
        assertEquals(180, restTargetS("x", 180, emptyMap()))
        assertEquals(120, restTargetS("x", 180, mapOf("x" to 120)))
        assertEquals(180, toggledRestTarget(120))
        assertEquals(120, toggledRestTarget(121))
    }

    @Test fun newestRestAndCutoff() {
        assertNull(restState(1000, "finished", listOf(set)))
        assertNull(restState(1000, "in_progress", emptyList()))
        assertNull(restState(1000, "in_progress", listOf(set.copy(loggedAt = null))))
        assertEquals(RestState("e", 0), restState(0, "in_progress", listOf(set)))
        assertEquals(RestState("e", 900), restState(901000, "in_progress", listOf(set)))
        assertNull(restState(902000, "in_progress", listOf(set)))
        val later = set.copy(id = "b", sessionExerciseId = "f", loggedAt = 2000)
        assertEquals(RestState("f", 1), restState(3000, "in_progress", listOf(later, set)))
        assertEquals(RestState("f", 2), restState(3000, "in_progress", listOf(set, later.copy(loggedAt = 1000))))
    }

    @Test fun progressClampsAndHandlesZeroTarget() {
        assertEquals(0f, restProgress(0, 120), 0f)
        assertEquals(0.5f, restProgress(60, 120), 0f)
        assertEquals(1f, restProgress(120, 120), 0f)
        assertEquals(1f, restProgress(180, 120), 0f)
        assertEquals(1f, restProgress(0, 0), 0f)
        assertEquals(0f, restProgress(-1, 120), 0f)
    }

    @Test fun countdownLevelClampsAndHandlesInvalidRange() {
        assertEquals(0, restCountdownLevel(500, 1000, 3000))
        assertEquals(500, restCountdownLevel(2000, 1000, 3000))
        assertEquals(1000, restCountdownLevel(4000, 1000, 3000))
        assertEquals(1000, restCountdownLevel(1000, 1000, 1000))
        assertEquals(1000, restCountdownLevel(1000, 2000, 1000))
    }

    @Test fun formatRest() {
        assertEquals("0:05", restText(5))
        assertEquals("1:47", restText(107))
        assertEquals("12:00", restText(720))
    }

    @Test fun formatWorkoutElapsed() {
        assertNull(elapsedWorkoutText(null, 0, "in_progress"))
        assertNull(elapsedWorkoutText(0, 0, "finished"))
        assertEquals("0 min", elapsedWorkoutText(1000, 0, "in_progress"))
        assertEquals("59 min", elapsedWorkoutText(0, 59 * 60000L, "in_progress"))
        assertEquals("1 h 0 min", elapsedWorkoutText(0, 60 * 60000L, "in_progress"))
        assertEquals("1 h 5 min", elapsedWorkoutText(0, 65 * 60000L, "in_progress"))
        assertEquals("2 h 0 min", elapsedWorkoutText(0, 120 * 60000L, "in_progress"))
    }

    @Test fun alertPlanFollowsNewestSetAndItsTarget() {
        fun exercise(id: String, exerciseId: String, name: String, rest: Int?, sets: List<SetRow>) = ExerciseUi(
            SessionExerciseRow(id, "s", 0, exerciseId, name), sets, Prefill.StartLoad(null, LoadUnit.KG),
            SetSuggestion(null, LoadUnit.KG, null), null, null, emptyList(), rest)
        val row = SessionRow("s", "2026-11-02", "Push", null, "in_progress", 1, 0, null, null, null, null)
        val press = exercise("e", "press", "Press", 180, listOf(set.copy(loggedAt = 10_000)))
        val raise = exercise("f", "raise", "Raise", null, listOf(set.copy(id = "b", sessionExerciseId = "f", loggedAt = 20_000)))
        fun plan(vararg exercises: ExerciseUi, status: String = "in_progress", overrides: Map<String, Int> = emptyMap()) =
            restAlertPlan(WorkoutUiState.Session(row.copy(status = status), exercises.toList(), emptyList()), overrides)
        assertEquals(RestAlertPlan(190_000, "Press", 180), plan(press))
        // Newest set wins; no program rest falls back to 2:00; an override replaces it.
        assertEquals(RestAlertPlan(140_000, "Raise", 120), plan(press, raise))
        assertEquals(RestAlertPlan(200_000, "Raise", 180), plan(press, raise, overrides = mapOf("raise" to 180)))
        assertNull(plan(press, status = "finished"))
        assertNull(plan(exercise("e", "press", "Press", 180, listOf(set.copy(loggedAt = null)))))
        assertNull(plan())
    }

    @Test fun uploadBarAdvancesEveryStepAndNeverReachesFull() {
        val fractions = com.repknot.data.SyncStep.entries.map(::uploadFraction)
        assertEquals(fractions.sorted(), fractions)
        assertEquals(fractions.size, fractions.toSet().size)
        assertTrue(fractions.first() > 0f && fractions.last() < 1f)
    }

    // A tap saved before a program change kept the old rest target after the program moved on.
    @Test fun savedRestTargetDoesNotOutliveTheProgramRestItReplaced() {
        val legacy = savedRestOverrides(mapOf("rest_target_s.press" to 120, "waist_goal_cm" to "80.0"))
        assertEquals(180, restTargetS("press", 180, legacy))
        val saved = savedRestOverrides(mapOf("rest_target_s.press@180" to 120))
        assertEquals(120, restTargetS("press", 180, saved))
        // Task 099: it also applies where the program says another rest; retiring it when the
        // program changes that rest is RestOverrideTest.programChangeRetiresTheOverride….
        assertEquals(120, restTargetS("press", 150, saved))
    }

    @Test fun aSavedRestTargetAppliesOnEveryDayOfThatExercise() {
        // Task 099: chosen on a day without a plan, it still applies where the program says 2:00.
        val unplanned = mapOf(restOverrideKey("press", null) to 180)
        assertEquals(180, restTargetS("press", 120, unplanned))
        val planned = mapOf(restOverrideKey("press", 180) to 120)
        assertEquals(120, restTargetS("press", null, planned))
    }

    @Test fun legacyKeysAreRemovedAndTheExtensionStillWins() {
        assertEquals(listOf("rest_target_s.press"), legacyRestKeys(mapOf("rest_target_s.press" to 120, "rest_target_s.press@180" to 120)))
        val saved = mapOf(restOverrideKey("press", 180) to 120)
        assertEquals(150, restTargetS("press", 180, saved + ("press" to 150)))
        assertEquals(120, restTargetS("x", null, mapOf(restOverrideKey("x", null) to 120)))
        assertEquals(180, restTargetS("x", null, mapOf(restOverrideKey("x", null) to 180)))
    }

    @Test fun aTappedTargetHoldsOnEveryDayAndOnlyTheProgramOrABackTapEndsIt() {
        // F045 end to end in pure rules: tap, keep through reloads, apply on other days, clear.
        var saved = emptyMap<String, Int>()
        // Unplanned today (planned at 3:00 on another day): one tap moves 2:00 to 3:00.
        saved = restOverridesAfterTap("press", null, saved)
        assertEquals(180, restTargetS("press", null, saved))
        // The program reloads during the workout (sync): the choice is not retired.
        val program = mapOf("press" to setOf<Int?>(180, 120))
        assertEquals(emptySet<String>(), staleRestOverrides(saved, program))
        // On days the plan includes it, with 2:00 or 3:00, the same target applies.
        assertEquals(180, restTargetS("press", 120, saved))
        assertEquals(180, restTargetS("press", 180, saved))
        // Another exercise is untouched.
        assertEquals(120, restTargetS("row", null, saved))

        // Tapping back on the unplanned day keeps 2:00 as a choice: it still applies on the 3:00 day.
        saved = restOverridesAfterTap("press", null, saved)
        assertEquals(mapOf(restOverrideKey("press", null) to 120), saved)
        assertEquals(120, restTargetS("press", 180, saved))

        // On a planned 3:00 day, a tap from 2:00 lands on the plan: the choice is cleared.
        assertEquals(emptyMap<String, Int>(), restOverridesAfterTap("press", 180, saved))
        // On a planned 2:00 day, a tap to 3:00 replaces it; only one target per exercise is kept.
        saved = restOverridesAfterTap("press", 120, saved)
        assertEquals(mapOf(restOverrideKey("press", 120) to 180), saved)
        assertEquals(180, restTargetS("press", null, saved))
        // Tapping back to the day's program rest clears it, so each day follows the plan again.
        saved = restOverridesAfterTap("press", 120, saved)
        assertEquals(emptyMap<String, Int>(), saved)
        assertEquals(180, restTargetS("press", 180, saved))
    }

    @Test fun onlyAProgramChangeToTheReplacedRestRetiresATarget() {
        val saved = mapOf(restOverrideKey("press", 180) to 120, restOverrideKey("row", null) to 180, restOverrideKey("curl", 90) to 120)
        val program = mapOf("press" to setOf<Int?>(150), "row" to setOf<Int?>(60), "curl" to setOf<Int?>(90))
        // press@180 replaced a rest the program no longer uses; row's was chosen unplanned; curl's still matches.
        assertEquals(setOf(restOverrideKey("press", 180)), staleRestOverrides(saved, program))
        // An exercise the program dropped entirely keeps its target (no rows to compare with).
        assertEquals(emptySet<String>(), staleRestOverrides(saved, emptyMap()))
    }
}
