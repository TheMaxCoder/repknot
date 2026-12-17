package com.repknot.app

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class FinishMeansFinishTest {
    @Test fun remainingIncludesUnplannedOnlyUntilFirstSet() {
        val exercises = listOf(ExerciseCompletion("a", 2, 1), ExerciseCompletion("b", 2, 2),
            ExerciseCompletion("c", null, 0), ExerciseCompletion("d", null, 1), ExerciseCompletion("e", 0, 0))
        assertEquals(listOf("a", "c"), remainingExercises(exercises).map { it.id })
        assertTrue(remainingExercises(emptyList()).isEmpty())
    }

    @Test fun finishRequestsBeforePushAndOnlyPushesWhenWritten() = runBlocking {
        val calls = mutableListOf<String>()
        finishAndPush("session", { 123L }, { id, time -> calls += "finish:$id:$time"; 1 }, { calls += "push" })
        assertEquals(listOf("finish:session:123", "push"), calls)
        calls.clear()
        finishAndPush("session", { 123L }, { _, _ -> calls += "finish"; 0 }, { calls += "push" })
        assertEquals(listOf("finish"), calls)
        calls.clear()
        finishAndPush(null, { 123L }, { _, _ -> calls += "finish"; 1 }, { calls += "push" })
        assertTrue(calls.isEmpty())
    }
}
