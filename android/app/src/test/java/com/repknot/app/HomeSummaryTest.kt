package com.repknot.app

import com.repknot.domain.BodySummary
import com.repknot.domain.BodyTrend
import com.repknot.domain.BodyVerdict
import com.repknot.domain.DipAlert
import com.repknot.domain.DipAlertKind
import com.repknot.domain.ExerciseProgress
import com.repknot.domain.LoadUnit
import com.repknot.domain.Moved
import com.repknot.domain.PastSet
import com.repknot.domain.ProgressReason
import com.repknot.domain.ProgressStatus
import com.repknot.domain.WaistStatus
import com.repknot.domain.WaistTrend
import com.repknot.domain.WeekPlan
import com.repknot.domain.WeekSlot
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import java.time.Month
import org.junit.Assert.*
import org.junit.Test

class HomeSummaryTest {
    // 2026-11-18 is a Wednesday.
    private val wednesday = LocalDate.of(2026, 11, 18)
    private val monday = wednesday.minusDays(2)

    private fun plan(today: LocalDate, suggested: String?, vararg done: Pair<String, LocalDate>) =
        WeekPlan(today, listOf("push", "pull", "legs", "push2").map { key ->
            val on = done.toMap()[key]
            WeekSlot(key, key, on, if (on == null) 0 else 1)
        }, suggested)

    @Test fun doneBoxesKeepTheirDayTheSuggestionIsTodayAndTheRestFollow() {
        val boxes = weekBoxes(plan(wednesday, "legs", "push" to monday, "pull" to monday.plusDays(1)), "legs")
        assertEquals(listOf(
            WeekBox("push", "push", false, monday, null),
            WeekBox("pull", "pull", false, monday.plusDays(1), null),
            WeekBox("legs", "legs", true, null, null),
            WeekBox("push2", "push2", false, null, THURSDAY)), boxes)
    }

    @Test fun aPickedDoneBoxSaysTodayAndTheOpenOnesMoveLater() {
        val boxes = weekBoxes(plan(wednesday, "legs", "push" to monday), "push")
        assertEquals(listOf(true, false, false, false), boxes.map { it.today })
        assertNull("Today, not the day it was done", boxes[0].doneOn)
        assertEquals(listOf(null, THURSDAY, FRIDAY, SATURDAY), boxes.map { it.plannedOn })
    }

    @Test fun afterTodaysWorkoutTheNextOneGetsTomorrow() {
        val today = plan(wednesday, "pull", "push" to wednesday)
        assertNull(todayKey(null, doneToday = true, suggested = "pull"))
        val boxes = weekBoxes(today, todayKey(null, doneToday = true, suggested = "pull"))
        assertEquals(listOf(null, THURSDAY, FRIDAY, SATURDAY), boxes.map { it.plannedOn })
        assertTrue(boxes.none { it.today })
        assertEquals("legs", todayKey("legs", doneToday = true, suggested = "pull"))
        assertEquals("pull", todayKey(null, doneToday = false, suggested = "pull"))
        // Later boxes get days only while days last.
        val saturday = weekBoxes(plan(wednesday.plusDays(3), "push"), "push")
        assertTrue(saturday.all { it.plannedOn == null })
        assertEquals(listOf(null, THURSDAY), weekBoxes(plan(wednesday, "push"), "push").take(2).map { it.plannedOn })
        assertEquals(WEDNESDAY, weekBoxes(plan(monday.plusDays(1), "push"), "push")[1].plannedOn)
    }

    @Test fun onlyAPickThatShowsAnotherCardCanBeUndone() {
        assertFalse(canUnpick(null, doneToday = false, suggested = "push"))
        // The picked suggestion is the day's own card already, edits and all.
        assertFalse(canUnpick("push", doneToday = false, suggested = "push"))
        assertTrue(canUnpick("legs", doneToday = false, suggested = "push"))
        // After a workout, or on a rest day, the day's own card is not a workout.
        assertTrue(canUnpick("push", doneToday = true, suggested = "push"))
        assertTrue(canUnpick("push", doneToday = false, suggested = null))
    }

    private fun item(id: String, status: ProgressStatus = ProgressStatus.MAINTAINING, streak: Int = 0, days: Long = 3) =
        ExerciseProgress(id, "Name $id", LoadUnit.KG, status, ProgressReason.FewSessions(1), streak, days, emptyList(), emptySet())

    private val items = listOf(item("fall", ProgressStatus.POSSIBLE_DECLINE), item("up", streak = 2),
        item("other-up", streak = 3), item("hold"), item("stale", ProgressStatus.POSSIBLE_DECLINE, streak = 4, days = 20))
    private fun alert(kind: DipAlertKind) = DipAlert(kind, emptyList())

    @Test fun strengthCountsTodaysReadyLiftsAndEverySlippingOne() {
        val state = ProgressUiState(loading = false, items = items)
        assertEquals(Strength(false, 1, listOf("Name fall"), null), strength(state, setOf("up", "stale", "hold")))
        // A day without lifts counts every ready one.
        assertEquals(2, strength(state, null).ready)
        assertEquals(0, strength(state, emptySet()).ready)
    }

    @Test fun slippingNeedsARealAlertOrTwoLiftsThatNeedALook() {
        val one = ProgressUiState(loading = false, items = items)
        assertEquals(false, strength(one, null).slipping)
        assertEquals(false, strength(one.copy(dipAlert = alert(DipAlertKind.NOTICE)), null).slipping)
        assertEquals(alert(DipAlertKind.NOTICE), strength(one.copy(dipAlert = alert(DipAlertKind.NOTICE)), null).alert)
        for (kind in listOf(DipAlertKind.PATTERN, DipAlertKind.PERSISTING, DipAlertKind.FAST_LOSS))
            assertEquals(kind.name, true, strength(one.copy(dipAlert = alert(kind)), null).slipping)
        val two = one.copy(items = items + item("fall2", ProgressStatus.POSSIBLE_DECLINE))
        assertEquals(true, strength(two, null).slipping)
        assertNull("Nothing recorded", strength(ProgressUiState(loading = false), null).slipping)
    }

    @Test fun marksAreTheTwoProgressGroupsAndAnOpenCoachNote() {
        assertEquals(listOf(Mark.GO_UP), marks("up", items, hasNote = false))
        assertEquals(listOf(Mark.SLIPPING, Mark.COACH), marks("fall", items, hasNote = true))
        assertEquals(listOf(Mark.COACH), marks("hold", items, hasNote = true))
        // Not trained lately, or never recorded: no mark.
        assertEquals(emptyList<Mark>(), marks("stale", items, hasNote = false))
        assertEquals(emptyList<Mark>(), marks("new", items, hasNote = false))
    }

    @Test fun exerciseNamesGoLowerInsideASentenceExceptNamesOfTheirOwn() {
        assertEquals("triceps pushdown", midSentence("Triceps pushdown"))
        for (name in listOf("Romanian deadlift", "RDL", "T-bar row", "EZ-bar curl", "")) assertEquals(name, midSentence(name))
    }

    private fun done(name: String, today: Double, before: Double?) = DoneExercise(name, name,
        listOf(PastSet(0, 20.0, LoadUnit.KG, today, null, null)),
        listOfNotNull(before?.let { PastSet(0, 20.0, LoadUnit.KG, it, null, null) }))

    @Test fun theDoneCardListsEveryExerciseWithItsChange() {
        val skipped = DoneExercise("Fly", "Fly", emptyList(), emptyList())
        val rows = movedRows(listOf(done("Squat", 8.0, 8.0), done("Deadlift", 9.0, 8.0), done("Press", 8.0, 8.0),
            done("Raise", 8.0, null), skipped))
        assertEquals(listOf(MovedRow("Squat", Moved.Same), MovedRow("Deadlift", Moved.Reps(1.0)),
            MovedRow("Press", Moved.Same), MovedRow("Raise", Moved.First), MovedRow("Fly", null)), rows)
    }

    @Test fun aRunningExerciseIsCompleteAsTheLoggerCountsIt() {
        assertEquals(SetsDone(1, 3, false), setsDone(1, 3))
        assertEquals(SetsDone(3, 3, true), setsDone(3, 3))
        assertTrue(setsDone(4, 3).complete)
        // An exercise added without a plan is done once it has a set.
        assertEquals(SetsDone(0, null, false), setsDone(0, null))
        assertEquals(SetsDone(1, null, true), setsDone(1, null))
    }

    private fun summary(toGoal: Double?, goalDate: LocalDate? = null) = BodySummary(
        BodyTrend(86.0, wednesday, -0.3), null, 80.0, toGoal, goalDate, null, BodyVerdict.ON_TRACK)

    @Test fun theWaistCardSaysWhatTheFlagFound() {
        val since = LocalDate.of(2026, 10, 25)
        val flat = waistCard(WaistStatus(WaistTrend.FLAT, 5, since), summary(6.0))
        assertEquals(WaistCard(WaistTag.FLAT, 5, WaistAdvice.Flat(Since(MonthPart.LATE, Month.OCTOBER), 5), 6.0, since), flat)
        // The long trend alone has no first reading to name.
        assertEquals(WaistAdvice.Flat(null, 12), waistCard(WaistStatus(WaistTrend.FLAT, 12), summary(6.0)).advice)
        val up = waistCard(WaistStatus(WaistTrend.UP, 6, since), summary(6.0))
        assertEquals(WaistTag.UP to null, up.tag to up.weeks)
        assertEquals(WaistAdvice.Up(Since(MonthPart.LATE, Month.OCTOBER)), up.advice)
        assertEquals(since, up.highlightFrom)
    }

    @Test fun aFallingWaistShowsTheGoalDateAndTheOtherStatesKeepTheirTag() {
        val date = LocalDate.of(2027, 3, 1)
        val down = waistCard(WaistStatus(WaistTrend.DOWN), summary(6.0, date))
        assertEquals(WaistCard(WaistTag.DOWN, null, WaistAdvice.OnCourse(80.0, date), 6.0, null), down)
        assertNull(waistCard(WaistStatus(WaistTrend.DOWN), summary(6.0)).advice)
        assertEquals(WaistCard(WaistTag.GOAL_REACHED, null, WaistAdvice.GoalReached, null, null),
            waistCard(WaistStatus(WaistTrend.GOAL_REACHED), summary(-0.5)))
        assertEquals(WaistTag.TOO_FAST, waistCard(WaistStatus(WaistTrend.TOO_FAST), summary(6.0)).tag)
        assertEquals(WaistCard(null, null, WaistAdvice.NoTrend, 6.0, null), waistCard(WaistStatus(WaistTrend.UNCLEAR), summary(6.0)))
        assertEquals(WaistCard(null, null, null, null, null), waistCard(WaistStatus(WaistTrend.NO_DATA), null))
    }

    @Test fun aStretchStartsEarlyMidOrLateInItsMonth() {
        val month = LocalDate.of(2026, 12, 1)
        assertEquals(listOf(MonthPart.EARLY, MonthPart.EARLY, MonthPart.MID, MonthPart.MID, MonthPart.LATE),
            listOf(1, 10, 11, 20, 21).map { since(month.withDayOfMonth(it)).part })
    }

    @Test fun theRunningCardPointsAtTheSetTheLoggerWould() {
        val rows = listOf(ExerciseCompletion("a", 3, 3), ExerciseCompletion("b", 3, 1), ExerciseCompletion("c", null, 0))
        assertEquals(NextSet("b", 2, 3), nextSet(rows, lastLogged = "b"))
        // The exercise just finished hands over to the next one.
        assertEquals(NextSet("b", 2, 3), nextSet(rows, lastLogged = "a"))
        assertEquals(NextSet("c", 1, null), nextSet(listOf(rows[0], ExerciseCompletion("c", null, 0)), lastLogged = "a"))
        assertNull(nextSet(listOf(ExerciseCompletion("a", 3, 3)), lastLogged = "a"))
    }

    @Test fun theWeeklyWeightChangeIsOneSignedDecimal() {
        assertEquals("−0.1", weeklyChange(-0.12))
        assertEquals("+0.3", weeklyChange(0.25))
        assertEquals("0", weeklyChange(-0.02))
    }
}
