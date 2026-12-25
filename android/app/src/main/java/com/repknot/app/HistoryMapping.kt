package com.repknot.app

import com.repknot.data.SessionSnapshot

internal fun duration(s: SessionSnapshot): String? {
    val start = s.row.startedAt ?: return null
    val end = s.row.finishedAt ?: return null
    if (end < start) return null
    return "${(end - start) / 60000} min"
}

private val completedStatuses = setOf("finished", "pushed", "conflict", "conflict_deleted")

val historyOrder: Comparator<SessionSnapshot> = compareByDescending<SessionSnapshot> { it.row.performedOn }
    .thenByDescending { it.row.finishedAt ?: Long.MIN_VALUE }
    .thenByDescending { it.row.number ?: Long.MAX_VALUE }
    .thenBy { it.row.id }

fun completedHistory(snapshots: List<SessionSnapshot>): List<SessionSnapshot> = snapshots
    .filter { it.row.status in completedStatuses }
    .sortedWith(historyOrder)
    .map { snapshot -> snapshot.copy(
        exercises = snapshot.exercises.sortedWith(compareBy({ it.position }, { it.id })),
        sets = snapshot.sets.sortedWith(compareBy({ it.position }, { it.id })),
    ) }

private val datePrefix = Regex("^\\d{4}-\\d{2}-\\d{2}\\s*[-–—]\\s*")

/** Imported titles start with their date ("2026-10-30 - Upper B"); the date is shown separately. */
fun historyTitle(snapshot: SessionSnapshot): String =
    snapshot.row.title.replace(datePrefix, "").ifBlank { "Workout" }

/**
 * Airtable imports carry long analysis notes on the session, exercises and sets; the archive
 * shows them as clean as phone workouts (owner request). The records themselves are unchanged.
 */
fun historyDisplay(snapshot: SessionSnapshot): SessionSnapshot =
    if (snapshot.row.source != "import") snapshot else snapshot.copy(
        row = snapshot.row.copy(notes = null),
        exercises = snapshot.exercises.map { it.copy(notes = null) },
        sets = snapshot.sets.map { it.copy(notes = null) },
    )

/** Copy the displayed snapshot without marking the session shared for sync. */
internal fun formatHistoryWorkout(snapshot: SessionSnapshot): String {
    val visible = historyDisplay(snapshot)
    return formatSession(visible.copy(row = visible.row.copy(title = historyTitle(visible))))
}

data class HistoryExercise(val id: String, val name: String, val performedOn: String)

fun historyExercises(snapshots: List<SessionSnapshot>, query: String = ""): List<HistoryExercise> {
    val directory = linkedMapOf<String, HistoryExercise>()
    completedHistory(snapshots).forEach { snapshot ->
        val recorded = snapshot.sets.mapTo(hashSetOf()) { it.sessionExerciseId }
        snapshot.exercises.filter { it.id in recorded }.forEach { exercise ->
            directory.putIfAbsent(exercise.exerciseId, HistoryExercise(exercise.exerciseId, exercise.exerciseName, snapshot.row.performedOn))
        }
    }
    val term = query.trim()
    return directory.values.filter { it.name.contains(term, ignoreCase = true) }
        .sortedWith(compareByDescending<HistoryExercise> { it.performedOn }.thenBy { it.name }.thenBy { it.id })
}
