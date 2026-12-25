package com.repknot.app

import com.repknot.domain.BodySummary
import com.repknot.domain.DipAlert
import com.repknot.domain.DipAlertKind
import com.repknot.domain.ExerciseProgress
import com.repknot.domain.Moved
import com.repknot.domain.WaistStatus
import com.repknot.domain.WaistTrend
import com.repknot.domain.WeekPlan
import com.repknot.domain.moved
import com.repknot.domain.plannedDays
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month

// What Home's cards say (task 109), as plain data; strings.xml has the words.

/** One box of the week strip: today's, already done on [doneOn], or due on [plannedOn]. */
internal data class WeekBox(val key: String, val name: String, val today: Boolean, val doneOn: LocalDate?,
                            val plannedOn: DayOfWeek?)

/** The workout whose box says Today: the current or picked one [chosen], else the suggestion until
 *  a workout has been done today. Null on a rest day with nothing chosen. */
internal fun todayKey(chosen: String?, doneToday: Boolean, suggested: String?): String? =
    chosen ?: suggested.takeUnless { doneToday }

internal fun weekBoxes(plan: WeekPlan, todayKey: String?): List<WeekBox> {
    // With no box for today (""), the suggested workout gets a later day like the others.
    val later = plannedDays(plan, todayKey.orEmpty())
    return plan.slots.map { slot ->
        val today = slot.key == todayKey
        WeekBox(slot.key, slot.name, today, slot.doneOn.takeUnless { today }, later[slot.key])
    }
}

/** A box is picked whose card differs from the day's own; tapping it again, or Back, returns. */
internal fun canUnpick(picked: String?, doneToday: Boolean, suggested: String?): Boolean =
    picked != null && picked != todayKey(null, doneToday, suggested)

internal enum class Mark { GO_UP, SLIPPING, COACH }

/** The marks behind an exercise's name: Progress's "Ready to move up" and "Needs a look", and an
 *  open coach note. */
internal fun marks(exerciseId: String, items: List<ExerciseProgress>, hasNote: Boolean): List<Mark> {
    val group = items.firstOrNull { it.exerciseId == exerciseId }?.let(::progressGroup)
    return listOfNotNull(
        Mark.GO_UP.takeIf { group == ProgressGroup.READY },
        Mark.SLIPPING.takeIf { group == ProgressGroup.NEEDS_A_LOOK },
        Mark.COACH.takeIf { hasNote })
}

internal sealed interface DoneRow {
    data class One(val name: String, val moved: Moved) : DoneRow
    /** Exercises that did as last time, counted together; [all] when nothing else is listed. */
    data class Unchanged(val count: Int, val all: Boolean) : DoneRow
}

/** The done card's rows: what moved by name, in workout order, then the unchanged as one count. */
internal fun doneRows(exercises: List<DoneExercise>): List<DoneRow> {
    val rows = exercises.map { DoneRow.One(it.name, moved(it.sets, it.last)) }
    val same = rows.count { it.moved == Moved.Same }
    if (same < 2) return rows
    val rest = rows.filterNot { it.moved == Moved.Same }
    return rest + DoneRow.Unchanged(same, all = rest.isEmpty())
}

/** The Strength card. [slipping] is its chip, null with nothing recorded; [ready] counts today's
 *  lifts, [down] names every lift in "Needs a look", and an [alert] takes the line over. */
internal data class Strength(val slipping: Boolean?, val ready: Int, val down: List<String>, val alert: DipAlert?)

/** [today]: the day's exercises, or null on a day without any, when every ready lift counts. */
internal fun strength(progress: ProgressUiState, today: Set<String>?): Strength {
    val down = progress.items.filter { progressGroup(it) == ProgressGroup.NEEDS_A_LOOK }.map { it.name }
    val ready = progress.items.count { progressGroup(it) == ProgressGroup.READY && (today == null || it.exerciseId in today) }
    val alert = progress.dipAlert
    // One lift or a passing off day is not slipping (task 109).
    val slipping = alert != null && alert.kind != DipAlertKind.NOTICE || down.size >= 2
    return Strength(slipping.takeIf { progress.items.isNotEmpty() }, ready, down, alert)
}

private val NAMED_AFTER = setOf("Arnold", "Bulgarian", "Cuban", "Jefferson", "Nordic", "Pendlay", "Romanian",
    "Smith", "Zercher", "Zottman")

/** An exercise name inside a sentence: a small first letter, unless it is someone's or a place's. */
internal fun midSentence(name: String): String =
    if (name.length < 2 || !name[1].isLowerCase() || name.substringBefore(' ') in NAMED_AFTER) name
    else name.replaceFirstChar { it.lowercase() }

internal enum class WaistTag { UP, FLAT, DOWN, GOAL_REACHED, TOO_FAST }
internal enum class MonthPart { EARLY, MID, LATE }

/** "Early December": when a stretch began, to about ten days. */
internal data class Since(val part: MonthPart, val month: Month)

internal fun since(date: LocalDate) = Since(
    when { date.dayOfMonth <= 10 -> MonthPart.EARLY; date.dayOfMonth <= 20 -> MonthPart.MID; else -> MonthPart.LATE },
    date.month)

internal sealed interface WaistAdvice {
    /** Flat since a reading, or for [weeks] of the long trend when recent readings are too few. */
    data class Flat(val since: Since?, val weeks: Int?) : WaistAdvice
    data class Up(val since: Since?) : WaistAdvice
    /** Going down, towards [goalCm] around [on]. */
    data class OnCourse(val goalCm: Double, val on: LocalDate) : WaistAdvice
    data object TooFast : WaistAdvice
    data object GoalReached : WaistAdvice
    data object NoTrend : WaistAdvice
}

/** The waist card: its tag ([weeks] for a flat one), one line of advice, the distance to the goal
 *  while above it, and where the chart's flat or rising stretch starts. */
internal data class WaistCard(val tag: WaistTag?, val weeks: Int?, val advice: WaistAdvice?, val aboveGoalCm: Double?,
                              val highlightFrom: LocalDate?)

internal fun waistCard(status: WaistStatus, body: BodySummary?): WaistCard {
    val above = body?.toGoalCm?.takeIf { it > 0 }
    val start = status.since?.let(::since)
    fun card(tag: WaistTag?, advice: WaistAdvice?, weeks: Int? = null, from: LocalDate? = null) =
        WaistCard(tag, weeks, advice, above, from)
    return when (status.trend) {
        WaistTrend.NO_DATA -> card(null, null)
        WaistTrend.GOAL_REACHED -> card(WaistTag.GOAL_REACHED, WaistAdvice.GoalReached)
        WaistTrend.TOO_FAST -> card(WaistTag.TOO_FAST, WaistAdvice.TooFast)
        WaistTrend.UP -> card(WaistTag.UP, WaistAdvice.Up(start), from = status.since)
        WaistTrend.FLAT -> card(WaistTag.FLAT, WaistAdvice.Flat(start, status.weeks), status.weeks, status.since)
        WaistTrend.DOWN -> card(WaistTag.DOWN, body?.goalDate?.let { WaistAdvice.OnCourse(body.goalCm, it) })
        WaistTrend.UNCLEAR -> card(null, WaistAdvice.NoTrend)
    }
}

/** Where the logger would be: the set to log next; [of] is null without a planned number. */
internal data class NextSet(val exerciseId: String, val number: Int, val of: Int?)

/** Null when every set is logged. */
internal fun nextSet(exercises: List<ExerciseCompletion>, lastLogged: String?): NextSet? {
    val id = loggerSelection(null, exercises, lastLogged) ?: return null
    val exercise = exercises.first { it.id == id }
    val number = exercise.completed + 1
    return NextSet(id, number, exercise.target?.takeIf { it >= number })
}
