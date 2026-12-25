package com.repknot.app

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private const val DASH = "–"

private fun previewNumber(value: Double): String =
    if (value % 1.0 == 0.0 && value >= Long.MIN_VALUE.toDouble() && value < Long.MAX_VALUE.toDouble()) value.toLong().toString() else value.toString()

/**
 * Load column of a started workout's plan (the row's stored unit text). A substitute keeps the
 * slot's sets, reps and RIR, but the slot's load and unit belong to the exercise it replaced, so
 * none is shown (null).
 */
fun sessionPlanLoad(load: Double?, unit: String?, substituted: Boolean): String? = when {
    substituted -> null
    unit == "bodyweight" -> "bodyweight"
    unit == "plates" -> load?.let { "${previewNumber(it)}p" }
    else -> load?.let { listOfNotNull(previewNumber(it), unit).joinToString(" ") }
}

fun previewDate(date: LocalDate?, today: LocalDate): String {
    if (date == null) return DASH
    val days = ChronoUnit.DAYS.between(date, today)
    return when (days) {
        0L -> "today"
        in 1L..6L -> "${days}d ago"
        else -> date.format(DateTimeFormatter.ofPattern(if (date.year == today.year) "MMM d" else "MMM d, yyyy", Locale.ENGLISH))
    }
}
