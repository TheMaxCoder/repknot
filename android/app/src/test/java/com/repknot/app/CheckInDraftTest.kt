package com.repknot.app

import com.repknot.data.CheckInRow
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.*
import org.junit.Test

class CheckInDraftTest {
    private val today = LocalDate.of(2026, 11, 16)
    // Newest first, as the progress state lists them; the latest waist is older than the latest weight.
    private val checkIns = listOf(CheckInRow("c", "2026-11-13", weightKg = 71.3), CheckInRow("b", "2026-11-11", waistCm = 80.75),
        CheckInRow("a", "2026-11-09", weightKg = 72.0, waistCm = 81.0))
    private val saves = mutableListOf<List<String>>()
    private val add = { date: String, weight: String, waist: String, notes: String ->
        saves.add(listOf(date, weight, waist, notes))
        true
    }
    private val opened = CheckInDraft(today).withReadings(checkIns)

    @Test fun dialsStartAtTheLastReadingOfEachAndAreNotSet() {
        assertEquals(Dial(71.3), opened.weight)
        assertEquals(Dial(80.75), opened.waist)
        assertEquals("71.3" to "80.75", opened.shown(CheckInField.WEIGHT) to opened.shown(CheckInField.WAIST))
        assertEquals("" to "", opened.entered(CheckInField.WEIGHT) to opened.entered(CheckInField.WAIST))
    }

    @Test fun untouchedValuesAreNeverSaved() {
        assertFalse(opened.canSave)
        assertSame(opened, opened.save(today, add))
        assertTrue(saves.isEmpty())
        val weighed = opened.swiped(CheckInField.WEIGHT, 1)
        assertTrue(weighed.canSave)
        weighed.save(today, add)
        // The waist was not touched: its old value is not dated today.
        assertEquals(listOf(listOf("2026-11-16", "71.4", "", "")), saves)
    }

    @Test fun aSwipeStepsWeightByATenthAndWaistByAQuarter() {
        assertEquals(Dial(71.0, set = true), opened.swiped(CheckInField.WEIGHT, -3).weight)
        assertEquals(Dial(81.25, set = true), opened.swiped(CheckInField.WAIST, 2).waist)
        var draft = opened
        repeat(10) { draft = draft.swiped(CheckInField.WEIGHT, 1) }
        assertEquals("72.3", draft.entered(CheckInField.WEIGHT))
        // Back to the same number after a swipe still counts as set.
        assertEquals(Dial(71.3, set = true), opened.swiped(CheckInField.WEIGHT, 1).swiped(CheckInField.WEIGHT, -1).weight)
        assertSame(opened, opened.swiped(CheckInField.WEIGHT, 0))
    }

    @Test fun tapAndConfirmSetsTheShownOrTypedValue() {
        val confirmed = opened.confirmed(CheckInField.WAIST)!!
        assertEquals(Dial(80.75, set = true), confirmed.waist)
        assertEquals("80.75", confirmed.entered(CheckInField.WAIST))
        assertEquals(Dial(69.5, set = true), opened.confirmed(CheckInField.WEIGHT, "69,5")!!.weight)
        for (typed in listOf("", "abc", "0", "-3", "1000")) assertNull(typed, opened.confirmed(CheckInField.WEIGHT, typed))
    }

    @Test fun anOpeningSavesOnce() {
        val ready = opened.swiped(CheckInField.WEIGHT, -1).confirmed(CheckInField.WAIST)!!
        val saved = ready.save(today, add)
        assertTrue(saved.saved)
        assertFalse(saved.canSave)
        assertSame(saved, saved.save(today, add))
        assertFalse(saved.swiped(CheckInField.WEIGHT, 1).canSave)
        assertEquals(listOf(listOf("2026-11-16", "71.2", "80.75", "")), saves)
    }

    @Test fun aRefusedSaveLeavesTheCardOpenToTryAgain() {
        val ready = opened.confirmed(CheckInField.WEIGHT)!!
        assertSame(ready, ready.save(today) { _, _, _, _ -> false })
        assertTrue(ready.canSave)
    }

    @Test fun withoutAnEarlierReadingADialIsEmptyUntilTyped() {
        val empty = CheckInDraft(today).withReadings(emptyList())
        assertEquals("", empty.shown(CheckInField.WEIGHT))
        assertSame(empty, empty.swiped(CheckInField.WEIGHT, 3))
        assertNull(empty.confirmed(CheckInField.WEIGHT))
        assertFalse(empty.canSave)
        val typed = empty.confirmed(CheckInField.WAIST, "66.6")!!
        typed.save(today, add)
        assertEquals(listOf(listOf("2026-11-16", "", "66.6", "")), saves)
    }

    @Test fun readingsThatLoadLaterFillOnlyUnsetDials() {
        val typed = CheckInDraft(today).confirmed(CheckInField.WEIGHT, "70")!!.withReadings(checkIns)
        assertEquals(Dial(70.0, set = true), typed.weight)
        assertEquals(Dial(80.75), typed.waist)
    }

    @Test fun ofTwoReadingsOnADayTheOneTheTrendsReadWins() {
        val twice = listOf(CheckInRow("a", "2026-11-13", weightKg = 71.0), CheckInRow("b", "2026-11-13", weightKg = 71.5))
        assertEquals(71.5, CheckInDraft(today).withReadings(twice).weight.value)
    }

    @Test fun readingsDatedAfterTheDayAreNotLastReadings() {
        val later = listOf(CheckInRow("z", "2026-11-20", weightKg = 90.0, waistCm = 99.0)) + checkIns
        val draft = CheckInDraft(today).withReadings(later)
        assertEquals(71.3 to 80.75, draft.weight.value to draft.waist.value)
        // A reading dated today is one.
        val dated = listOf(CheckInRow("t", today.toString(), weightKg = 70.9)) + checkIns
        assertEquals(70.9, CheckInDraft(today).withReadings(dated).weight.value)
    }

    @Test fun aDraftBelongsToTheDayItOpened() {
        val set = opened.swiped(CheckInField.WEIGHT, 1)
        assertSame(set, set.save(today.plusDays(1), add))
        assertTrue(saves.isEmpty())
        // The same day keeps what was set; another day starts over at the last readings.
        assertEquals(set, draftFor(set, today, checkIns))
        val next = draftFor(set, today.plusDays(1), checkIns)
        assertEquals(today.plusDays(1), next.openedOn)
        assertEquals(Dial(71.3), next.weight)
        assertFalse(next.canSave)
        assertEquals(CheckInDraft(today).withReadings(checkIns), draftFor(null, today, checkIns))
    }

    @Test fun aSwipeStillGoingStepsFromWhereItStarted() {
        val start = opened.weight
        val moved = opened.swipedFrom(CheckInField.WEIGHT, start, 3).swipedFrom(CheckInField.WEIGHT, start, 2)
        assertEquals(Dial(71.5, set = true), moved.weight)
        // Back at the start, or cancelled: as it was, so nothing is set.
        assertEquals(opened, moved.swipedFrom(CheckInField.WEIGHT, start, 0))
        // The other dial is left alone.
        assertEquals(opened.waist, moved.waist)
    }

    @Test fun theFullDialogSavesForTheCardOnlyWithItsDay() {
        val set = opened.swiped(CheckInField.WEIGHT, 1)
        assertTrue(set.savedInDialog(today.toString()).saved)
        assertEquals(CheckInDraft(today), set.savedInDialog(today.minusDays(1).toString()))
    }

    @Test fun theCardIsDueOnAReminderMorningUntilLogged() {
        fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 11, day, hour, minute)
        assertTrue(checkInCardDue(at(16, 6), emptyList()))
        assertTrue(checkInCardDue(at(18, 11, 59), listOf(today)))
        assertTrue(checkInCardDue(at(20, 8), emptyList()))
        assertFalse(checkInCardDue(at(16, 12), emptyList()))
        assertFalse(checkInCardDue(at(17, 8), emptyList()))
        assertFalse(checkInCardDue(at(16, 8), listOf(today)))
    }

    /** rememberSaveable stores it as a serializable value across rotation. */
    @Test fun survivesSerialization() {
        val draft = opened.swiped(CheckInField.WEIGHT, 1)
        val bytes = ByteArrayOutputStream().also { out -> ObjectOutputStream(out).use { it.writeObject(draft) } }.toByteArray()
        assertEquals(draft, ObjectInputStream(ByteArrayInputStream(bytes)).use { it.readObject() })
    }
}
