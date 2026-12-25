package com.repknot.app

import com.repknot.data.*
import com.repknot.domain.*
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class HomeStateTest {
    // 2026-11-16 is a Monday.
    private val monday = LocalDate.of(2026, 11, 16)
    private val bench = Prescription(0, "bench", "Bench", 3, 5, 8, 1, 2, 30.0, LoadUnit.KG)
    private val fly = Prescription(1, "fly", "Fly", 2, 10, 15, 1, 2, 6.0, LoadUnit.PLATES)
    private val program = Program("p2", listOf(
        ProgramWorkout("legs", "Legs", 2, listOf(Prescription(0, "squat", "Squat", 3, 5, 8, 1, 2, 60.0, LoadUnit.KG))),
        ProgramWorkout("push", "Push", 0, listOf(fly, bench)),
        ProgramWorkout("pull", "Pull", 1, listOf(Prescription(0, "row", "Row", 3, 6, 10, 1, 2, 25.0, LoadUnit.KG)))),
        setOf("p1", "p2"))
    private val choices = listOf(ExerciseRow("bench", "bench", "Bench", "kg", false),
        ExerciseRow("fly", "fly", "Fly", "plates", false), ExerciseRow("dip", "dip", "Dip", "plates", false))

    /** A recorded workout; [sets] is exercise id to (load, reps) pairs, in [unit] per exercise. */
    private fun session(id: String, date: LocalDate, key: String = "push", status: String = "pushed", programId: String = "p2",
                        minutes: Int? = 50, light: Boolean = false,
                        sets: List<Pair<String, List<Pair<Double, Double>>>> = emptyList()): SessionSnapshot {
        val start = date.toEpochDay() * 86_400_000
        val row = SessionRow(id, date.toString(), key.replaceFirstChar { it.uppercase() }, null, status, 1, 0, null, null,
            null, null, programId, key, light, minutes?.let { start }, minutes?.let { start + it * 60_000 })
        val exercises = sets.mapIndexed { i, (exercise, _) ->
            SessionExerciseRow("$id-$exercise", id, i, exercise, exercise.replaceFirstChar { it.uppercase() })
        }
        return SessionSnapshot(row, exercises, sets.flatMap { (exercise, values) ->
            values.mapIndexed { i, (load, reps) ->
                SetRow("$id-$exercise-$i", id, "$id-$exercise", i, load, if (exercise == "fly") "plates" else "kg", reps, rir = 1)
            }
        })
    }

    private fun List<SessionSnapshot>.rows() = map { it.row }
    private fun List<SessionSnapshot>.history() = pastSessions(rows(), flatMap { it.exercises }, flatMap { it.sets })
    private fun home(today: LocalDate, records: List<SessionSnapshot> = emptyList(), choice: HomeChoice? = null) =
        homeState(program, homeWeek(program, "PPL", today, records.history(), records.rows()), choice,
            records.history(), records.rows(), choices)

    private val lastWeek = session("old", monday.minusDays(7), sets = listOf(
        "bench" to listOf(40.0 to 8.0, 35.0 to 9.0), "fly" to listOf(7.0 to 12.0)))

    @Test fun homeShowsTheSuggestedWorkoutWithLastTimesValues() {
        val state = home(monday, listOf(lastWeek))
        assertNull(state.picked)
        assertFalse(state.editing)
        assertNull(state.doneToday)
        assertEquals(HomeCard.WORKOUT, state.homeCard())
        assertEquals("PPL", state.week.programName)
        assertEquals("push", state.week.plan.suggestedKey)
        val workout = state.workout!!
        assertEquals("Push" to monday, workout.name to workout.date)
        assertEquals("p2", workout.programId)
        assertFalse(workout.edited)
        assertEquals(50, workout.usualMinutes)
        assertEquals(listOf("Bench", "Fly"), workout.rows.map { it.exerciseName })
        val (first, second) = workout.exercises
        assertEquals("old", (first.previous as Prefill.Previous).sessionId)
        assertEquals(monday.minusDays(7), first.previousOn)
        assertEquals(40.0, first.lastLoad)
        assertEquals(LoadUnit.KG, first.unit)
        assertEquals(7.0 to LoadUnit.PLATES, second.lastLoad to second.unit)
        assertEquals(choices, state.choices)
        // Before today is trained, tomorrow would offer the same workout.
        assertEquals("Push", state.tomorrow)
        // Without history the plan's start load stands, and no last load is claimed.
        val fresh = home(monday).workout!!.exercises.first()
        assertEquals(Prefill.StartLoad(30.0, LoadUnit.KG), fresh.previous)
        assertNull(fresh.lastLoad)
        assertNull(fresh.previousOn)
    }

    @Test fun aTappedBoxShowsThatWorkoutAndSundayNeedsOne() {
        val sunday = monday.plusDays(6)
        val rest = home(sunday)
        assertNull(rest.workout)
        assertEquals(HomeCard.REST, rest.homeCard())
        assertEquals("Push", rest.tomorrow)
        val picked = home(sunday, choice = HomeChoice("p2", sunday, "legs"))
        assertEquals("legs", picked.picked)
        assertEquals("Legs", picked.workout!!.name)
        assertEquals(HomeCard.WORKOUT, picked.homeCard())
        // Saturday's tomorrow is rest.
        assertNull(home(monday.plusDays(5)).tomorrow)
    }

    @Test fun aSwappedExerciseInTheDraftUsesTheReplacementsUnitWithoutThePlansLoad() {
        val shown = home(monday, listOf(lastWeek)).workout!!
        val opened = openEditor(null, shown)
        val untouched = home(monday, listOf(lastWeek), opened)
        assertTrue(untouched.editing)
        assertFalse(untouched.workout!!.edited)
        val swapped = opened.change { replace(it, shown.rows[0].id, "dip", "Dip") }
        val state = home(monday, listOf(lastWeek), swapped.copy(editing = false))
        assertFalse(state.editing)
        assertTrue(state.workout!!.edited)
        val exercise = state.workout.exercises[0]
        assertEquals("Dip" to "bench", exercise.row.exerciseName to exercise.row.substitutedFor)
        assertEquals(Prefill.StartLoad(null, LoadUnit.PLATES), exercise.previous)
        assertEquals(LoadUnit.PLATES, exercise.unit)
    }

    @Test fun theWeekKeepsThisWeeksLatestWorkoutToOpenForEachBox() {
        val records = listOf(
            lastWeek,
            session("early", monday, light = true),
            session("late", monday.plusDays(2), programId = "p1"),
            session("running", monday.plusDays(3), key = "pull", status = "in_progress"),
            session("clash", monday.plusDays(3), key = "legs", status = "conflict"),
            session("elsewhere", monday.plusDays(3), key = "pull", programId = "other"),
        )
        val week = homeWeek(program, null, monday.plusDays(4), records.history(), records.rows())
        assertEquals("Program", week.programName)
        assertEquals(mapOf("push" to "late", "legs" to "clash"), week.doneSessions)
        assertEquals(2, week.plan.done)
        assertEquals("pull", week.plan.suggestedKey)
        assertEquals(mapOf("push" to 50, "legs" to 50), week.doneMinutes)
        // Without times there is no length to show.
        val untimed = listOf(session("quick", monday, minutes = null))
        assertEquals(emptyMap<String, Int>(), homeWeek(program, null, monday, untimed.history(), untimed.rows()).doneMinutes)
    }

    @Test fun aFinishedWorkoutListsItsExercisesAgainstLastTime() {
        fun set(id: String, position: Int, reps: Double) = SetRow(id, "now", "slot", position, 40.0, "kg", reps, rir = 1)
        fun exercise(position: Int, id: String, sets: List<SetRow>, last: List<PastSet>) = ExerciseUi(
            SessionExerciseRow("now-$id", "now", position, id, id.replaceFirstChar { it.uppercase() }), sets,
            Prefill.StartLoad(null, LoadUnit.KG), SetSuggestion(null, LoadUnit.KG, null), null, null, emptyList(), null,
            comparison = mapOf(LoadUnit.KG to last))
        val last = listOf(PastSet(0, 40.0, LoadUnit.KG, 8.0, null, 1))
        val rows = doneExercises(listOf(exercise(1, "fly", emptyList(), last),
            exercise(0, "bench", listOf(set("b", 1, 9.0), set("a", 0, 7.0)), last)))
        assertEquals(listOf("Bench", "Fly"), rows.map { it.name })
        assertEquals(listOf(7.0, 9.0), rows[0].sets.map { it.reps })
        assertEquals(last, rows[0].last)
        assertEquals(emptyList<PastSet>() to emptyList<PastSet>(), rows[1].sets to rows[1].last)
        // A slot done twice is one line, compared with the same last time.
        val twice = doneExercises(listOf(exercise(0, "bench", listOf(set("a", 0, 7.0)), last),
            exercise(1, "bench", listOf(set("b", 0, 6.0)), last)))
        assertEquals(listOf(7.0, 6.0), twice.single().sets.map { it.reps })
    }

    @Test fun aWorkoutRecordedTodayIsComparedWithSetsFromBeforeIt() {
        val morning = session("first", monday, key = "pull", minutes = 20, sets = listOf("row" to listOf(25.0 to 6.0)))
        val later = session("today", monday, status = "finished", minutes = 52, sets = listOf(
            "bench" to listOf(40.0 to 9.0, 35.0 to 9.0), "fly" to emptyList()))
        // The later finish wins, wherever it sits in the list.
        val records = listOf(lastWeek, later, morning)
        val state = home(monday, records)
        assertEquals(HomeCard.DONE_TODAY, state.homeCard())
        val done = state.doneToday!!
        assertEquals("today", done.sessionId)
        assertEquals("Push" to 52, done.title to done.minutes)
        // The skipped fly is listed too, with nothing to compare.
        assertEquals(listOf("Bench", "Fly"), done.exercises.map { it.name })
        assertEquals(0 to 0, done.exercises[1].sets.size to done.exercises[1].last.size)
        val bench = done.exercises.first()
        assertEquals(listOf(9.0, 9.0), bench.sets.map { it.reps })
        assertEquals(listOf(8.0, 9.0), bench.last.map { it.reps })
        // Push and Pull are done this week, so tomorrow offers Legs.
        assertEquals("Legs", state.tomorrow)
        // A tapped box shows its card again; a running workout is not "done".
        assertEquals(HomeCard.WORKOUT, home(monday, records, HomeChoice("p2", monday, "push")).homeCard())
        assertNull(home(monday, listOf(session("running", monday, status = "in_progress"))).doneToday)
        assertNull(home(monday.plusDays(1), records).doneToday)
    }

    @Test fun usualMinutesIsTheMedianOfTheLastFourTimedRuns() {
        fun timed(daysAgo: Long, minutes: Int?, key: String = "push", programId: String = "p2") =
            session("$key$programId$daysAgo", monday.minusDays(daysAgo), key, minutes = minutes, programId = programId).row
        val ids = setOf("p1", "p2")
        val runs = listOf(timed(35, 10), timed(28, 90), timed(21, 60, programId = "p1"), timed(14, 50), timed(10, null), timed(7, 40),
            timed(6, 5, key = "pull"), timed(5, 5, programId = "other"))
        assertEquals(55, usualMinutes(runs, ids, "push"))
        assertEquals(50, usualMinutes(runs.filter { it.performedOn >= monday.minusDays(14).toString() } + timed(1, 70), ids, "push"))
        assertEquals(5, usualMinutes(runs, ids, "pull"))
        assertNull(usualMinutes(runs, ids, "legs"))
    }

    @Test fun theCardSaysNoUsualLengthUnderFiveMinutes() {
        fun shown(minutes: Int) = home(monday, listOf(session("short", monday.minusDays(7), minutes = minutes))).workout!!
        assertNull(shown(4).usualMinutes)
        assertEquals(5, shown(5).usualMinutes)
    }

    @Test fun aLightDayIsMarkedOnTheDoneWorkout() {
        assertFalse(home(monday, listOf(session("heavy", monday))).doneToday!!.light)
        assertTrue(home(monday, listOf(session("easy", monday, light = true))).doneToday!!.light)
    }

    @Test fun theMainCardGoesByCurrentWorkoutThenTapThenDoneThenSunday() {
        assertEquals(HomeCard.RUNNING, homeCard("in_progress", "push", doneToday = true, sunday = true))
        for (status in listOf("finished", "pushed", "conflict", "conflict_deleted"))
            assertEquals(status, HomeCard.FINISHED, homeCard(status, "push", doneToday = true, sunday = true))
        assertEquals(HomeCard.WORKOUT, homeCard(null, "push", doneToday = true, sunday = true))
        assertEquals(HomeCard.DONE_TODAY, homeCard(null, null, doneToday = true, sunday = true))
        assertEquals(HomeCard.REST, homeCard(null, null, doneToday = false, sunday = true))
        assertEquals(HomeCard.WORKOUT, homeCard(null, null, doneToday = false, sunday = false))
        assertEquals(HomeCard.RUNNING, WorkoutUiState.Session(session("s", monday, status = "in_progress").row,
            emptyList(), emptyList()).homeCard())
        assertNull(WorkoutUiState.Loading.homeCard())
        assertNull(WorkoutUiState.NoProgram.homeCard())
    }

    @Test fun theCloudMarkNeedsASignedInAccountAndNothingLeftToSend() {
        val signedIn = CloudState.SignedIn("", "owner")
        val sent = ProgressUiState(loading = false, checkIns = listOf(CheckInRow("c", "2026-11-16", 70.0)))
        assertTrue(cloudDone(signedIn, unsentWorkout = false, sent))
        for (account in listOf(CloudState.Loading, CloudState.SignedOut, CloudState.NotConfigured))
            assertFalse(cloudDone(account, false, sent))
        assertFalse(cloudDone(signedIn, true, sent))
        assertFalse(cloudDone(signedIn, false, sent.copy(loading = true)))
        assertFalse(cloudDone(signedIn, false, sent.copy(pendingCheckInDeletion = true)))
        assertFalse(cloudDone(signedIn, false, sent.copy(checkIns = listOf(CheckInRow("c", "2026-11-16", 70.0, pending = true)))))
        for (status in listOf("finished", "conflict", "conflict_deleted"))
            assertTrue(status, unsent(session("s", monday, status = status).row))
        for (status in listOf("in_progress", "pushed"))
            assertFalse(status, unsent(session("s", monday, status = status).row))
    }

    @Test fun theDayChangesAtLocalMidnight() {
        val zone = ZoneOffset.ofHours(5)
        fun left(hour: Int, minute: Int) = millisToMidnight(LocalDateTime.of(2026, 11, 16, hour, minute).toInstant(zone), zone)
        assertEquals(60_000L, left(23, 59))
        assertEquals(86_400_000L, left(0, 0))
    }
}
