package com.repknot.app

import com.repknot.data.SessionExerciseRow
import com.repknot.data.SessionRow
import com.repknot.data.SessionSnapshot
import com.repknot.data.SetRow
import com.repknot.data.pastSessions
import com.repknot.domain.LoadUnit
import com.repknot.domain.Moved
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class WorkoutPageModelTest {
    private val monday = LocalDate.of(2026, 11, 16)

    /** A workout: exercise id to its sets as (load, reps), all in [unit]. */
    private fun workout(id: String, day: Int, vararg exercises: Pair<String, List<Pair<Double?, Double?>>>,
                        unit: String = "kg", light: Boolean = false, status: String = "pushed",
                        source: String? = null, note: String? = null, number: Long? = day.toLong()): SessionSnapshot {
        val date = monday.plusDays(day.toLong())
        val start = date.toEpochDay() * 86_400_000
        val row = SessionRow(id, date.toString(), "Push", note, status, 1, 0, null, null, number, null, "p", "push",
            light, start, start + 52 * 60_000, source = source)
        val rows = exercises.mapIndexed { i, (exercise, _) ->
            SessionExerciseRow("$id-$i", id, i, exercise, exercise.replaceFirstChar { it.uppercase() })
        }
        val sets = exercises.flatMapIndexed { i, (_, logged) ->
            logged.mapIndexed { n, (load, reps) -> SetRow("$id-$i-$n", id, "$id-$i", n, load, unit, reps) }
        }
        return SessionSnapshot(row, rows, sets)
    }

    private fun history(vararg workouts: SessionSnapshot) =
        pastSessions(workouts.map { it.row }, workouts.flatMap { it.exercises }, workouts.flatMap { it.sets })

    private fun loads(load: Double, vararg reps: Int): List<Pair<Double?, Double?>> = reps.map { load to it.toDouble() }

    @Test fun lastTimeComesOnlyFromBeforeTheShownWorkout() {
        val first = workout("a", 0, "squat" to loads(90.0, 5, 5))
        val shown = workout("b", 2, "squat" to loads(92.5, 7, 6, 6))
        val later = workout("c", 4, "squat" to loads(95.0, 8, 8, 8))
        val squat = workoutPageModel(shown, history(first, shown, later)).exercises.single()
        assertEquals("92.5 kg × 7, 6, 6", squat.sets)
        assertEquals("90 kg × 5, 5", squat.last)
        assertEquals(Moved.Load(2.5, LoadUnit.KG), squat.moved)
        // The first one of all has nothing before it, though later ones exist.
        val opening = workoutPageModel(first, history(first, shown, later)).exercises.single()
        assertNull(opening.last)
        assertEquals(Moved.First, opening.moved)
    }

    @Test fun lastTimeKeepsTheUnitAndSaysOnlyTheRepsAtTheSameLoad() {
        val kilos = workout("a", 0, "row" to loads(25.0, 9, 9))
        val pounds = workout("b", 1, "row" to loads(55.0, 12), unit = "lb")
        val shown = workout("c", 2, "row" to loads(25.0, 10, 9))
        val row = workoutPageModel(shown, history(kilos, pounds, shown)).exercises.single()
        assertEquals("× 9, 9", row.last)
        assertEquals(Moved.Reps(1.0), row.moved)
    }

    @Test fun chipsCountWhatMovedAndSkippedOrNewExercisesStayOut() {
        val before = workout("a", 0, "up" to loads(20.0, 8), "same" to loads(20.0, 8), "down" to loads(20.0, 8),
            "skipped" to loads(20.0, 8))
        val shown = workout("b", 2, "up" to loads(20.0, 9), "same" to loads(20.0, 8), "down" to loads(17.5, 8),
            "skipped" to emptyList(), "new" to loads(5.0, 8))
        val model = workoutPageModel(shown, history(before, shown))
        assertEquals(Triple(1, 1, 1), Triple(model.up, model.same, model.down))
        val skipped = model.exercises.first { it.exerciseId == "skipped" }
        assertNull(skipped.sets)
        assertNull(skipped.moved)
        assertEquals(Moved.First, model.exercises.last().moved)
        assertEquals(4, model.setCount)
        assertEquals(52, model.minutes)
    }

    @Test fun aLightDayComparesNothingButStillShowsLastTime() {
        val before = workout("a", 0, "squat" to loads(90.0, 5))
        val shown = workout("b", 2, "squat" to loads(60.0, 8), light = true)
        val model = workoutPageModel(shown, history(before, shown))
        assertNull(model.exercises.single().moved)
        assertEquals("90 kg × 5", model.exercises.single().last)
        assertEquals(Triple(0, 0, 0), Triple(model.up, model.same, model.down))
    }

    @Test fun differentLoadsKeepTheirOrderAndImportedNotesStayHidden() {
        val shown = workout("a", 0, "press" to listOf(20.0 to 10.0, 20.0 to 9.0, 17.5 to 12.0, 20.0 to null),
            note = "Seat one notch back")
        val noted = shown.copy(exercises = shown.exercises.map { it.copy(notes = "Elbows in") },
            sets = shown.sets.mapIndexed { i, set -> if (i == 1) set.copy(notes = "slow") else set })
        val press = workoutPageModel(noted, history(noted))
        assertEquals("20 kg × 10, 9 · 17.5 kg × 12 · 20 kg × –", press.exercises.single().sets)
        assertEquals("Seat one notch back", press.note)
        assertEquals(listOf(PageNote(null, "Elbows in"), PageNote(2, "slow")), press.exercises.single().notes)
        val imported = noted.copy(row = noted.row.copy(source = "import", title = "2026-11-16 - Push"))
        val clean = workoutPageModel(imported, history(imported))
        assertNull(clean.note)
        assertEquals(emptyList<PageNote>(), clean.exercises.single().notes)
        assertEquals("Push", clean.title)
    }

    @Test fun aWorkoutNotYetInTheHistoryComparesWithAllOfIt() {
        val before = workout("a", 0, "squat" to loads(90.0, 5))
        val shown = workout("b", 2, "squat" to loads(92.5, 5), status = "finished", number = null)
        assertEquals("90 kg × 5", workoutPageModel(shown, history(before)).exercises.single().last)
    }

    @Test fun setsWithoutAUnitAreShownAndNotCompared() {
        val shown = workout("a", 0, "old" to loads(12.0, 8))
        val unknown = shown.copy(sets = shown.sets.map { it.copy(unit = null) })
        val old = workoutPageModel(unknown, history(unknown)).exercises.single()
        assertEquals("12 (unit unknown) × 8", old.sets)
        assertNull(old.moved)
        assertNull(old.last)
    }

    @Test fun theReviewCardGivesNoReasonBesideThePagesMarks() {
        assertTrue(reviewSaysWhy(matched = 0, marked = 0))
        assertFalse(reviewSaysWhy(matched = 2, marked = 2))
        // "1 same" above a card saying there is nothing comparable.
        assertFalse(reviewSaysWhy(matched = 0, marked = 1))
    }
}
