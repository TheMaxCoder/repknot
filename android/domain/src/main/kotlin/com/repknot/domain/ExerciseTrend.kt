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

/** What an exercise did against last time, by its top set (task 109): [change] is today less then. */
sealed interface Moved {
    data class Load(val change: Double, val unit: LoadUnit) : Moved
    data class Reps(val change: Double) : Moved
    data class Seconds(val change: Int) : Moved
    data object Same : Moved
    /** No earlier set to compare with. */
    data object First : Moved
    /** There is an earlier set, but a value needed to compare is missing. */
    data object Unknown : Moved
}

/** [sets] today against [last] time's, which share a unit: the load first, else reps, else seconds.
 *  Only bodyweight work may name no load; any other missing value leaves nothing to call the same. */
fun moved(sets: List<PastSet>, last: List<PastSet>): Moved {
    val strongest = compareBy<PastSet>({ it.load }, { it.reps }, { it.durationS })
    val then = last.maxWithOrNull(strongest) ?: return Moved.First
    val now = sets.filter { it.unit == then.unit }.maxWithOrNull(strongest) ?: return Moved.First
    val load = now.load
    if (load == null || then.load == null) {
        if (load != then.load || now.unit != LoadUnit.BODYWEIGHT) return Moved.Unknown
    } else if (load != then.load) return Moved.Load(hundredths(load - then.load), now.unit)
    val reps = now.reps
    if (reps != null && then.reps != null)
        return if (reps == then.reps) Moved.Same else Moved.Reps(hundredths(reps - then.reps))
    val seconds = now.durationS
    if (seconds == null || then.durationS == null) return Moved.Unknown
    return if (seconds == then.durationS) Moved.Same else Moved.Seconds(seconds - then.durationS)
}

private fun hundredths(value: Double) = Math.round(value * 100) / 100.0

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
