package com.repknot.app

import com.repknot.domain.Comparison
import com.repknot.domain.ExerciseFinding
import com.repknot.domain.ReviewGap
import com.repknot.domain.ReviewSignal
import com.repknot.domain.WeeklyReview

internal data class WorkoutReview(
    val session: List<ExerciseFinding>,
    val other: List<ExerciseFinding>,
    val summary: String,
    val week: String,
    val minutes: Int?,
)

private fun trend(items: List<ExerciseFinding>): String {
    val counts = items.groupingBy { it.previous }.eachCount()
    return listOfNotNull(
        counts[Comparison.BETTER]?.let { "$it up" },
        counts[Comparison.SAME]?.let { "$it steady" },
        counts[Comparison.WORSE]?.let { "$it down" },
    ).joinToString(" · ")
}

internal fun workoutReview(review: WeeklyReview, id: String): WorkoutReview {
    val (current, other) = review.findings.filter { it.previous != Comparison.NOT_COMPARABLE }
        .partition { it.evidence.last().sessionId == id }
    val summary = trend(current).ifEmpty {
        val gaps = review.warnings.filter { it.sessionId == id }.map { it.gap }
        // LONG_GAP names the older workout, not the one being summarized.
        val exercises = review.findings.filter { it.evidence.last().sessionId == id }.map { it.exerciseId }
        val longGap = review.warnings.any { it.gap == ReviewGap.LONG_GAP && it.exerciseId in exercises }
        when {
            ReviewGap.LIGHT in gaps -> "Light day · excluded from comparisons"
            ReviewGap.AMBIGUOUS_ORDER in gaps -> "Same-day workout order unclear"
            longGap -> "Previous match was at least 14 days earlier"
            ReviewGap.INCOMPLETE in gaps -> "No complete, comparable sets"
            else -> "No matching session in the last 28 days"
        }
    }
    val week = trend(current + other).ifEmpty {
        when (val count = review.week.count { it.hasCompleteExercise }) {
            0 -> "No eligible workouts"
            1 -> "1 eligible workout"
            else -> "$count eligible workouts"
        }
    }
    return WorkoutReview(current.sortedBy { it.position }, other, summary, week, review.week.singleOrNull { it.id == id }?.minutes)
}

internal fun ExerciseFinding.resultLabel() = when (signal) {
    ReviewSignal.UP -> "Up"
    ReviewSignal.DOWN -> "Down"
    ReviewSignal.FLAT_RUN -> "Steady for at least 3 weeks"
    ReviewSignal.HOLD -> "Steady"
    ReviewSignal.INSUFFICIENT -> "No match"
}
