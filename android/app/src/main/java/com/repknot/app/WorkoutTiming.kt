package com.repknot.app

import com.repknot.data.ProgramExerciseRow
import com.repknot.data.ProgramWorkoutRow
import com.repknot.data.SetRow

fun programRestS(workoutKey: String?, programId: String?, workouts: List<ProgramWorkoutRow>,
                 prescriptions: List<ProgramExerciseRow>, exerciseId: String): Int? {
    if (workoutKey == null || programId == null) return null
    val workout = workouts.firstOrNull { it.programId == programId && it.key == workoutKey } ?: return null
    return prescriptions.filter { it.workoutId == workout.id && it.exerciseId == exerciseId }
        .minByOrNull { it.position }?.restSMax
}

/**
 * A saved target remembers the program rest it replaced ("none" when the exercise was
 * unplanned), so a later program change to that rest can retire it (task 099).
 */
fun restOverrideKey(exerciseId: String, programRestS: Int?): String = "$exerciseId@${programRestS ?: "none"}"

/**
 * A bare exercise id carries the transient extension for the current rest. Otherwise the
 * exercise's one saved target applies on every day, planned or not (task 099).
 */
fun restTargetS(exerciseId: String, programRestS: Int?, overrides: Map<String, Int>): Int =
    overrides[exerciseId] ?: overrides[restOverrideKey(exerciseId, programRestS)]
        ?: overrides.entries.firstOrNull { '@' in it.key && it.key.substringBeforeLast('@') == exerciseId }?.value
        ?: programRestS ?: 120

fun toggledRestTarget(current: Int): Int = if (current <= 120) 180 else 120

data class RestState(val sessionExerciseId: String, val elapsedS: Long)

internal fun newestTimedSet(sets: List<SetRow>): SetRow? = sets.fold(null as SetRow?) { newest, set ->
    val loggedAt = set.loggedAt
    if (loggedAt != null && (newest == null || loggedAt >= newest.loggedAt!!)) set else newest
}

fun restState(nowMillis: Long, status: String, sets: List<SetRow>): RestState? {
    if (status != "in_progress") return null
    val newest = newestTimedSet(sets) ?: return null
    val elapsed = ((nowMillis - newest.loggedAt!!) / 1000).coerceAtLeast(0)
    return if (elapsed > 900) null else RestState(newest.sessionExerciseId, elapsed)
}

fun restProgress(elapsedS: Long, targetS: Int): Float =
    if (targetS <= 0) 1f else (elapsedS.toFloat() / targetS).coerceIn(0f, 1f)

fun restCountdownLevel(nowMillis: Long, startMillis: Long, endMillis: Long): Int {
    if (endMillis <= startMillis || nowMillis >= endMillis) return 1000
    if (nowMillis <= startMillis) return 0
    return (((nowMillis.toDouble() - startMillis) / (endMillis.toDouble() - startMillis)) * 1000).toInt().coerceIn(0, 1000)
}

fun restText(seconds: Long): String = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"

fun elapsedWorkoutText(startedAt: Long?, nowMillis: Long, status: String): String? {
    if (status != "in_progress" || startedAt == null) return null
    val minutes = ((nowMillis - startedAt) / 60000).coerceAtLeast(0)
    return if (minutes < 60) "$minutes min" else "${minutes / 60} h ${minutes % 60} min"
}

/** When the current rest reaches its target; null when no rest is running in an in-progress session. */
data class RestAlertPlan(val atMillis: Long, val exerciseName: String, val targetS: Int)

fun restAlertPlan(session: WorkoutUiState.Session, overrides: Map<String, Int>): RestAlertPlan? {
    if (session.row.status != "in_progress") return null
    val newest = newestTimedSet(session.exercises.flatMap { it.sets }) ?: return null
    val exercise = session.exercises.firstOrNull { it.row.id == newest.sessionExerciseId } ?: return null
    val target = restTargetS(exercise.row.exerciseId, exercise.programRestS, overrides)
    return RestAlertPlan(newest.loggedAt!! + target * 1000L, exercise.row.exerciseName, target)
}

/** Upload bar position while [step] runs: past steps are full, the running one counts half. */
fun uploadFraction(step: com.repknot.data.SyncStep): Float =
    (step.ordinal + 0.5f) / com.repknot.data.SyncStep.entries.size
