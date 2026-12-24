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

/** The unfinished exercises that follow [exerciseId] in workout order, wrapping round; the first is next. */
internal fun upcoming(exerciseId: String, exercises: List<ExerciseCompletion>): List<String> {
    val index = exercises.indexOfFirst { it.id == exerciseId }
    return remainingExercises(exercises.drop(index + 1) + exercises.take(index.coerceAtLeast(0))).map { it.id }
}

/** A finished exercise the logger stays on. [nextId] null: nothing is unfinished. */
internal data class Hold(val exerciseId: String, val nextId: String?)

/**
 * The hold that the set completing [heldExerciseId] started, while that exercise is still on screen
 * and finished. A removed set, a move elsewhere or a raised plan ends it.
 */
internal fun holdFor(heldExerciseId: String?, selected: String?, exercises: List<ExerciseCompletion>): Hold? {
    if (heldExerciseId == null || heldExerciseId != selected || exercises.none { it.id == heldExerciseId }) return null
    val next = afterLog(heldExerciseId, exercises)
    return if (next == heldExerciseId) null else Hold(heldExerciseId, next)
}

/**
 * Whether the held logger opens the next exercise by itself: the rest has reached its target or is
 * no longer running ([restElapsedS] null), and nothing on screen is [blocked] by the owner's input.
 */
internal fun shouldSwitch(hold: Hold?, restElapsedS: Long?, targetS: Int, blocked: Boolean): Boolean =
    hold?.nextId != null && !blocked && (restElapsedS == null || restElapsedS >= targetS)

/** The exercise shown, and the set that holds it there. */
internal data class LoggerPosition(val selected: String?, val heldSetId: String?)

/**
 * Where a logger without saved state starts, from the newest logged set and the running rest: held
 * on its finished exercise while that rest runs or nothing is unfinished, otherwise on the next one.
 */
internal fun startPosition(newestSetId: String?, newestExerciseId: String?, exercises: List<ExerciseCompletion>,
                           restElapsedS: Long?, targetS: Int): LoggerPosition {
    if (newestSetId == null || exercises.none { it.id == newestExerciseId })
        return LoggerPosition(selectedExerciseId(null, exercises), null)
    val hold = holdFor(newestExerciseId, newestExerciseId, exercises)
        ?: return LoggerPosition(newestExerciseId, null)
    return if (shouldSwitch(hold, restElapsedS, targetS, blocked = false)) LoggerPosition(hold.nextId, null)
    else LoggerPosition(newestExerciseId, newestSetId)
}

internal data class ExerciseCompletion(val id: String, val target: Int?, val completed: Int)
