package com.repknot.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExerciseSelectionTest {
    @Test fun selectionAndFallbackFollowSessionOrder() {
        val exercises = listOf(ExerciseCompletion("a", 2, 2), ExerciseCompletion("b", 3, 1), ExerciseCompletion("c", null, 0))
        assertEquals("b", selectedExerciseId(null, exercises))
        assertEquals("a", selectedExerciseId("a", exercises))
        assertEquals("c", selectedExerciseId("missing", exercises.reversed()))
        assertEquals("c", selectedExerciseId(null, listOf(ExerciseCompletion("a", 1, 1), ExerciseCompletion("c", 2, 2))))
        assertEquals("a", selectedExerciseId(null, listOf(ExerciseCompletion("a", 0, 4))))
        assertNull(selectedExerciseId("a", emptyList()))
    }

    @Test fun freshScreenReturnsToTheLastLoggedExerciseEvenWhenComplete() {
        val exercises = listOf(ExerciseCompletion("a", 3, 3), ExerciseCompletion("b", 4, 0))
        assertEquals("a", selectedExerciseId(null, exercises, lastLogged = "a"))
        assertEquals("b", selectedExerciseId("b", exercises, lastLogged = "a"))
        assertEquals("b", selectedExerciseId(null, exercises, lastLogged = "removed"))
        assertEquals("b", selectedExerciseId(null, exercises, lastLogged = null))
    }

    private fun exercise(id: String, target: Int?, completed: Int) = ExerciseCompletion(id, target, completed)

    @Test fun staysWhileTheLoggedExerciseIsUnfinishedOrHasNoTarget() {
        val other = exercise("b", 3, 0)
        assertEquals("a", afterLog("a", listOf(exercise("a", 3, 2), other)))
        assertEquals("a", afterLog("a", listOf(exercise("a", null, 1), other)))
        assertEquals("a", afterLog("a", listOf(exercise("a", 0, 5), other)))
    }

    @Test fun finishedExerciseOpensTheNextUnfinishedOneWrappingRound() {
        val list = listOf(exercise("a", 3, 1), exercise("b", 2, 2), exercise("c", 2, 2), exercise("d", null, 0))
        assertEquals("d", afterLog("b", list))
        assertEquals("a", afterLog("c", listOf(list[0], list[1], list[2])))
        // An added exercise without a target counts as one set.
        assertEquals("a", afterLog("d", list.dropLast(1) + exercise("d", 1, 1)))
    }

    @Test fun allDoneWhenNothingIsUnfinished() {
        assertNull(afterLog("a", listOf(exercise("a", 1, 1), exercise("b", null, 1), exercise("c", 0, 0))))
    }

    @Test fun recreatedLoggerAppliesTheSameRuleToTheNewestSet() {
        val list = listOf(exercise("a", 3, 3), exercise("b", 4, 0))
        assertEquals("b", loggerSelection(null, list, lastLogged = "a"))
        assertEquals("a", loggerSelection("a", list, lastLogged = "a"))
        assertEquals("b", loggerSelection("removed", list, lastLogged = null))
        assertNull(loggerSelection(null, listOf(exercise("a", 1, 1)), lastLogged = "a"))
    }
}
