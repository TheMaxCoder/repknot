package com.repknot.app

/**
 * Keep a valid explicit selection; otherwise return to the exercise of the most recently logged
 * set (a recreated screen must not jump away from it, task 027); otherwise choose the first
 * unfinished exercise.
 */
internal fun selectedExerciseId(selected: String?, exercises: List<ExerciseCompletion>, lastLogged: String? = null): String? =
    exercises.firstOrNull { it.id == selected }?.id
        ?: exercises.firstOrNull { it.id == lastLogged }?.id
        ?: exercises.firstOrNull { it.target == null || it.target <= 0 || it.completed < it.target }?.id
        ?: exercises.lastOrNull()?.id

/**
 * Where the logger goes after a set of [loggedId]: it stays while that exercise has no positive
 * target or is below it, else opens the next unfinished one, wrapping round. Null: all done.
 */
internal fun afterLog(loggedId: String, exercises: List<ExerciseCompletion>): String? {
    val index = exercises.indexOfFirst { it.id == loggedId }
    if (index < 0) return selectedExerciseId(null, exercises)
    val target = exercises[index].target
    if (target == null || target <= 0 || exercises[index].completed < target) return loggedId
    return remainingExercises(exercises.drop(index + 1) + exercises.take(index)).firstOrNull()?.id
}

/**
 * The logger's exercise. A valid selection stays; a recreated screen (and the all-done screen,
 * which has no selection) applies [afterLog] to the newest logged set. Null: all done.
 */
internal fun loggerSelection(selected: String?, exercises: List<ExerciseCompletion>, lastLogged: String?): String? =
    exercises.firstOrNull { it.id == selected }?.id
        ?: if (exercises.any { it.id == lastLogged }) afterLog(lastLogged!!, exercises)
        else selectedExerciseId(null, exercises)

internal data class ExerciseCompletion(val id: String, val target: Int?, val completed: Int)
