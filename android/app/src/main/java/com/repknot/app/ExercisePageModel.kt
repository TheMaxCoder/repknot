package com.repknot.app

import com.repknot.data.SessionSnapshot
import com.repknot.domain.ExerciseTrend
import com.repknot.domain.LoadUnit
import com.repknot.domain.TopSet
import java.time.LocalDate

// The Exercise page (task 109): where the lift stands and everything recorded for it, as plain data.

/** One recorded set; [number] counts within its session. */
internal data class SetLine(val number: Int, val load: String?, val reps: Double?, val durationS: Int?, val rir: Int?,
    val note: String?)

internal data class ExerciseSession(val id: String, val date: LocalDate?, val title: String, val light: Boolean,
    val notes: List<String>, val sets: List<SetLine>)

/**
 * Every session of [recorded] (newest first) with a set of the exercise, in all units and whole, not
 * only what trends compare. Imported notes stay hidden.
 */
internal fun exerciseSessions(recorded: List<SessionSnapshot>, exerciseId: String): List<ExerciseSession> =
    recorded.mapNotNull { snapshot ->
        val shown = historyDisplay(snapshot)
        val slots = shown.exercises.filter { it.exerciseId == exerciseId }.sortedWith(compareBy({ it.position }, { it.id }))
        val sets = slots.flatMap { slot ->
            shown.sets.filter { it.sessionExerciseId == slot.id }.sortedWith(compareBy({ it.position }, { it.id }))
        }
        if (sets.isEmpty()) null else ExerciseSession(shown.row.id,
            runCatching { LocalDate.parse(shown.row.performedOn) }.getOrNull(), historyTitle(shown), shown.row.light,
            slots.mapNotNull { slot -> slot.notes?.takeIf { it.isNotBlank() } },
            sets.mapIndexed { i, set ->
                SetLine(i + 1, loadText(set.load, set.unit), set.reps, set.durationS, set.rir, set.notes?.takeIf { it.isNotBlank() })
            })
    }

/** "At 92.5 kg for 4 sessions since 9 Dec", said from two sessions in a row. */
internal data class AtLoad(val load: String, val sessions: Int, val since: LocalDate)

internal fun atLoad(trend: ExerciseTrend): AtLoad? {
    val since = trend.atLoadSince ?: return null
    if (trend.atLoadSessions < 2 || trend.unit == LoadUnit.BODYWEIGHT) return null
    val load = trend.points.last { !it.light }.load
    val text = sessionPlanLoad(load, trend.unit.name.lowercase(), substituted = false) ?: return null
    return AtLoad(text, trend.atLoadSessions, since)
}

/** A top set in parts: the load (null without one) and its unit word, the reps and the seconds. */
internal data class TopSetParts(val load: String?, val unit: String?, val reps: String?, val seconds: String?)

internal fun topSetParts(set: TopSet, unit: LoadUnit): TopSetParts {
    val load = set.load?.takeIf { unit != LoadUnit.BODYWEIGHT }
    val plates = unit == LoadUnit.PLATES
    return TopSetParts(load?.let { plainNumber(it) + if (plates) "p" else "" },
        unit.name.lowercase().takeIf { load != null && !plates }, set.reps?.let(::plainNumber), set.durationS?.toString())
}

private const val CHART_SESSIONS = 12

internal enum class ChartValue { LOAD, REPS, SECONDS }

internal data class ChartPoint(val date: LocalDate, val value: Double, val mark: String, val best: Boolean)

/** [line] is what a point's height shows, [marks] the number written on it. */
internal data class ExerciseChart(val points: List<ChartPoint>, val line: ChartValue, val marks: ChartValue)

/**
 * The top sets of the last 12 sessions: the load, with reps on it; seconds when timed; reps without
 * a load. Light days are left out, as they are not compared, unless there is nothing else.
 */
internal fun exerciseChart(trend: ExerciseTrend): ExerciseChart? {
    val recent = trend.points.filterNot { it.light }.ifEmpty { trend.points }.takeLast(CHART_SESSIONS)
    val timed = recent.none { it.reps != null } && recent.any { it.durationS != null }
    val loaded = trend.unit != LoadUnit.BODYWEIGHT && recent.any { it.load != null }
    val line = if (loaded) ChartValue.LOAD else if (timed) ChartValue.SECONDS else ChartValue.REPS
    val marks = if (timed) ChartValue.SECONDS else ChartValue.REPS
    val points = recent.mapNotNull { set ->
        val value = when (line) {
            ChartValue.LOAD -> set.load
            ChartValue.REPS -> set.reps
            ChartValue.SECONDS -> set.durationS?.toDouble()
        } ?: return@mapNotNull null
        val mark = if (timed) set.durationS?.toString() else set.reps?.let(::plainNumber)
        ChartPoint(set.date, value, mark.orEmpty(), set.sessionId == trend.best.sessionId)
    }
    return if (points.isEmpty()) null else ExerciseChart(points, line, marks)
}
