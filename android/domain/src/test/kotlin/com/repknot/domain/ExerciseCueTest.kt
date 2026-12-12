package com.repknot.domain

import org.junit.Assert.*
import org.junit.Test

class ExerciseCueTest {
    private val plan = Prescription(0, "press", "Press", 2, 6, 12, null, null, null, LoadUnit.KG)
    private val start = 30L * 86_400_000
    private val cutoff = start - 28L * 86_400_000
    private val set = PastSet(0, 20.5, LoadUnit.KG, 8.0, null, null)
    private fun session(id: String, end: Long, last: PastSet) = PastSession(id, null, null, end,
        listOf(PastExercise(0, "press", listOf(set, last.copy(position = 1)))))
    private val a = session("a", cutoff, set)
    private val b = session("b", start - 1, set.copy(reps = 10.0))
    private fun PastSession.withSets(sets: List<PastSet>) = copy(exercises = listOf(exercises.single().copy(sets = sets)))
    private fun PastSession.inUnit(unit: LoadUnit) = withSets(exercises.single().sets.map { it.copy(unit = unit) })
    private fun cue(vararg sessions: PastSession) = exerciseCue(plan, start, sessions.toList())

    @Test fun ordersByFinishAndIgnoresUnfinishedAndUnrelatedSessions() {
        val other = b.copy(id = "other", finishedAtMillis = start, exercises = listOf(b.exercises.single().copy(exerciseId = "row")))
        val unfinished = a.copy(id = "open", finishedAtMillis = null)
        val middle = session("middle", cutoff + 1, set.copy(reps = 9.0))
        assertEquals(ExerciseCue(17, 18, 20.5, LoadUnit.KG), cue(other, b, a, unfinished, middle))
    }

    @Test fun includesExactBoundaryAndReportsEitherDirection() {
        assertEquals(ExerciseCue(16, 18, 20.5, LoadUnit.KG), cue(b, a))
        val lb = LoadUnit.LB
        assertEquals(ExerciseCue(18, 16, 20.5, lb), exerciseCue(plan.copy(unit = lb), start,
            listOf(a.inUnit(lb).copy(finishedAtMillis = start - 1), b.inUnit(lb).copy(finishedAtMillis = cutoff))))
        assertNull(cue(a.copy(finishedAtMillis = cutoff - 1), b))
        assertNull(exerciseCue(plan, null, listOf(a, b)))
        assertNull(cue(b))
        assertNull(cue(a, b.withSets(listOf(set.copy(reps = 7.0), set.copy(position = 1, reps = 9.0)))))
    }

    @Test fun rejectsConflictingOrAmbiguousChronology() {
        assertNull(cue(a, b, b.copy(id = "new", finishedAtMillis = start)))
        assertNull(cue(a, b, b.copy(id = "new", finishedAtMillis = start + 1)))
        assertNull(cue(a, b, b.copy(id = "tie")))
        assertNull(cue(a, b, a.copy(id = "tie")))
        assertNull(cue(a, b.copy(id = a.id)))
    }

    @Test fun neverReachesPastANewerMismatch() {
        val middle = session("middle", cutoff + 1, set.copy(reps = 9.0))
        val exercise = b.exercises.single()
        for (bad in listOf(b.inUnit(LoadUnit.LB), b.copy(light = true), b.withSets(emptyList()),
            b.copy(exercises = listOf(exercise, exercise.copy(position = 1))),
            b.copy(exercises = listOf(exercise.copy(plannedSets = 3))),
            b.withSets(listOf(set)), b.withSets(exercise.sets + set.copy(position = 2)),
            b.withSets(listOf(set, set.copy(reps = 10.0))),
            b.withSets(exercise.sets.map { it.copy(load = 21.0) }))) {
            assertNull(cue(a, bad, middle))
            assertNull(cue(a, bad.copy(finishedAtMillis = cutoff + 2), middle.copy(finishedAtMillis = start - 1)))
        }
    }

    @Test fun requiresPrescribedCountAndComparableUnits() {
        for (unit in listOf(LoadUnit.PLATES, LoadUnit.BODYWEIGHT)) {
            assertNull(exerciseCue(plan.copy(unit = unit), start, listOf(a.inUnit(unit), b.inUnit(unit))))
        }
        assertNull(exerciseCue(plan.copy(sets = 1), start, listOf(a.withSets(listOf(set)), b.withSets(listOf(set.copy(reps = 9.0))))))
        assertNull(exerciseCue(plan.copy(sets = 3), start, listOf(a, b)))
    }

    @Test fun rejectsInvalidSetsEvenWhenOtherSetsMatch() {
        val last = b.exercises.single().sets.last()
        for (bad in listOf(last.copy(durationS = 30), last.copy(unit = LoadUnit.LB), last.copy(load = 21.0))) {
            assertNull(cue(a, b.withSets(listOf(set, bad))))
        }
        for (value in listOf(null, 0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            assertNull(cue(a, b.withSets(listOf(set, last.copy(reps = value)))))
            fun PastSession.loaded() = withSets(exercises.single().sets.map { it.copy(load = value) })
            assertNull(cue(a.loaded(), b.loaded()))
        }
        assertNull(cue(a, b.withSets(listOf(set, last.copy(reps = 9.5)))))
    }
}
