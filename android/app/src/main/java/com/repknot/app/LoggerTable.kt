package com.repknot.app

import com.repknot.data.SessionExerciseRow
import com.repknot.domain.LoadUnit
import com.repknot.domain.Prefill
import com.repknot.domain.SetDelta
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

/** The logger's Plan / Last / Today table. Position n in a Last or Today list is set n. */
data class LoggerTable(
    /** Header of the load column; loads in another unit carry their own. */
    val unit: String,
    val slots: Int,
    val plan: LoggerPlan,
    /** Null when there is no previous session. */
    val last: LoggerRow?,
    val today: LoggerRow,
)

data class LoggerPlan(val reps: String, val rir: String, val load: String, val spoken: String)

/** [loads] holds one value when all sets share it, otherwise each in order. */
data class LoggerRow(val reps: List<LoggerCell>, val rir: List<String>, val loads: List<String>, val spoken: String)

data class LoggerCell(val text: String, val delta: SetDelta = SetDelta.NONE)

private const val EMPTY = "–"

internal fun loggerNumber(value: Double): String =
    if (value % 1.0 == 0.0 && value < Long.MAX_VALUE.toDouble()) value.toLong().toString() else value.toString()

internal fun unitOf(stored: String?): LoadUnit? =
    LoadUnit.entries.firstOrNull { it.name.equals(stored, ignoreCase = true) }

internal fun unitLabel(unit: LoadUnit): String = unit.name.lowercase(Locale.ROOT)

private data class TableSet(val reps: Double?, val durationS: Int?, val rir: Int?, val load: Double?, val unit: LoadUnit?,
    val delta: SetDelta = SetDelta.NONE)

private fun tableLoad(load: Double?, unit: LoadUnit?, header: LoadUnit): String = when {
    unit == LoadUnit.BODYWEIGHT -> load?.let { "BW+${loggerNumber(it)}" } ?: "BW"
    load == null -> EMPTY
    unit == header -> loggerNumber(load)
    unit == LoadUnit.PLATES -> "${loggerNumber(load)}p"
    unit == null -> "${loggerNumber(load)}?"
    else -> "${loggerNumber(load)} ${unitLabel(unit)}"
}

private fun spokenLoad(load: Double?, unit: LoadUnit?): String? = when {
    unit == LoadUnit.BODYWEIGHT -> load?.let { "bodyweight plus ${loggerNumber(it)}" } ?: "bodyweight"
    load == null -> null
    unit == null -> loggerNumber(load)
    else -> "${loggerNumber(load)} ${unitLabel(unit)}"
}

private fun span(min: Int?, max: Int?): String? = when {
    min == null -> max?.toString()
    max == null || min == max -> min.toString()
    else -> "$min–$max"
}

private fun row(label: String, sets: List<TableSet>, slots: Int, header: LoadUnit, emptySpoken: String): LoggerRow {
    fun cell(index: Int): LoggerCell {
        val set = sets.getOrNull(index) ?: return LoggerCell(EMPTY)
        return LoggerCell(set.reps?.let(::loggerNumber) ?: set.durationS?.let { "${it}s" } ?: EMPTY, set.delta)
    }
    val sameLoad = sets.all { it.load == sets.first().load && it.unit == sets.first().unit }
    val loads = (if (sameLoad) sets.take(1) else sets).map { tableLoad(it.load, it.unit, header) }
    val spoken = sets.mapIndexed { index, set ->
        listOfNotNull(
            "set ${index + 1}",
            set.reps?.let { "${loggerNumber(it)} reps" } ?: set.durationS?.let { "$it seconds" },
            set.rir?.let { "RIR $it" },
            spokenLoad(set.load, set.unit),
            when (set.delta) {
                SetDelta.UP -> "better than last time"
                SetDelta.SAME -> "same as last time"
                SetDelta.DOWN -> "below last time"
                SetDelta.NONE -> null
            },
        ).joinToString(", ")
    }.joinToString("; ").ifEmpty { emptySpoken }
    return LoggerRow(List(slots, ::cell), List(slots) { sets.getOrNull(it)?.rir?.toString() ?: EMPTY },
        loads.ifEmpty { listOf(EMPTY) }, "$label: $spoken")
}

fun loggerTable(exercise: ExerciseUi): LoggerTable {
    val plan = exercise.row
    val header = exercise.suggestion.unit
    val last = (exercise.previous as? Prefill.Previous)?.sets.orEmpty()
        .map { TableSet(it.reps, it.durationS, it.rir, it.load, it.unit) }
    val today = exercise.sets.mapIndexed { index, set ->
        TableSet(set.reps, set.durationS, set.rir, set.load, unitOf(set.unit), exercise.deltas.getOrElse(index) { SetDelta.NONE })
    }
    val slots = maxOf(plan.plannedSets ?: 0, last.size, today.size, 1)
    val repRange = span(plan.plannedRepMin, plan.plannedRepMax)
    val reps = if (plan.plannedSets == null && repRange == null) EMPTY else "${plan.plannedSets ?: EMPTY} × ${repRange ?: EMPTY}"
    val rir = span(plan.plannedRirMin, plan.plannedRirMax)
    // A substitute's slot load belongs to the exercise it replaced.
    val planLoad = plan.plannedLoad.takeIf { plan.substitutedFor == null }
    val planUnit = if (plan.substitutedFor != null) null else unitOf(plan.plannedUnit)
    val load = if (plan.substitutedFor != null) EMPTY else tableLoad(planLoad, planUnit ?: header.takeIf { plan.plannedUnit == null }, header)
    val spokenPlan = listOfNotNull(
        plan.plannedSets?.let { "$it sets" },
        repRange?.let { "$it reps" },
        rir?.let { "RIR $it" },
        if (plan.substitutedFor != null) null else spokenLoad(planLoad, planUnit),
    ).joinToString(", ").ifEmpty { "none" }
    return LoggerTable(
        unit = if (header == LoadUnit.BODYWEIGHT) "Load" else unitLabel(header),
        slots = slots,
        plan = LoggerPlan(reps, rir ?: EMPTY, load, "Plan: $spokenPlan"),
        last = if (last.isEmpty()) null else row("Last", last, slots, header, ""),
        today = row("Today", today, slots, header, "nothing logged"),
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

/** An exercise name inside a sentence: "Go to incline press", but "Go to RDL". */
internal fun midSentence(name: String): String =
    if (name.length > 1 && name[1].isLowerCase()) name.replaceFirstChar { it.lowercase(Locale.ROOT) } else name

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
