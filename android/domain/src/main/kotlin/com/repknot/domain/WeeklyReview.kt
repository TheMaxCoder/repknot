package com.repknot.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit.DAYS

/** One snapshot, not a revision stream. Flag missing source data before mapping to PastSession. */
data class ReviewSession(
    val session: PastSession,
    val minutes: Int? = null,
    val conflicted: Boolean = false,
    val incomplete: Boolean = false,
    val number: Int? = null,
)

data class ReviewedWorkout(val id: String, val date: LocalDate, val minutes: Int?, val hasCompleteExercise: Boolean = true)
enum class ReviewSignal { UP, HOLD, DOWN, FLAT_RUN, INSUFFICIENT }
enum class ReviewGap {
    CONFLICT, INCOMPLETE, LIGHT, MISSING_TIME, ORDER_CHANGED, UNIT_CHANGED,
    MODE_CHANGED, LOAD_CHANGED, SET_COUNT_CHANGED, LONG_GAP, AMBIGUOUS_ORDER
}
data class ReviewWarning(val sessionId: String, val gap: ReviewGap, val exerciseId: String? = null)

data class ExerciseFinding(
    val exerciseId: String,
    val position: Int,
    val signal: ReviewSignal,
    val evidence: List<Exposure>,
) {
    val previous: Comparison get() = against(evidence.lastIndex - 1)
    val windowStart: Comparison get() = against(0)
    private fun against(index: Int) = if (index in 0 until evidence.lastIndex)
        compare(evidence.last(), evidence[index]) else Comparison.NOT_COMPARABLE
}

data class WeeklyReview(
    val through: LocalDate,
    val week: List<ReviewedWorkout>,
    val findings: List<ExerciseFinding>,
    val warnings: List<ReviewWarning>,
)

private data class Attempt(val workout: ReviewedWorkout, val exercise: PastExercise, val number: Int?) {
    val exposure = Exposure(workout.id, workout.date, exercise.exerciseName, exercise.sets.first().unit,
        exercise.sets.sortedBy { it.position }, exercise.plannedSets, false)
}

private fun PastExercise.invalid(): Boolean {
    if (sets.isEmpty() || plannedSets != null && sets.size < plannedSets) return true
    if (sets.distinctBy { it.position }.size != sets.size) return true
    return sets.any {
        it.unit != sets.first().unit || (it.reps == null) != (sets.first().reps == null) ||
            (it.load == null && it.unit != LoadUnit.BODYWEIGHT) ||
            (it.load != null && !it.load.isFinite()) ||
            (it.reps == null && (it.durationS ?: 0) <= 0) ||
            (it.reps != null && (!it.reps.isFinite() || it.reps <= 0))
    }
}

private fun mismatch(current: Attempt, prior: Attempt): ReviewGap? {
    val a = current.exposure
    val b = prior.exposure
    return when {
        current.exercise.position != prior.exercise.position -> ReviewGap.ORDER_CHANGED
        a.unit != b.unit -> ReviewGap.UNIT_CHANGED
        a.timed != b.timed -> ReviewGap.MODE_CHANGED
        a.topLoad != b.topLoad -> ReviewGap.LOAD_CHANGED
        a.topSets.size != b.topSets.size -> ReviewGap.SET_COUNT_CHANGED
        else -> null
    }
}

/** Inclusive 7 and 28 calendar days. PastSession carries performedOn as UTC midnight. */
fun weeklyReview(input: List<ReviewSession>, through: LocalDate): WeeklyReview {
    val start = through.minusDays(6)
    val week = mutableListOf<ReviewedWorkout>()
    val warnings = mutableListOf<ReviewWarning>()
    val attempts = sortedMapOf<String, MutableList<Attempt>>()
    val candidates = input.distinct().filter { it.session.finishedAtMillis != null }
    val duplicateIds = candidates.groupingBy { it.session.id }.eachCount()
    val ordered = candidates.sortedWith(compareBy<ReviewSession> { it.session.finishedAtMillis }
        .thenBy(nullsLast()) { it.number }.thenBy { it.session.id })
    for (row in ordered) {
        val s = row.session
        val date = Instant.ofEpochMilli(s.finishedAtMillis!!).atZone(ZoneOffset.UTC).toLocalDate()
        if (DAYS.between(date, through) !in 0L..27L) continue
        val gap = when {
            s.id.isBlank() -> ReviewGap.INCOMPLETE
            row.conflicted || duplicateIds.getValue(s.id) > 1 -> ReviewGap.CONFLICT
            row.incomplete || s.exercises.isEmpty() -> ReviewGap.INCOMPLETE
            s.light -> ReviewGap.LIGHT
            else -> null
        }
        if (gap != null) {
            warnings += ReviewWarning(s.id, gap)
            continue
        }
        val workout = ReviewedWorkout(s.id, date, row.minutes?.takeIf { it > 0 })
        var hasCompleteExercise = false
        for ((id, entries) in s.exercises.groupBy { it.exerciseId }.toSortedMap()) {
            if (id.isBlank() || entries.size != 1 || entries.single().invalid()) {
                warnings += ReviewWarning(s.id, ReviewGap.INCOMPLETE, id)
                continue
            }
            hasCompleteExercise = true
            attempts.getOrPut(id) { mutableListOf() } += Attempt(workout, entries.single(), row.number)
        }
        if (date >= start) {
            // Preserve timing and session identity even if nothing qualifies for comparison.
            week += workout.copy(hasCompleteExercise = hasCompleteExercise)
            if (workout.minutes == null) warnings += ReviewWarning(s.id, ReviewGap.MISSING_TIME)
        }
    }
    val findings = attempts.mapNotNull { (id, history) -> finding(id, history, start, warnings) }
    return WeeklyReview(through, week, findings, warnings.distinct())
}

private fun finding(
    id: String,
    history: List<Attempt>,
    start: LocalDate,
    warnings: MutableList<ReviewWarning>,
): ExerciseFinding? {
    val current = history.last()
    if (current.workout.date < start) return null
    // An ID tie-breaker makes the output deterministic but cannot establish chronology.
    val ambiguous = history.groupBy { it.workout.date }.values.filter { sameDay ->
        sameDay.size > 1 && (sameDay.any { it.number == null } ||
            sameDay.distinctBy { it.number }.size != sameDay.size)
    }.flatten()
    if (ambiguous.isNotEmpty()) {
        ambiguous.forEach { warnings += ReviewWarning(it.workout.id, ReviewGap.AMBIGUOUS_ORDER, id) }
        return null
    }
    val evidence = mutableListOf(current.exposure)
    for (past in history.dropLast(1).asReversed()) {
        val gap = mismatch(current, past)
        if (gap != null) {
            warnings += ReviewWarning(past.workout.id, gap, id)
            continue
        }
        if (DAYS.between(past.workout.date, evidence.last().date) >= 14) {
            warnings += ReviewWarning(past.workout.id, ReviewGap.LONG_GAP, id)
            break
        }
        evidence += past.exposure
    }
    evidence.reverse()
    val latest = evidence.last()
    val signal = when (evidence.dropLast(1).lastOrNull()?.let { compare(latest, it) }) {
        Comparison.BETTER -> ReviewSignal.UP
        Comparison.WORSE -> ReviewSignal.DOWN
        Comparison.SAME -> if (evidence.size >= 4 &&
            DAYS.between(evidence.first().date, latest.date) >= 21 &&
            evidence.all { compare(latest, it) == Comparison.SAME }) ReviewSignal.FLAT_RUN
            else ReviewSignal.HOLD
        else -> ReviewSignal.INSUFFICIENT
    }
    return ExerciseFinding(id, current.exercise.position, signal, evidence)
}
