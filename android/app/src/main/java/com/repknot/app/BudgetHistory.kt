package com.repknot.app

import com.repknot.data.SessionSnapshot
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit.DAYS

internal data class BudgetHistory(val recentSets: Map<String, Int>, val intervalsS: Map<String, List<Int>>)

internal fun budgetHistory(snapshots: List<SessionSnapshot>, today: LocalDate): BudgetHistory {
    val recentSets = mutableMapOf<String, Int>()
    val intervalsS = mutableMapOf<String, MutableList<Int>>()
    for (snapshot in snapshots) {
        if (snapshot.row.status != "finished" && snapshot.row.status != "pushed") continue
        val date = try {
            LocalDate.parse(snapshot.row.performedOn)
        } catch (_: DateTimeParseException) {
            continue
        }
        val age = DAYS.between(date, today)
        if (age !in 0L..27L) continue

        val exerciseIds = snapshot.exercises.associate { it.id to it.exerciseId }
        val sets = snapshot.sets.filter { it.sessionExerciseId in exerciseIds }
        if (age <= 6) {
            for (set in sets) {
                val exerciseId = exerciseIds.getValue(set.sessionExerciseId)
                recentSets[exerciseId] = recentSets.getOrDefault(exerciseId, 0) + 1
            }
        }

        // Partial or tied timestamps cannot establish which sets were adjacent.
        val timed = sets.mapNotNull { set -> set.loggedAt?.let { it to set.sessionExerciseId } }
        if (timed.size != sets.size) continue
        val adjacent = timed.sortedBy { it.first }.zipWithNext()
        if (adjacent.any { (earlier, later) -> earlier.first == later.first }) continue
        for ((earlier, later) in adjacent) {
            if (earlier.second != later.second) continue
            val seconds = (later.first - earlier.first) / 1_000
            if (seconds in 45L..600L) {
                val exerciseId = exerciseIds.getValue(later.second)
                intervalsS.getOrPut(exerciseId) { mutableListOf() }.add(seconds.toInt())
            }
        }
    }
    return BudgetHistory(recentSets, intervalsS)
}
