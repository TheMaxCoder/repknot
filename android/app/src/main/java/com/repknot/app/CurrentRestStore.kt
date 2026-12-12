package com.repknot.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class CurrentRest(val key: CurrentRestKey?, val extension: CurrentRestKey?)

/** Restore by comparing with a freshly derived key, never by trusting stored fields. */
internal class CurrentRestStore(private var saved: String?, private val persist: (String?) -> Unit) {
    private val current = MutableStateFlow(CurrentRest(null, null))
    val state = current.asStateFlow()

    fun refresh(workout: WorkoutUiState, defaults: Map<String, Int>) {
        if (workout == WorkoutUiState.Loading) return
        val key = (workout as? WorkoutUiState.Session)?.let { currentRestKey(it, defaults) }
        update(key, key?.takeIf { it.identity() == saved })
    }

    fun apply(captured: CurrentRestKey, selected: String, expected: CurrentRestAction, now: Long): Boolean {
        val (latest, active) = current.value
        if (currentRestAction(captured, latest, selected, now, active) != expected) return false
        update(latest, if (expected == CurrentRestAction.Add) captured else null)
        return true
    }

    private fun update(key: CurrentRestKey?, extension: CurrentRestKey?) {
        val identity = extension?.identity()
        if (identity != saved) {
            persist(identity)
            saved = identity
        }
        current.value = CurrentRest(key, extension)
    }

    // Length prefixes keep arbitrary IDs unambiguous without parsing them on restore.
    private fun CurrentRestKey.identity() = listOf(sessionId, setId, sessionExerciseId, exerciseId)
        .joinToString("") { "${it.length}:$it" } + ":$loggedAt:$baseTargetS"
}
