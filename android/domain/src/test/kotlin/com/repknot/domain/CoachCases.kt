package com.repknot.domain

import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit.DAYS

/** Deliberately no input path. Exercise IDs, session IDs, dates and notes never leave the fixture. */
fun main() {
    val end = LocalDate.of(2026, 2, 1)
    fun sample(case: String, vararg series: List<Int>, missingClock: Boolean = false) {
        val history = series.first().indices.map { i ->
            val date = end.minusWeeks((series.first().lastIndex - i).toLong())
            val exercises = series.mapIndexed { index, reps ->
                val set = PastSet(0, 12.5, LoadUnit.KG, reps[i].toDouble(), null, 1)
                PastExercise(index, "exercise-$index", listOf(set), plannedSets = 1)
            }
            ReviewSession(PastSession("sample-$i", null, null,
                date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(), exercises),
                minutes = if (missingClock) null else 31)
        }
        val review = weeklyReview(history, end)
        review.findings.forEachIndexed { i, finding ->
            val span = DAYS.between(finding.evidence.first().date, finding.evidence.last().date)
            val gaps = review.warnings.joinToString(",") { it.gap.name }.ifEmpty { "NONE" }
            println(listOf(case, i + 1, finding.signal, finding.previous, finding.windowStart,
                finding.evidence.size, span, gaps).joinToString("|"))
        }
    }
    sample("A", listOf(7, 7, 7, 7), listOf(5, 6, 7, 8))
    sample("B", listOf(5, 10, 7))
    sample("C", listOf(7), missingClock = true)
    sample("D", listOf(7, 7))
    sample("E", listOf(7, 7))
}
