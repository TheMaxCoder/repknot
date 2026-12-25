package com.repknot.app

import com.repknot.data.SessionExerciseRow
import com.repknot.data.insertAt
import com.repknot.data.moveTo
import com.repknot.domain.LoadUnit
import com.repknot.domain.Prefill
import com.repknot.domain.Prescription
import com.repknot.domain.Program
import com.repknot.domain.ProgramWorkout
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

/** "Editing before Start" (task 109): what the tapped box and the draft keep, and what Start accepts. */
class HomeDraftTest {
    private val monday = LocalDate.of(2026, 11, 16)
    private val push = ProgramWorkout("push", "Push", 0, listOf(
        Prescription(0, "bench", "Bench", 3, 5, 8, 1, 2, 30.0, LoadUnit.KG),
        Prescription(1, "fly", "Fly", 2, 10, 15, 1, 2, 6.0, LoadUnit.PLATES),
        Prescription(2, "dip", "Dip", 3, 6, 10, 1, 2, null, LoadUnit.BODYWEIGHT)))
    private val program = Program("p1", listOf(push))
    private val base = baseRows(monday, program, push)

    private fun shown(rows: List<SessionExerciseRow> = base, programId: String = "p1", date: LocalDate = monday, key: String = "push") =
        HomeWorkout(programId, date, key, "Push", rows.map {
            HomeExercise(it, LoadUnit.KG, Prefill.StartLoad(null, LoadUnit.KG), null)
        }, edited = rows != base, usualMinutes = null)

    @Test fun baseRowsAreTheSameEveryTimeAndFollowTheProgram() {
        assertEquals(base, baseRows(monday, program, push))
        assertEquals(listOf("Bench", "Fly", "Dip"), base.map { it.exerciseName })
        assertEquals(listOf(0, 1, 2), base.map { it.position })
        assertEquals(base.size, base.map { it.id }.toSet().size)
        assertTrue(base.all { it.sessionId == "" })
    }

    @Test fun tappingTheSameBoxKeepsTheEditsAndAnotherBoxDropsThem() {
        val opened = openEditor(null, shown())
        assertEquals(HomeChoice("p1", monday, "push", base, editing = true), opened)
        val edited = opened.change { moveTo(it, base[2].id, 0) }
        assertSame(edited, pick(edited, "p1", monday, "push"))
        val other = pick(edited, "p1", monday, "pull")
        assertEquals(HomeChoice("p1", monday, "pull"), other)
        assertNull(other.rows)
        // Back again: the edits are gone.
        assertNull(pick(other, "p1", monday, "push").rows)
        // Another day or version starts fresh too.
        assertNull(pick(edited, "p1", monday.plusDays(1), "push").rows)
        assertNull(pick(edited, "p2", monday, "push").rows)
    }

    @Test fun reopeningTheEditorKeepsEarlierEdits() {
        val edited = openEditor(null, shown()).change { moveTo(it, base[2].id, 0) }.copy(editing = false)
        val again = openEditor(edited, shown(edited.rows!!))
        assertEquals(edited.rows, again.rows)
        assertTrue(again.editing)
        // A draft of another workout is not carried into this one.
        assertEquals(base, openEditor(edited.copy(key = "pull"), shown()).rows)
    }

    @Test fun removalUndoWorksOnTheDraftAndGoesWithIt() {
        val opened = openEditor(null, shown())
        val removed = opened.without(base[1].id)
        assertEquals(listOf("Bench", "Dip"), removed.rows!!.map { it.exerciseName })
        assertEquals(listOf(0, 1), removed.rows.map { it.position })
        assertEquals(base, removed.withRemovedBack().rows)
        assertNull(removed.withRemovedBack().removed)
        // Undo works once.
        assertEquals(removed.withRemovedBack(), removed.withRemovedBack().withRemovedBack())
        assertSame(opened, opened.without("missing"))
        // Reset and another box drop the undo with the draft.
        assertNull(removed.reset().rows)
        assertNull(removed.reset().withRemovedBack().rows)
        assertNull(pick(removed, "p1", monday, "pull").removed)
        assertEquals(HomeChoice("p1", monday, "push"), removed.reset())
        // Without a draft there is nothing to change.
        val picked = HomeChoice("p1", monday, "push")
        assertSame(picked, picked.without(base[0].id))
        assertNull(picked.change { it }.rows)
    }

    @Test fun aChoiceBelongsToOneDayAndOneProgramVersion() {
        val picked = HomeChoice("p1", monday, "push")
        assertTrue(picked.appliesTo("p1", monday))
        assertFalse(picked.appliesTo("p1", monday.plusDays(1)))
        assertFalse(picked.appliesTo("p2", monday))
        assertFalse(picked.appliesTo(null, monday))
        // The owner is told only when edits are lost to a new version.
        assertFalse(lostToNewProgram(picked, "p2"))
        val edited = openEditor(picked, shown())
        assertTrue(lostToNewProgram(edited, "p2"))
        assertTrue(lostToNewProgram(edited, null))
        assertFalse(lostToNewProgram(edited, "p1"))
    }

    @Test fun startGoesAheadOnlyWhileHomeStillShowsWhatWasTapped() {
        val tapped = shown()
        assertTrue(stillShown(tapped, shown()))
        assertFalse(stillShown(tapped, null))
        assertFalse("new day", stillShown(tapped, shown(date = monday.plusDays(1))))
        assertFalse("new program version", stillShown(tapped, shown(programId = "p2")))
        assertFalse("another box", stillShown(tapped, shown(key = "pull")))
        val moved = shown(moveTo(base, base[2].id, 0))
        assertFalse("edited since", stillShown(tapped, moved))
        assertFalse("reset since", stillShown(moved, tapped))
        assertTrue(stillShown(moved, shown(moveTo(base, base[2].id, 0))))
        val added = insertAt(base, SessionExerciseRow("new", "", 0, "curl", "Curl"), 3)
        assertFalse(stillShown(tapped, shown(added)))
        // Previous values are only shown: a change in them does not stop Start.
        val refreshed = tapped.copy(exercises = tapped.exercises.map { it.copy(previous = Prefill.StartLoad(1.0, LoadUnit.KG)) })
        assertTrue(stillShown(tapped, refreshed))
    }

    @Test fun reorderAfterResetEditsTheCardAsItIsNow() {
        val edited = openEditor(null, shown()).change { moveTo(it, base[2].id, 0) }.copy(editing = false)
        val tapped = shown(edited.rows!!)
        // Reset ran first: the card is the program's again, and the discarded rows stay discarded.
        val opened = editorFor(edited.reset(), shown(), tapped)!!
        assertEquals(base, opened.rows)
        assertTrue(opened.editing)
        // Nothing ran in between: the edits are kept.
        assertEquals(edited.rows, editorFor(edited, shown(edited.rows), tapped)!!.rows)
        // By now Home shows something else, or nothing.
        assertNull(editorFor(edited, shown(key = "pull"), tapped))
        assertNull(editorFor(edited, shown(date = monday.plusDays(1)), tapped))
        assertNull(editorFor(edited, shown(programId = "p2"), tapped))
        assertNull(editorFor(edited, null, tapped))
    }

    @Test fun clearingThePickDropsItsDraftAndRemovalUndo() {
        val removed = openEditor(null, shown()).without(base[1].id)
        assertNotNull(removed.removed)
        assertNull(unpicked(removed, "push"))
        // A clear queued for a box that is no longer picked does nothing.
        assertSame(removed, unpicked(removed, "pull"))
        assertNull(unpicked(null, "push"))
    }

    @Test fun startWritesOnlyForTheDayAndVersionItRead() {
        assertTrue(stillCurrent(monday, monday, "p1", "p1"))
        assertFalse(stillCurrent(monday, monday.plusDays(1), "p1", "p1"))
        assertFalse(stillCurrent(monday, monday, "p1", "p2"))
        assertFalse(stillCurrent(monday, monday, "p1", null))
    }

    @Test fun startStoresTheShownRowsUnderTheNewWorkoutWithTheirOwnIds() {
        var next = 0
        val rows = shown(moveTo(base, base[2].id, 0))
        val stored = startedRows(rows, "session") { "id${next++}" }
        assertEquals(listOf("id0", "id1", "id2"), stored.map { it.id })
        assertTrue(stored.all { it.sessionId == "session" })
        assertEquals(listOf("Dip", "Bench", "Fly"), stored.map { it.exerciseName })
        assertEquals(listOf(0, 1, 2), stored.map { it.position })
        assertEquals(rows.rows.map { it.plannedSets to it.plannedLoad }, stored.map { it.plannedSets to it.plannedLoad })
    }
}
