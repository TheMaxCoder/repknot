package com.repknot.domain

import java.time.LocalDate

/** A session's top set of one exercise: the heaviest, then the most reps, then the longest. */
data class TopSet(val sessionId: String, val date: LocalDate, val load: Double?, val reps: Double?,
    val durationS: Int?, val light: Boolean)

/** [points]: one per session with the exercise in [unit], oldest first; [last] is the newest.
 *  [best]: the strongest top set, at the first session that reached it; light sessions are left
 *  out unless every one is light. [atLoadSessions]: the latest non-light sessions in a row at one
 *  load, the oldest of them on [atLoadSince]. */
data class ExerciseTrend(val unit: LoadUnit, val points: List<TopSet>, val best: TopSet, val last: TopSet,
    val atLoadSessions: Int, val atLoadSince: LocalDate?)

private val byStrength = compareBy<TopSet>({ it.load }, { it.reps }, { it.durationS })

fun exerciseTrend(sessions: List<PastSession>, exerciseId: String): ExerciseTrend? {
    val exposures = lineage(sessions, exerciseId)
    if (exposures.isEmpty()) return null
    val points = exposures.map { e ->
        e.sets.map { TopSet(e.sessionId, e.date, it.load, it.reps, it.durationS, e.light) }.maxWith(byStrength)
    }
    val normal = points.filterNot { it.light }
    val load = normal.lastOrNull()?.load
    val atLoad = if (load == null) emptyList() else normal.takeLastWhile { it.load == load }
    return ExerciseTrend(exposures.last().unit, points, normal.ifEmpty { points }.maxWith(byStrength),
        points.last(), atLoad.size, atLoad.firstOrNull()?.date)
}
