package com.repknot.app

internal const val EXTRA_REST_S = 30

data class CurrentRestKey(
    val sessionId: String,
    val setId: String,
    val sessionExerciseId: String,
    val exerciseId: String,
    val loggedAt: Long,
    val baseTargetS: Int,
) {
    internal fun isValid(): Boolean = sessionId.isNotBlank() && setId.isNotBlank() &&
        sessionExerciseId.isNotBlank() && exerciseId.isNotBlank() && baseTargetS in 1..870 &&
        loggedAt > 0 && loggedAt <= Long.MAX_VALUE - (baseTargetS + EXTRA_REST_S) * 1000L
}

/** Always derive from saved overrides, never from the temporary display target. */
fun currentRestKey(session: WorkoutUiState.Session, overrides: Map<String, Int>): CurrentRestKey? {
    if (session.row.status != "in_progress") return null
    val sets = session.exercises.flatMap { it.sets }
    val latest = newestTimedSet(sets) ?: return null
    val loggedAt = latest.loggedAt ?: return null
    if (sets.count { it.loggedAt == loggedAt } != 1 || sets.count { it.id == latest.id } != 1) return null
    val exercise = session.exercises.singleOrNull { it.row.id == latest.sessionExerciseId } ?: return null
    if (latest.sessionId != session.row.id || exercise.row.sessionId != session.row.id || latest !in exercise.sets) return null
    val exerciseId = exercise.row.exerciseId
    val target = restTargetS(exerciseId, exercise.programRestS, overrides)
    return CurrentRestKey(session.row.id, latest.id, exercise.row.id, exerciseId, loggedAt, target)
        .takeIf { it.isValid() }
}

enum class CurrentRestAction { Add, Undo }

fun currentRestAction(
    captured: CurrentRestKey?,
    latest: CurrentRestKey?,
    selectedSessionExerciseId: String?,
    nowMillis: Long,
    activeExtension: CurrentRestKey?,
): CurrentRestAction? {
    if (latest == null || captured != latest || !latest.isValid() ||
        selectedSessionExerciseId != latest.sessionExerciseId) return null
    if (nowMillis < latest.loggedAt || nowMillis >= latest.loggedAt + latest.baseTargetS * 1000L) return null
    return when (activeExtension) {
        null -> CurrentRestAction.Add
        latest -> CurrentRestAction.Undo
        else -> null
    }
}

/** Keep overtime relative to the extended target even after the action window closes. */
fun effectiveRestOverrides(
    session: WorkoutUiState.Session,
    overrides: Map<String, Int>,
    activeExtension: CurrentRestKey?,
): Map<String, Int> {
    if (activeExtension == null || activeExtension != currentRestKey(session, overrides)) return overrides
    return overrides + (activeExtension.exerciseId to activeExtension.baseTargetS + EXTRA_REST_S)
}
