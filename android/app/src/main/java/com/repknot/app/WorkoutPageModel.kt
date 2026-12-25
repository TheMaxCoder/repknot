package com.repknot.app

import com.repknot.data.SessionSnapshot
import com.repknot.data.SetRow
import com.repknot.data.parseUnit
import com.repknot.domain.Moved
import com.repknot.domain.PastSession
import com.repknot.domain.PastSet
import com.repknot.domain.comparisonSets
import com.repknot.domain.moved
import java.time.LocalDate

// The Workout page (task 109): the finished workout or a recorded one, as plain data.

/** What the page offers for the workout it shows. */
internal enum class PageAction { CHOOSE_VERSION, UPLOAD, RETRY, DONE, COPY, DISCARD_REFUSED }

/**
 * The current finished workout is closed from here: Upload until it is marked for upload, then Retry
 * and Done, and no Copy. Any other can be copied, and one the server refused can lose its phone copy.
 * A conflict waits for Keep mine or Take theirs either way. A workout in progress is the logger's.
 */
internal fun workoutPageActions(status: String, current: Boolean, uploadRequested: Boolean, refused: Boolean): Set<PageAction> {
    if (status == "in_progress") return emptySet()
    return buildSet {
        if (status == "conflict" || status == "conflict_deleted") add(PageAction.CHOOSE_VERSION)
        if (!current) {
            add(PageAction.COPY)
            if (refused && status == "finished") add(PageAction.DISCARD_REFUSED)
        } else if (status == "pushed") add(PageAction.DONE)
        else if (status == "finished") {
            if (uploadRequested) { add(PageAction.RETRY); add(PageAction.DONE) } else add(PageAction.UPLOAD)
        }
    }
}

/** A note on the exercise, or on its set number [set]. */
internal data class PageNote(val set: Int?, val text: String)

/** One exercise: its [sets] as a line (null when skipped), [last] time's under it, and the change. */
internal data class PageExercise(val exerciseId: String, val name: String, val sets: String?, val last: String?,
    /** Null when nothing is compared: no sets, or a light day. */
    val moved: Moved?, val notes: List<PageNote>)

internal data class WorkoutPageModel(val title: String, val date: LocalDate?, val minutes: Int?, val setCount: Int,
    val light: Boolean, val exercises: List<PageExercise>, val note: String?) {
    private val changes get() = exercises.mapNotNull { it.moved?.change() }
    val up get() = changes.count { it > 0 }
    val same get() = changes.count { it == 0.0 }
    val down get() = changes.count { it < 0 }
}

/** Whether the review card says what was logged and why nothing compares: only when neither its
 *  stricter rules ([matched]) nor the page's marks ([marked]) found anything to compare. */
internal fun reviewSaysWhy(matched: Int, marked: Int): Boolean = matched == 0 && marked == 0

/** How far up or down; 0 for the same, null with no earlier set to compare with. */
internal fun Moved.change(): Double? = when (this) {
    is Moved.Load -> change
    is Moved.Reps -> change
    is Moved.Seconds -> change.toDouble()
    Moved.Same -> 0.0
    Moved.First, Moved.Unknown -> null
}

/** [history]: every session in order, for "last time", which looks only before the shown workout. */
internal fun workoutPageModel(snapshot: SessionSnapshot, history: List<PastSession>): WorkoutPageModel {
    val shown = historyDisplay(snapshot)
    val at = history.indexOfFirst { it.id == shown.row.id }
    // Not in the history yet: it is the workout just finished, so everything else came before it.
    val before = if (at >= 0) history.take(at) else history
    val sets = shown.sets.groupBy { it.sessionExerciseId }
    val exercises = shown.exercises.sortedWith(compareBy({ it.position }, { it.id })).groupBy { it.exerciseId }
        .map { (id, slots) ->
            val done = slots.flatMap { slot -> sets[slot.id].orEmpty().sortedWith(compareBy({ it.position }, { it.id })) }
            val known = done.mapNotNull { set ->
                set.unit?.let { PastSet(set.position, set.load, parseUnit(it), set.reps, set.durationS, set.rir) }
            }
            val last = known.firstOrNull()?.let { comparisonSets(id, it.unit, before) }.orEmpty()
            val notes = slots.mapNotNull { slot -> slot.notes?.takeIf { it.isNotBlank() }?.let { PageNote(null, it) } } +
                done.mapIndexedNotNull { i, set -> set.notes?.takeIf { it.isNotBlank() }?.let { PageNote(i + 1, it) } }
            PageExercise(id, slots.first().exerciseName.ifBlank { "Exercise" },
                done.takeIf { it.isNotEmpty() }?.let(::setsLine), lastLine(done, last),
                if (shown.row.light || known.isEmpty()) null else moved(known, last), notes)
        }
    return WorkoutPageModel(historyTitle(shown), runCatching { LocalDate.parse(shown.row.performedOn) }.getOrNull(),
        timedMinutes(shown.row)?.takeIf { it > 0 }, shown.sets.size, shown.row.light, exercises,
        shown.row.notes?.takeIf { it.isNotBlank() })
}

/** A set's load as written after a workout; a load without a unit says so. */
internal fun loadText(load: Double?, unit: String?): String? {
    val known = unit?.takeIf { it.isNotBlank() }
    return when {
        load != null && known == "plates" -> "${plainNumber(load)}p"
        load != null -> "${plainNumber(load)} ${known ?: "(unit unknown)"}"
        known == "bodyweight" -> "bodyweight"
        known != null -> "Load — $known"
        else -> null
    }
}

internal fun plainNumber(value: Double): String =
    if (value % 1.0 == 0.0 && kotlin.math.abs(value) < 9e15) value.toLong().toString() else value.toString()

/** Sets in a row at one load, with their reps or seconds. */
private fun loadGroups(sets: List<SetRow>): List<Pair<String?, List<String>>> {
    val groups = mutableListOf<Pair<String?, MutableList<String>>>()
    sets.forEach { set ->
        val load = loadText(set.load, set.unit)
        val amount = listOfNotNull(set.reps?.let(::plainNumber), set.durationS?.let { "$it s" })
            .joinToString(" · ").ifEmpty { "–" }
        if (groups.isNotEmpty() && groups.last().first == load) groups.last().second += amount
        else groups += load to mutableListOf(amount)
    }
    return groups
}

private fun groupText(group: Pair<String?, List<String>>): String =
    listOfNotNull(group.first, group.second.joinToString(", ")).joinToString(" × ")

/** "92.5 kg × 7, 6, 6"; another load starts its own part. */
internal fun setsLine(sets: List<SetRow>): String = loadGroups(sets).joinToString(" · ", transform = ::groupText)

/** Last time's sets; only the reps, "× 6, 6, 6", when it was all at today's one load. */
private fun lastLine(today: List<SetRow>, last: List<PastSet>): String? {
    if (last.isEmpty()) return null
    val then = loadGroups(last.map {
        SetRow("", "", "", it.position, it.load, it.unit.name.lowercase(), it.reps, it.durationS)
    })
    val load = loadGroups(today).singleOrNull()?.first
    return if (load != null && then.singleOrNull()?.first == load) "× ${then.single().second.joinToString(", ")}"
        else then.joinToString(" · ", transform = ::groupText)
}
