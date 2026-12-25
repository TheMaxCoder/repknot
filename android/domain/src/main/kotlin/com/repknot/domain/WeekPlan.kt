package com.repknot.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.TemporalAdjusters

/** One program workout this week; [doneOn] is the latest date it was recorded on. */
data class WeekSlot(val key: String, val name: String, val doneOn: LocalDate?, val timesDone: Int)

/** The Monday-to-Sunday week of [today], one slot per workout in program order. */
data class WeekPlan(val today: LocalDate, val slots: List<WeekSlot>, val suggestedKey: String?) {
    val done: Int get() = slots.count { it.timesDone > 0 }
}

/** Every recorded workout of this program counts, light ones and older versions too. The suggestion
 *  is the first workout with the fewest of them, so a skipped day carries over and Monday starts at
 *  the first one; Sunday is rest. */
fun weekPlan(program: Program, sessions: List<PastSession>, today: LocalDate): WeekPlan {
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val dates = sessions
        .filter { it.finishedAtMillis != null && it.programId in program.versionIds }
        .map { it.programWorkoutKey to Instant.ofEpochMilli(it.finishedAtMillis!!).atZone(ZoneOffset.UTC).toLocalDate() }
        .filter { it.second in monday..monday.plusDays(6) }
        .groupBy({ it.first }, { it.second })
    val slots = program.workouts.sortedBy { it.sequencePosition }.map {
        val on = dates[it.key].orEmpty()
        WeekSlot(it.key, it.name, on.maxOrNull(), on.size)
    }
    val suggested = if (today.dayOfWeek == DayOfWeek.SUNDAY) null else slots.minByOrNull { it.timesDone }?.key
    return WeekPlan(today, slots, suggested)
}

/** The weekday each other not-yet-done workout would fall on: from tomorrow to Saturday, in program
 *  order, while days last. The selected workout, or else the suggested one, is today's. */
fun plannedDays(plan: WeekPlan, selectedKey: String?): Map<String, DayOfWeek> {
    val todays = selectedKey ?: plan.suggestedKey
    val days = (plan.today.dayOfWeek.value + 1..DayOfWeek.SATURDAY.value).map(DayOfWeek::of)
    return plan.slots.filter { it.timesDone == 0 && it.key != todays }
        .zip(days) { slot, day -> slot.key to day }.toMap()
}

/** What Home would suggest tomorrow; null when tomorrow is Sunday. */
fun tomorrowKey(program: Program, sessions: List<PastSession>, today: LocalDate): String? =
    weekPlan(program, sessions, today.plusDays(1)).suggestedKey
