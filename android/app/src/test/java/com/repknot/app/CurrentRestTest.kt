package com.repknot.app

import com.repknot.data.SessionExerciseRow
import com.repknot.data.SessionRow
import com.repknot.data.SetRow
import com.repknot.domain.LoadUnit
import com.repknot.domain.Prefill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CurrentRestTest {
    private val row = SessionRow("s", "2026-11-02", "Workout", null, "in_progress", 1, 0, null, null, null, null)
    private val set = SetRow("a", "s", "e", 0, null, null, null, loggedAt = 10_000)
    private val press = ExerciseUi(
        SessionExerciseRow("e", "s", 0, "press", "Press"), listOf(set), Prefill.StartLoad(null, LoadUnit.KG),
        SetSuggestion(null, LoadUnit.KG, null), null, null, emptyList(), 180)
    private val raise = press.copy(row = SessionExerciseRow("f", "s", 1, "raise", "Raise"),
        sets = listOf(set.copy(id = "b", sessionExerciseId = "f", loggedAt = 5_000)), programRestS = null)
    private val session = WorkoutUiState.Session(row, listOf(press, raise), emptyList())
    private val saved = mapOf("press" to 120, "raise" to 90)
    private val key = CurrentRestKey("s", "a", "e", "press", 10_000, 120)

    @Test fun onlyAppliedExtensionSurvivesRestartAndLoading() {
        var disk: String? = null
        fun restart() = CurrentRestStore(disk) { disk = it }
        val first = restart()
        first.refresh(session, saved)
        assertNull(disk)
        assertEquals(true, first.apply(key, "e", CurrentRestAction.Add, 11_000))
        assertEquals(false, first.apply(key, "e", CurrentRestAction.Add, 11_001))
        val restored = restart()
        restored.refresh(WorkoutUiState.Loading, saved)
        restored.refresh(session, saved)
        assertEquals(CurrentRest(key, key), restored.state.value)
        assertEquals(false, restored.apply(key, "e", CurrentRestAction.Undo, 130_000))
        assertEquals(true, restored.apply(key, "e", CurrentRestAction.Undo, 12_000))
        assertNull(disk)
        assertNull(restored.state.value.extension)
    }

    @Test fun staleOrMalformedIdentityIsRemovedAndCannotReactivate() {
        var disk: String? = null
        val first = CurrentRestStore(null) { disk = it }
        first.refresh(session, saved)
        first.apply(key, "e", CurrentRestAction.Add, 11_000)
        val applied = requireNotNull(disk)
        for ((workout, defaults) in listOf(
            session to emptyMap(),
            session.copy(exercises = listOf(press.copy(sets = listOf(set.copy(id = "new"))))) to saved,
            session.copy(row = row.copy(status = "finished")) to saved,
            WorkoutUiState.NoProgram to saved,
        )) {
            disk = applied
            val store = CurrentRestStore(disk) { disk = it }
            store.refresh(workout, defaults)
            assertNull(disk)
            store.refresh(session, saved)
            assertNull(store.state.value.extension)
        }
        disk = applied.dropLast(1)
        val malformed = CurrentRestStore(disk) { disk = it }
        malformed.refresh(session, saved)
        assertNull(malformed.state.value.extension)
        assertNull(disk)
    }

    @Test fun extensionAndUndoUseOriginalOverridesForBothTimerAndAlert() {
        assertEquals(key, currentRestKey(session, saved))
        assertEquals(key.copy(baseTargetS = 180), currentRestKey(session, emptyMap()))
        val effective = effectiveRestOverrides(session, saved, key)
        assertEquals(mapOf("press" to 150, "raise" to 90), effective)
        assertEquals(RestAlertPlan(160_000, "Press", 150), restAlertPlan(session, effective))
        assertEquals(150, restTargetS("press", press.programRestS, effective))
        assertEquals(90, restTargetS("raise", raise.programRestS, effective))
        assertEquals(CurrentRestAction.Undo, currentRestAction(key, key, "e", 11_000, key))
        val undone = effectiveRestOverrides(session, saved, null)
        assertEquals(RestAlertPlan(130_000, "Press", 120), restAlertPlan(session, undone))
        assertEquals(mapOf("press" to 120, "raise" to 90), saved)
    }

    @Test fun bothActionsRequireOriginalWindowAndSelection() {
        for (active in listOf(null, key)) {
            fun action(now: Long, selected: String? = "e") = currentRestAction(key, key, selected, now, active)
            val expected = if (active == null) CurrentRestAction.Add else CurrentRestAction.Undo
            assertNull(action(9_999))
            assertEquals(expected, action(10_000))
            assertEquals(expected, action(129_999))
            assertNull(action(130_000))
            assertNull(action(160_001))
            assertNull(action(11_000, "f"))
            assertNull(action(11_000, null))
        }
        val overtime = restState(161_000, row.status, press.sets)!!
        val target = restTargetS("press", press.programRestS, effectiveRestOverrides(session, saved, key))
        assertEquals(1L, overtime.elapsedS - target)
    }

    @Test fun changedIdentityOrTargetInvalidatesDialogAndExtension() {
        val later = raise.copy(sets = listOf(raise.sets.single().copy(loggedAt = 12_000)))
        for (changed in listOf(
            session.copy(exercises = listOf(press.copy(sets = listOf(set.copy(id = "new"))))),
            session.copy(exercises = listOf(press.copy(sets = listOf(set.copy(loggedAt = 11_000))))),
            session.copy(exercises = listOf(press.copy(row = press.row.copy(exerciseId = "other")))),
            session.copy(exercises = listOf(press, later)),
            session.copy(row = row.copy(status = "finished")),
        )) {
            val latest = currentRestKey(changed, saved)
            assertNull(currentRestAction(key, latest, "e", 13_000, null))
            assertNull(currentRestAction(key, latest, "e", 13_000, key))
            assertEquals(saved, effectiveRestOverrides(changed, saved, key))
        }
        assertNull(currentRestKey(session.copy(row = row.copy(status = "finished")), saved))
        val changed = saved + ("press" to 60)
        val latest = currentRestKey(session, changed)
        assertNull(currentRestAction(key, latest, "e", 11_000, null))
        assertNull(currentRestAction(latest, latest, "e", 11_000, key))
        assertEquals(changed, effectiveRestOverrides(session, changed, key))
        assertEquals(RestAlertPlan(102_000, "Raise", 90), restAlertPlan(session.copy(exercises = listOf(press, later)), saved))
    }

    @Test fun ambiguousOrInvalidLatestSetCannotBeExtended() {
        fun derive(vararg sets: SetRow) = currentRestKey(session.copy(exercises = listOf(press.copy(sets = sets.toList()))), saved)
        assertNull(derive())
        assertNull(derive(set.copy(loggedAt = null)))
        assertNull(derive(set, set.copy(id = "b")))
        assertNull(derive(set.copy(sessionId = "other")))
        assertNull(derive(set.copy(sessionExerciseId = "other")))
        assertNull(derive(set.copy(id = " ")))
        assertNull(derive(set.copy(loggedAt = -1)))
        assertNull(derive(set.copy(loggedAt = Long.MAX_VALUE - 120_000)))
        assertEquals(Long.MAX_VALUE - 150_000, derive(set.copy(loggedAt = Long.MAX_VALUE - 150_000))!!.loggedAt)
    }

    @Test fun onlyTargetsWithRoomForThirtySecondsAreSupported() {
        fun derive(seconds: Int) = currentRestKey(session, mapOf("press" to seconds))
        assertNull(derive(0))
        assertEquals(1, derive(1)!!.baseTargetS)
        assertEquals(870, derive(870)!!.baseTargetS)
        assertNull(derive(871))
        assertNull(derive(Int.MAX_VALUE))
    }
}
