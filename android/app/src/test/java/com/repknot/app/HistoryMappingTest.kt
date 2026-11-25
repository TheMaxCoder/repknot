package com.repknot.app

import com.repknot.data.SessionExerciseRow
import com.repknot.data.SessionRow
import com.repknot.data.SessionSnapshot
import com.repknot.data.SetRow
import org.junit.Assert.*
import org.junit.Test

class HistoryMappingTest {
    @Test fun importedWorkoutsShowCleanTitlesAndNoNotes() {
        val row = SessionRow("w", "2026-10-30", "2026-10-30 - Upper A with machine trial", "Long analysis", "pushed", 0, 0, 1, null, 42, null, source = "import")
        val exercise = SessionExerciseRow("e", "w", 0, "row", "Seated row", notes = "Exercise analysis")
        val set = SetRow("s", "w", "e", 0, 9.0, "plates", 11.0, rir = 1, notes = "Set analysis")
        val imported = SessionSnapshot(row, listOf(exercise), listOf(set))
        assertEquals("Upper A with machine trial", historyTitle(imported))
        val clean = historyDisplay(imported)
        assertNull(clean.row.notes); assertNull(clean.exercises.single().notes); assertNull(clean.sets.single().notes)
        assertEquals("9p × 11 reps · RIR 1", historySetText(clean.sets.single()))
        // Phone workouts keep their notes and titles; an undated or blank title is left alone / falls back.
        val phone = imported.copy(row = row.copy(title = "Push 1", source = "android"))
        assertEquals(phone, historyDisplay(phone))
        assertEquals("Push 1", historyTitle(phone))
        assertEquals("Workout", historyTitle(imported.copy(row = row.copy(title = "2026-10-29 - "))))
        assertEquals(imported.copy(row = row.copy(source = null)), historyDisplay(imported.copy(row = row.copy(source = null))))
    }

    @Test fun copyWorkoutFormatsOnlyItsDisplayedRecords() {
        val loaded = SessionExerciseRow("loaded", "w", 0, "curl", "Curl", notes = "Exercise note")
        val timed = SessionExerciseRow("timed", "w", 1, "hold", "Hold")
        val workout = snapshot("w", number = 4, exercises = listOf(timed, loaded), sets = listOf(
            SetRow("second", "w", "loaded", 1, 3.5, null, 4.5),
            SetRow("hold", "w", "timed", 0, null, "bodyweight", null, durationS = 25),
            SetRow("first", "w", "loaded", 0, 2.5, "kg", 6.0, rir = 0, notes = "Set note"),
        ))
        val phone = workout.copy(row = workout.row.copy(title = "Upper", notes = "Session note", source = "android"))
        assertEquals("""
            Workout #4 · Thu 2026-01-01 · Upper
            ref: w
            Curl — Exercise note
              1. 2.5 kg × 6 · RIR 0 — Set note
              2. 3.5 (unit unknown) × 4.5
            Hold
              1. bodyweight × 25 s
            Session notes: Session note
        """.trimIndent(), formatHistoryWorkout(phone))
        val imported = phone.copy(row = phone.row.copy(title = "2026-01-01 - Upper", source = "import"))
        assertEquals("""
            Workout #4 · Thu 2026-01-01 · Upper
            ref: w
            Curl
              1. 2.5 kg × 6 · RIR 0
              2. 3.5 (unit unknown) × 4.5
            Hold
              1. bodyweight × 25 s
        """.trimIndent(), formatHistoryWorkout(imported))
    }

    @Test fun compactExerciseHistoryOmitsNotesAndRetainsPerformance() {
        val row = SessionRow("workout", "2026-10-30", "Verbose session title", "SESSION NOTE", "pushed", 0, 0, 1, null, 1, null, light = true)
        val exercise = SessionExerciseRow("e", "workout", 0, "curl", "Curl", notes = "EXERCISE NOTE")
        val sets = listOf(SetRow("s1", "workout", "e", 0, 5.0, "kg", 13.0, rir = 1, notes = "SET NOTE"),
            SetRow("s2", "workout", "e", 1, 5.0, "kg", 9.0, rir = 0))
        val snapshot = SessionSnapshot(row, listOf(exercise), sets)
        assertEquals("Oct 30 · 2 sets · 5 kg × 13, 9 · RIR 1, 0 · light", exerciseHistoryLine(snapshot, "curl"))
        val partial = snapshot.copy(sets = listOf(sets[0].copy(unit = null, reps = 8.5)))
        assertEquals("Oct 30 · 1 set · 5 (unit unknown) × 8.5 reps · RIR 1 · light", exerciseHistoryLine(partial, "curl"))
    }

    @Test fun recordedSetFormattingKeepsFractionsMixedValuesAndUnknownUnits() {
        val set = SetRow("s", "workout", "exercise", 0, 2.25, null, 8.5, durationS = 30, rir = 0, notes = "pause")
        assertEquals("2.25 (unit unknown) × 8.5 reps · 30 s · RIR 0 · pause", historySetText(set))
        assertEquals("9p × 11 reps", historySetText(set.copy(load = 9.0, unit = "plates", reps = 11.0, durationS = null, rir = null, notes = null)))
        assertEquals("bodyweight × 8 reps", historySetText(set.copy(load = null, unit = "bodyweight", reps = 8.0, durationS = null, rir = null, notes = null)))
        assertEquals("Load — lb × 8.5 reps · 30 s · RIR 0 · pause", historySetText(set.copy(load = null, unit = "lb")))
        assertEquals("Missing values", historySetText(set.copy(load = null, unit = null, reps = null, durationS = null, rir = null, notes = null)))
    }

    private fun snapshot(id: String, status: String = "finished", date: String = "2026-01-01", finish: Long? = null,
                         number: Long? = null, upload: Boolean = false, exercises: List<SessionExerciseRow> = emptyList(),
                         sets: List<SetRow> = emptyList()) = SessionSnapshot(
        SessionRow(id, date, "", null, status, 0, 0, null, null, number, null, finishedAt = finish, uploadRequested = upload), exercises, sets)

    @Test fun completionOrderAndLabels() {
        val rows = listOf(snapshot("d", "in_progress"), snapshot("e", "unknown"), snapshot("c"),
            snapshot("b", number = 1), snapshot("a", number = 1), snapshot("f", finish = 1),
            snapshot("g", date = "2027-01-01"))
        assertEquals(listOf("g", "f", "c", "a", "b"), completedHistory(rows).map { it.row.id })
        assertEquals(listOf("Uploaded", "Waiting to upload", "On this phone", "Sync conflict", "Deleted on server · local copy retained"),
            listOf(snapshot("1", "pushed"), snapshot("2", upload = true), snapshot("3"), snapshot("4", "conflict"), snapshot("5", "conflict_deleted")).map(::historyStatus))
    }

    @Test fun lightAndEmptyWorkoutsRemainAndTimestampsDoNotImplyCompletion() {
        val light = snapshot("light").let { it.copy(row = it.row.copy(light = true)) }
        val rows = listOf(light, snapshot("empty"), snapshot("active", "in_progress", finish = 123),
            snapshot("unknown", "other", finish = 456))
        assertEquals(listOf("empty", "light"), completedHistory(rows).map { it.row.id })
        assertTrue(completedHistory(rows).last().row.light)
        assertTrue(historyExercises(rows).isEmpty())
    }

    @Test fun directoryOrdersLatestNamesAndStableTies() {
        fun recorded(session: String, date: String, id: String, name: String) = snapshot(session, date = date,
            exercises = listOf(SessionExerciseRow("x$session", session, 0, id, name)),
            sets = listOf(SetRow("s$session", session, "x$session", 0, null, null, null)))
        val rows = listOf(recorded("1", "2025-01-01", "a", "Old"),
            recorded("2", "2026-01-01", "a", "New"), recorded("3", "2026-01-01", "b", "New"),
            recorded("4", "2027-01-01", "c", "First"))
        assertEquals(listOf("c", "a", "b"), historyExercises(rows).map { it.id })
        assertEquals(listOf("a", "b"), historyExercises(rows, " NEW ").map { it.id })
        assertTrue(historyExercises(rows, "Old").isEmpty())
    }

    @Test fun snapshotRowsUsePositionThenIdForTies() {
        val exercises = listOf(SessionExerciseRow("b", "s", 0, "e", "Exercise"), SessionExerciseRow("a", "s", 0, "e", "Exercise"))
        val sets = listOf(SetRow("z", "s", "b", 0, null, null, null), SetRow("a", "s", "a", 0, 1.25, "plates", 2.5))
        val result = completedHistory(listOf(snapshot("s", exercises = exercises, sets = sets))).single()
        assertEquals(listOf("a", "b"), result.exercises.map { it.id })
        assertEquals(listOf("a", "z"), result.sets.map { it.id })
        assertEquals(2.5, result.sets.first().reps!!, 0.0)
        assertEquals("plates", result.sets.first().unit)
    }

    @Test fun directoryUsesRecordedInstancesAndRetainsPartialSets() {
        val exercises = listOf(SessionExerciseRow("x2", "s", 1, "ex", "Squat"),
            SessionExerciseRow("x1", "s", 0, "ex", "Squat"), SessionExerciseRow("x3", "s", 2, "unused", "Unused"))
        val sets = listOf(SetRow("s2", "s", "x2", 1, 10.5, "lb", null), SetRow("s1", "s", "x1", 0, 2.25, null, null))
        val history = completedHistory(listOf(snapshot("s", exercises = exercises, sets = sets)))
        assertEquals(listOf("x1", "x2", "x3"), history.single().exercises.map { it.id })
        assertEquals(sets.reversed(), history.single().sets)
        assertEquals(listOf(HistoryExercise("ex", "Squat", "2026-01-01")), historyExercises(history, "  sQU  "))
        assertTrue(historyExercises(history, "unused").isEmpty())
        assertTrue(historyExercises(emptyList()).isEmpty())
    }
}
