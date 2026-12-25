package com.repknot.app

import com.repknot.data.SessionExerciseRow
import com.repknot.data.insertAt
import com.repknot.data.remove
import com.repknot.data.startRows
import com.repknot.domain.Program
import com.repknot.domain.ProgramWorkout
import java.time.LocalDate

/**
 * What the owner chose on Home today: the tapped workout box and, after Reorder, the editor's copy
 * of its rows. Both belong to one day and one program version and live only in memory (task 109,
 * "Editing before Start").
 */
internal data class HomeChoice(
    val programId: String,
    val date: LocalDate,
    val key: String,
    /** The editor's rows; null until Reorder. */
    val rows: List<SessionExerciseRow>? = null,
    val editing: Boolean = false,
    /** The row the editor removed last and where it was, for its Undo. */
    val removed: Pair<SessionExerciseRow, Int>? = null,
) {
    fun appliesTo(programId: String?, date: LocalDate) = this.programId == programId && this.date == date
    /** Back to the program's rows; the removal's Undo goes with the edits. */
    fun reset() = HomeChoice(programId, date, key)
    fun change(edit: (List<SessionExerciseRow>) -> List<SessionExerciseRow>) = copy(rows = rows?.let(edit))
    fun without(id: String): HomeChoice {
        val before = rows ?: return this
        val index = before.indexOfFirst { it.id == id }
        return if (index < 0) this else copy(rows = remove(before, id), removed = before[index] to index)
    }
    fun withRemovedBack(): HomeChoice {
        val (row, index) = removed ?: return this
        return copy(rows = rows?.let { insertAt(it, row, index) }, removed = null)
    }
}

/** Tapping a box: the same workout keeps its edits, another drops them. */
internal fun pick(choice: HomeChoice?, programId: String, date: LocalDate, key: String): HomeChoice =
    choice?.takeIf { it.appliesTo(programId, date) && it.key == key } ?: HomeChoice(programId, date, key)

/** The picked box tapped again, or Back: the pick goes, its draft and removal undo with it. */
internal fun unpicked(choice: HomeChoice?, key: String): HomeChoice? = choice?.takeUnless { it.key == key }

/** Reorder: the editor opens on a copy of what Home shows, earlier edits included. */
internal fun openEditor(choice: HomeChoice?, shown: HomeWorkout): HomeChoice =
    pick(choice, shown.programId, shown.date, shown.key).let { it.copy(rows = it.rows ?: shown.rows, editing = true) }

/** Reorder runs after whatever was queued before it, so it edits [current], the card as it is by
 *  then, not the rows that were tapped (they may have been Reset). Null when that is another card. */
internal fun editorFor(choice: HomeChoice?, current: HomeWorkout?, tapped: HomeWorkout): HomeChoice? =
    current?.takeIf { it.programId == tapped.programId && it.date == tapped.date && it.key == tapped.key }
        ?.let { openEditor(choice, it) }

/** Start's last look before it writes: the day and program version it read are still the current ones. */
internal fun stillCurrent(day: LocalDate, today: LocalDate, programId: String, activeProgramId: String?): Boolean =
    day == today && programId == activeProgramId

/** A new program version takes the edits with it, and the owner is told. */
internal fun lostToNewProgram(choice: HomeChoice, programId: String?): Boolean =
    choice.rows != null && choice.programId != programId

/** Start goes ahead only while Home would still show what was tapped: day, version, workout and rows. */
internal fun stillShown(tapped: HomeWorkout, now: HomeWorkout?): Boolean = now != null && now.date == tapped.date &&
    now.programId == tapped.programId && now.key == tapped.key && now.rows == tapped.rows

/** The program's rows for a workout. Their ids repeat, so one screen's rows compare with a later one's. */
internal fun baseRows(date: LocalDate, program: Program, workout: ProgramWorkout): List<SessionExerciseRow> {
    var index = 0
    return startRows("", date, program, workout) { "${workout.key}:${index++}" }.second
}

/** What Start stores: the shown rows under the new workout, each with an id of its own. */
internal fun startedRows(shown: HomeWorkout, sessionId: String, newId: () -> String): List<SessionExerciseRow> =
    shown.rows.mapIndexed { position, row -> row.copy(id = newId(), sessionId = sessionId, position = position) }
