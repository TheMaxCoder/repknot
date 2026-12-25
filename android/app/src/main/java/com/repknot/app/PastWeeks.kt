package com.repknot.app

import com.repknot.data.SessionRow
import com.repknot.data.SessionSnapshot
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

// Past weeks (task 109): recorded workouts grouped by week.

/** Why a recorded workout is not (fully) on the server yet. */
internal enum class UploadState { WAITING, ON_PHONE, CONFLICT, DELETED_ELSEWHERE }

/** Null once uploaded; only the others are worth saying. */
internal fun uploadState(row: SessionRow): UploadState? = when (row.status) {
    "finished" -> if (row.uploadRequested) UploadState.WAITING else UploadState.ON_PHONE
    "conflict" -> UploadState.CONFLICT
    "conflict_deleted" -> UploadState.DELETED_ELSEWHERE
    else -> null
}

internal data class PastWorkout(val id: String, val title: String, val date: LocalDate, val minutes: Int?, val sets: Int,
    val light: Boolean, val dip: Boolean, val state: UploadState?)

internal data class PastWeek(val monday: LocalDate, val workouts: List<PastWorkout>)

/** [recorded] is newest first and stays so; [dips] are the sessions Progress flags as a broad dip. */
internal fun pastWeeks(recorded: List<SessionSnapshot>, dips: Set<String>): List<PastWeek> = recorded.mapNotNull { s ->
    val date = runCatching { LocalDate.parse(s.row.performedOn) }.getOrNull() ?: return@mapNotNull null
    PastWorkout(s.row.id, historyTitle(s), date, timedMinutes(s.row)?.takeIf { it > 0 }, s.sets.size, s.row.light,
        s.row.id in dips, uploadState(s.row))
}.groupBy { it.date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
    .map { (monday, workouts) -> PastWeek(monday, workouts) }
