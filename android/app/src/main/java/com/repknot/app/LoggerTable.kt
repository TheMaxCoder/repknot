package com.repknot.app

import com.repknot.data.SessionExerciseRow
import com.repknot.domain.LoadUnit
import com.repknot.domain.Prefill
import com.repknot.domain.SetDelta
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

/** The logger's plan line and one row per set. Row n is set n. */
data class LoggerTable(
    val plan: LoggerPlan,
    /** False without a previous session. */
    val hasLast: Boolean,
    val rows: List<LoggerTableRow>,
)

data class LoggerPlan(val reps: String, val rir: String, val load: String, val spoken: String)

/** [spoken] is one sentence with last time, today and how today compares. */
data class LoggerTableRow(val last: LoggerSet?, val today: LoggerSet?, val spoken: String)

/** [value] is the reps or the seconds; [load] is set only when it differs from the plan line's. */
data class LoggerSet(val value: String, val rir: String?, val load: String?, val delta: SetDelta = SetDelta.NONE)

private const val EMPTY = "–"

internal fun loggerNumber(value: Double): String =
    if (value % 1.0 == 0.0 && value < Long.MAX_VALUE.toDouble()) value.toLong().toString() else value.toString()

internal fun unitOf(stored: String?): LoadUnit? =
    LoadUnit.entries.firstOrNull { it.name.equals(stored, ignoreCase = true) }

internal fun unitLabel(unit: LoadUnit): String = unit.name.lowercase(Locale.ROOT)

private data class Load(val value: Double?, val unit: LoadUnit?)

private data class TableSet(val reps: Double?, val durationS: Int?, val rir: Int?, val load: Load,
    val delta: SetDelta = SetDelta.NONE)

/** A load with its unit; "?" marks a unit the app does not know. */
private fun loadText(load: Load): String? = when {
    load.unit == LoadUnit.BODYWEIGHT -> load.value?.let { "BW+${loggerNumber(it)}" } ?: "BW"
    load.value == null -> null
    load.unit == null -> "${loggerNumber(load.value)}?"
    else -> "${loggerNumber(load.value)} ${unitLabel(load.unit)}"
}

private fun spokenLoad(load: Load): String? = when {
    load.unit == LoadUnit.BODYWEIGHT -> load.value?.let { "bodyweight plus ${loggerNumber(it)}" } ?: "bodyweight"
    load.value == null -> null
    load.unit == null -> loggerNumber(load.value)
    else -> "${loggerNumber(load.value)} ${unitLabel(load.unit)}"
}

private fun span(min: Int?, max: Int?): String? = when {
    min == null -> max?.toString()
    max == null || min == max -> min.toString()
    else -> "$min–$max"
}

private fun shown(set: TableSet, planned: Load?) = LoggerSet(
    value = set.reps?.let(::loggerNumber) ?: set.durationS?.let { "${it}s" } ?: EMPTY,
    rir = set.rir?.toString(),
    // A load that differs from the plan line's, or that the plan line does not have, is never hidden.
    load = if (set.load == planned) null else loadText(set.load) ?: planned?.let { "no load" },
    delta = set.delta,
)

private fun spoken(set: TableSet): String = listOfNotNull(
    set.reps?.let { "${loggerNumber(it)} reps" } ?: set.durationS?.let { "$it seconds" },
    set.rir?.let { "RIR $it" },
    spokenLoad(set.load),
    when (set.delta) {
        SetDelta.UP -> "better than last time"
        SetDelta.SAME -> "same as last time"
        SetDelta.DOWN -> "below last time"
        SetDelta.NONE -> null
    },
).joinToString(", ")

/** The load on the plan line; null when the plan names none. A substitute's slot load is not its own. */
private fun planLoad(row: SessionExerciseRow, default: LoadUnit): Load? {
    val own = row.substitutedFor == null
    val unit = unitOf(row.plannedUnit).takeIf { own }
    val load = row.plannedLoad.takeIf { own }
    return when {
        unit == LoadUnit.BODYWEIGHT -> Load(load, unit)
        load != null -> Load(load, if (row.plannedUnit == null) default else unit)
        default == LoadUnit.BODYWEIGHT -> Load(null, default)
        else -> null
    }
}

fun loggerTable(exercise: ExerciseUi): LoggerTable {
    val plan = exercise.row
    val planned = planLoad(plan, exercise.suggestion.unit)
    val last = (exercise.previous as? Prefill.Previous)?.sets.orEmpty()
        .map { TableSet(it.reps, it.durationS, it.rir, Load(it.load, it.unit)) }
    val today = exercise.sets.mapIndexed { index, set ->
        TableSet(set.reps, set.durationS, set.rir, Load(set.load, unitOf(set.unit)), exercise.deltas.getOrElse(index) { SetDelta.NONE })
    }
    val rows = List(maxOf(plan.plannedSets ?: 0, last.size, today.size, 1)) { index ->
        val before = last.getOrNull(index)
        val now = today.getOrNull(index)
        val sentence = buildString {
            append("Set ${index + 1}.")
            if (last.isNotEmpty()) append(" Last: ${before?.let(::spoken) ?: "none"}.")
            append(" Today: ${now?.let(::spoken) ?: "not logged"}.")
        }
        LoggerTableRow(before?.let { shown(it, planned) }, now?.let { shown(it, planned) }, sentence)
    }
    val reps = span(plan.plannedRepMin, plan.plannedRepMax)
    val rir = span(plan.plannedRirMin, plan.plannedRirMax)
    val spokenPlan = listOfNotNull(
        plan.plannedSets?.let { "$it sets" },
        reps?.let { "$it reps" },
        rir?.let { "RIR $it" },
        planned?.let(::spokenLoad),
    ).joinToString(", ").ifEmpty { "none" }
    return LoggerTable(
        LoggerPlan(reps?.let { "$it reps" } ?: EMPTY, rir?.let { "$it RIR" } ?: EMPTY, planned?.let(::loadText) ?: EMPTY,
            "Plan: $spokenPlan"),
        hasLast = last.isNotEmpty(), rows = rows,
    )
}

/** How long ago the compared session was, for the Last column; null without a date. */
internal fun lastAge(date: LocalDate?, today: LocalDate): String? {
    if (date == null) return null
    return when (val days = ChronoUnit.DAYS.between(date, today)) {
        0L -> "today"
        1L -> "yesterday"
        in 2L..30L -> "$days days ago"
        else -> previewDate(date, today)
    }
}

/** First words of exercise names that are proper names or adjectives. */
private val properWords = setOf("Arnold", "Bulgarian", "Copenhagen", "Cuban", "Jefferson", "Nordic", "Pallof", "Pendlay",
    "Romanian", "Russian", "Smith", "Spanish", "Turkish", "Zercher", "Zottman")

/** An exercise name inside a sentence: "Go to incline press", but "Go to RDL" and "Go to Romanian deadlift". */
internal fun midSentence(name: String): String =
    if (name.length > 1 && name[1].isLowerCase() && name.takeWhile { it.isLetter() } !in properWords)
        name.replaceFirstChar { it.lowercase(Locale.ROOT) }
    else name

/** The load the plan asks for, with its unit; a substitute's slot load belongs to the replaced exercise. */
private fun prescribedLoad(row: SessionExerciseRow): String? {
    if (row.substitutedFor != null) return null
    val unit = unitOf(row.plannedUnit)
    if (unit == LoadUnit.BODYWEIGHT) return row.plannedLoad?.let { "BW+${loggerNumber(it)}" } ?: "BW"
    val load = row.plannedLoad?.let(::loggerNumber) ?: return null
    return unit?.let { "$load ${unitLabel(it)}" } ?: load
}

private fun sets(count: Int) = if (count == 1) "1 set" else "$count sets"

/** "20 kg, 3 sets of 8–10" for the exercise that opens next. */
internal fun upNextText(row: SessionExerciseRow): String {
    val reps = span(row.plannedRepMin, row.plannedRepMax)
    val count = row.plannedSets?.takeIf { it > 0 }?.let(::sets)
    val work = when {
        count != null && reps != null -> "$count of $reps"
        else -> count ?: reps?.let { "$it reps" }
    }
    return listOfNotNull(prescribedLoad(row), work).joinToString(", ")
}

/** "3 sets, 20 kg" in the exercise list. */
internal fun listPlanText(row: SessionExerciseRow): String =
    listOfNotNull(row.plannedSets?.takeIf { it > 0 }?.let(::sets), prescribedLoad(row)).joinToString(", ")

/** One exercise in the pull-down list. [dividerAfter] marks the end of the finished run. */
internal data class ExerciseListRow(val id: String, val number: Int, val name: String, val finished: Boolean,
    val current: Boolean, val summary: String, val dividerAfter: Boolean) {
    val spoken: String get() = listOfNotNull("$number. $name", "done".takeIf { finished }, "current".takeIf { current },
        summary.ifEmpty { null }).joinToString(", ")
}

/** Every exercise in workout order; the line is drawn only when all finished ones come first. */
internal fun exerciseListRows(exercises: List<ExerciseUi>, currentId: String?): List<ExerciseListRow> {
    val finished = exercises.map { it.sets.size >= (it.row.plannedSets ?: 1) }
    val run = finished.takeWhile { it }.size
    val divider = if (run > 0 && run < exercises.size && finished.drop(run).none { it }) run - 1 else -1
    return exercises.mapIndexed { index, exercise ->
        val row = exercise.row
        val current = row.id == currentId
        val planned = row.plannedSets ?: 0
        val summary = when {
            finished[index] -> exercise.sets.joinToString("  ") { set ->
                set.reps?.let(::loggerNumber) ?: set.durationS?.let { "${it}s" } ?: EMPTY
            }
            !current -> listPlanText(row)
            planned > 0 -> "${sets(planned - exercise.sets.size)} left"
            else -> "${sets(exercise.sets.size)} logged"
        }
        ExerciseListRow(row.id, index + 1, row.exerciseName, finished[index], current, summary, index == divider)
    }
}
