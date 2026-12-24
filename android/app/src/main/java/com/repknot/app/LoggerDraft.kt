package com.repknot.app

import com.repknot.domain.LoadUnit
import com.repknot.domain.PastSet
import com.repknot.domain.SetDelta
import com.repknot.domain.setDelta
import com.repknot.domain.stepLoad

/** What the logger's controls hold, as typed: load and reps may be empty. */
data class LoggerValues(val load: String, val reps: String, val rir: Int)

fun prefillValues(suggestion: SetSuggestion): LoggerValues =
    LoggerValues(suggestion.load?.let(::loggerNumber).orEmpty(), suggestion.reps?.let(::loggerNumber).orEmpty(), 1)

internal fun typedNumber(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

/** Stepping never takes reps below 1; empty reps step up from 0. */
fun stepReps(text: String, steps: Int): String {
    val from = typedNumber(text) ?: 0.0
    val to = (from + steps).coerceAtLeast(minOf(from, 1.0))
    return if (to == from) text else loggerNumber(to)
}

fun stepRir(rir: Int, steps: Int, max: Int): Int = (rir + steps).coerceIn(0, max)

/** Null when there is no weight to step from: it has to be typed. */
fun stepLoadText(text: String, steps: Int, known: List<Double>, unit: LoadUnit): String? {
    val from = typedNumber(text) ?: return null
    return if (steps == 0) text else loggerNumber(stepLoad(from, steps, known, unit))
}

/** How these values would compare as set [index] (from 0) if logged. */
fun draftDelta(values: LoggerValues, unit: LoadUnit, index: Int, comparison: Map<LoadUnit, List<PastSet>>): SetDelta {
    val reps = typedNumber(values.reps) ?: return SetDelta.NONE
    val load = if (unit == LoadUnit.BODYWEIGHT) null else typedNumber(values.load)
    return setDelta(PastSet(index, load, unit, reps, null, values.rir), comparison[unit]?.getOrNull(index))
}
