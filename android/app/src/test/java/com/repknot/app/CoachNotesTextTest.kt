package com.repknot.app

import com.repknot.domain.CoachNoteItem
import com.repknot.domain.groupCoachNotes
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoachNotesTextTest {
    @Test fun dates() {
        val today = LocalDate.of(2026, 11, 12)
        assertEquals("12 Nov", coachNoteDate("2026-11-12T12:00:00Z", ZoneId.of("UTC"), today))
        assertEquals("12 Nov 2025", coachNoteDate("2025-11-12T12:00:00Z", ZoneId.of("UTC"), today))
        assertEquals("12 Nov", coachNoteDate("2026-11-11T23:30:00Z", ZoneId.of("Europe/Paris"), today))
        assertNull(coachNoteDate("invalid", ZoneId.of("UTC"), today))
    }
    @Test fun briefKeepsPublishedContext() {
        assertEquals("Pause at the top." to "Compare matching reps. Log setup changes.",
            coachNoteLines("Pause at the top. Compare matching reps. Log setup changes."))
        assertEquals("Pause at the top" to "Keep the same setup\nLog any changes.",
            coachNoteLines("Pause at the top\nKeep the same setup\nLog any changes."))
        assertEquals("Keep the same setup" to "", coachNoteLines("Keep the same setup"))
    }

    @Test fun homeCueAdvancesFromTodayToGeneralAndIgnoresOtherWorkouts() {
        val notes = listOf(
            CoachNoteItem("focus", "Lower cue", "squat", 0),
            CoachNoteItem("focus", "General cue", null, 1),
            CoachNoteItem("focus", "First row cue. Context here.", "row", 2),
            CoachNoteItem("focus", "Second row cue", "row", 3),
        )
        val today = setOf("row")
        assertEquals("First row cue.", coachHomeCue(groupCoachNotes(notes, today)))
        assertEquals("Second row cue", coachHomeCue(groupCoachNotes(notes, today, setOf(2))))
        assertEquals("General cue", coachHomeCue(groupCoachNotes(notes, today, setOf(2, 3))))
        assertNull(coachHomeCue(groupCoachNotes(notes, today, setOf(1, 2, 3))))
    }
    @Test fun exerciseNameRequiresKnownId() {
        val item = CoachNoteItem("focus", "Cue", "row", 0)
        assertEquals("Row", coachCueExercise(item, mapOf("row" to "Row")))
        assertNull(coachCueExercise(item.copy(exerciseId = null), mapOf("row" to "Row")))
        assertNull(coachCueExercise(item, emptyMap()))
    }

    @Test fun headlineOnlyShowsWhenDistinctAndItemsExist() {
        val item = CoachNoteItem("focus", "Keep steady. More context.", null, 0)
        val note = CoachNoteUi("id", "date", null, "A different headline", listOf(item))
        assertEquals("A different headline", briefHeadline(note))
        assertNull(briefHeadline(note.copy(headline = "  ")))
        assertNull(briefHeadline(note.copy(headline = "  KEEP STEADY!  ")))
        assertNull(briefHeadline(note.copy(items = emptyList())))
    }

    @Test fun labels() {
        assertEquals(listOf("Go up", "Hold", "Technique", "Recovery", "Focus", "Focus"),
            listOf("progress", "hold", "technique", "recovery", "focus", "other").map(::kindLabel))
    }
}
