package com.repknot.app

import com.repknot.domain.ExerciseProgress
import com.repknot.domain.PastSession
import com.repknot.domain.exerciseTrend
import java.time.LocalDate
import java.time.temporal.ChronoUnit

// The Strength page's list (task 109): Progress's groups, holding every recorded exercise.

/** [spark]: the top load (else reps or seconds) of the last sessions; [last]: the latest top set. */
internal data class StrengthRow(val id: String, val name: String, val spark: List<Double>, val last: TopSetParts?)

internal data class StrengthGroup(val group: ProgressGroup, val rows: List<StrengthRow>)

private val GROUP_ORDER = listOf(ProgressGroup.NEEDS_A_LOOK, ProgressGroup.READY, ProgressGroup.IMPROVING,
    ProgressGroup.HOLDING, ProgressGroup.NOT_ENOUGH, ProgressGroup.NOT_RECENT)
private const val SPARK_SESSIONS = 12

private fun row(id: String, name: String, history: List<PastSession>): StrengthRow {
    val trend = exerciseTrend(history, id) ?: return StrengthRow(id, name, emptyList(), null)
    // Light days are left out of the trend, as Progress does, unless there is nothing else.
    val normal = trend.points.filterNot { it.light }.ifEmpty { trend.points }
    val spark = normal.takeLast(SPARK_SESSIONS).mapNotNull { it.load ?: it.reps ?: it.durationS?.toDouble() }
    return StrengthRow(id, name, spark, topSetParts(normal.last(), trend.unit))
}

/**
 * Progress's groups in its order, then by [items]' order. A recorded exercise it cannot judge (no
 * unit) joins those without enough data, or those not trained for two weeks.
 */
internal fun strengthGroups(items: List<ExerciseProgress>, recorded: List<HistoryExercise>, history: List<PastSession>,
                            today: LocalDate, query: String): List<StrengthGroup> {
    val judged = items.map { it.exerciseId }.toSet()
    val term = query.trim()
    val rows = items.filter { it.name.contains(term, ignoreCase = true) }
        .map { progressGroup(it) to row(it.exerciseId, it.name, history) } +
        recorded.filter { it.id !in judged && it.name.contains(term, ignoreCase = true) }.map { exercise ->
            val days = runCatching { ChronoUnit.DAYS.between(LocalDate.parse(exercise.performedOn), today) }.getOrNull()
            val group = if (days == null || days > 14) ProgressGroup.NOT_RECENT else ProgressGroup.NOT_ENOUGH
            group to StrengthRow(exercise.id, exercise.name, emptyList(), null)
        }
    return GROUP_ORDER.mapNotNull { group ->
        rows.filter { it.first == group }.map { it.second }.takeIf { it.isNotEmpty() }?.let { StrengthGroup(group, it) }
    }
}
