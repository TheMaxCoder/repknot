package com.repknot.domain

data class ExerciseCue(val earlierReps: Long, val laterReps: Long, val load: Double, val unit: LoadUnit)

private const val CUE_WINDOW_MS = 28L * 24 * 60 * 60 * 1000

fun exerciseCue(p: Prescription, startedAt: Long?, history: List<PastSession>): ExerciseCue? {
    if (startedAt == null || p.sets < 2 || p.exerciseId.isBlank()) return null
    if (p.unit != LoadUnit.KG && p.unit != LoadUnit.LB) return null

    // Select by identity before checking comparability: never reach past a newer mismatch.
    val recent = history.filter { session ->
        session.finishedAtMillis != null && session.finishedAtMillis >= startedAt - CUE_WINDOW_MS &&
            session.exercises.any { it.exerciseId == p.exerciseId }
    }.sortedByDescending { it.finishedAtMillis }
    if (recent.size < 2) return null
    val (later, earlier) = recent
    if (later.finishedAtMillis!! >= startedAt || later.finishedAtMillis == earlier.finishedAtMillis ||
        earlier.finishedAtMillis == recent.getOrNull(2)?.finishedAtMillis) return null
    if (later.id == earlier.id || later.light || earlier.light) return null

    fun setsFor(session: PastSession): List<PastSet>? {
        if (session.disputed) return null
        val exercise = session.exercises.singleOrNull { it.exerciseId == p.exerciseId } ?: return null
        if (exercise.hasOmittedSets) return null
        val sets = exercise.sets
        if (sets.size != p.sets || (exercise.plannedSets ?: 0) > sets.size) return null
        if (sets.distinctBy { it.position }.size != sets.size) return null
        return sets
    }
    val before = setsFor(earlier) ?: return null
    val after = setsFor(later) ?: return null
    val load = before.first().load ?: return null
    if (!load.isFinite() || load <= 0) return null
    fun total(sets: List<PastSet>): Long? = sets.sumOf { set ->
        if (set.durationS != null || set.unit != p.unit || set.load != load) return null
        val reps = set.reps ?: return null
        if (reps <= 0 || reps > Int.MAX_VALUE || reps % 1.0 != 0.0) return null
        reps.toLong()
    }
    val earlierReps = total(before) ?: return null
    val laterReps = total(after) ?: return null
    if (earlierReps == laterReps) return null
    return ExerciseCue(earlierReps, laterReps, load, p.unit)
}
