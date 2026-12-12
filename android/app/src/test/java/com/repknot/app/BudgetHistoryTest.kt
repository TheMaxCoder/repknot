package com.repknot.app

import com.repknot.data.SessionExerciseRow
import com.repknot.data.SessionRow
import com.repknot.data.SessionSnapshot
import com.repknot.data.SetRow
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetHistoryTest {
    private val today = LocalDate.of(2025, 3, 4)

    private fun snapshot(
        id: String,
        date: String = today.toString(),
        status: String = "finished",
        light: Boolean = false,
        exercises: Map<String, String> = mapOf("first" to id),
        logs: List<Pair<String, Long?>> = listOf("first" to 0L, "first" to 60_000L),
    ) = SessionSnapshot(
        SessionRow(
            id = id, performedOn = date, title = "Synthetic workout", notes = null, status = status,
            localRevision = 1, pushedLocalRevision = 0, baseRevision = null, sharedLocalRevision = null,
            number = null, serverSnapshot = null, light = light,
        ),
        exercises.entries.mapIndexed { position, (key, exerciseId) ->
            SessionExerciseRow("$id-$key", id, position, exerciseId, exerciseId)
        },
        logs.mapIndexed { position, (key, loggedAt) ->
            SetRow("$id-set-$position", id, "$id-$key", position, load = null, unit = null,
                reps = null, loggedAt = loggedAt)
        },
    )

    @Test fun recentCountsAndTimingsHaveSeparateInclusiveCalendarWindows() {
        val history = budgetHistory(listOf(
            snapshot("today"),
            snapshot("six-days", today.minusDays(6).toString(), status = "pushed", light = true),
            snapshot("seven-days", today.minusDays(7).toString()),
            snapshot("twenty-seven-days", today.minusDays(27).toString()),
            snapshot("twenty-eight-days", today.minusDays(28).toString()),
            snapshot("tomorrow", today.plusDays(1).toString()),
        ), today)

        assertEquals(mapOf("today" to 2, "six-days" to 2), history.recentSets)
        assertEquals(
            listOf("today", "six-days", "seven-days", "twenty-seven-days").associateWith { listOf(60) },
            history.intervalsS,
        )
    }

    @Test fun invalidDatesAndOtherStatusesContributeNothing() {
        val history = budgetHistory(listOf(
            snapshot("bad-date", "not a date"),
            snapshot("impossible-date", "2025-02-30"),
            snapshot("draft", status = "in_progress"),
            snapshot("conflicted", status = "conflict"),
            snapshot("deleted", status = "conflict_deleted"),
            snapshot("unknown", status = "unknown"),
        ), today)

        assertEquals(BudgetHistory(emptyMap(), emptyMap()), history)
    }

    @Test fun intervalsUseTruncatedSecondsAndIncludeBothLimits() {
        val session = snapshot("limits", logs = listOf(
            "first" to 0L,
            "first" to 44_999L,
            "first" to 89_999L,
            "first" to 689_999L,
            "first" to 1_290_998L,
            "first" to 1_891_998L,
        ))

        assertEquals(mapOf("limits" to listOf(45, 600, 600)), budgetHistory(listOf(session), today).intervalsS)
    }

    @Test fun sortByTimeAndUseOnlyAdjacentSetsOnTheSameExerciseRow() {
        val raw = snapshot("mixed", exercises = mapOf("first" to "lift", "other" to "other", "repeat" to "lift"),
            logs = listOf(
                "repeat" to 330_000L,
                "first" to 120_000L,
                "other" to 60_000L,
                "first" to 180_000L,
                "repeat" to 240_000L,
                "first" to 0L,
            ),
        )
        val session = raw.copy(exercises = raw.exercises.map {
            if (it.id == "mixed-first") it.copy(substitutedFor = "planned-lift") else it
        })
        val history = budgetHistory(listOf(session), today)

        assertEquals(mapOf("lift" to 5, "other" to 1), history.recentSets)
        assertEquals(mapOf("lift" to listOf(60, 90)), history.intervalsS)
    }

    @Test fun recentSetsAggregateAcrossSessionsButIntervalsNeverJoinThem() {
        val history = budgetHistory(listOf(
            snapshot("before", exercises = mapOf("first" to "lift"), logs = listOf("first" to 0L)),
            snapshot("after", exercises = mapOf("first" to "lift"), logs = listOf("first" to 60_000L)),
        ), today)

        assertEquals(mapOf("lift" to 2), history.recentSets)
        assertEquals(emptyMap<String, List<Int>>(), history.intervalsS)
    }

    @Test fun missingOrTiedTimestampsDiscardAllTimingButKeepCounts() {
        val history = budgetHistory(listOf(
            snapshot("untimed", light = true, exercises = mapOf("first" to "a", "other" to "b"),
                logs = listOf("first" to 0L, "first" to 60_000L, "other" to null)),
            snapshot("tied", exercises = mapOf("first" to "c", "other" to "d"),
                logs = listOf("first" to 0L, "other" to 0L, "first" to 60_000L, "first" to 135_000L)),
        ), today)

        assertEquals(mapOf("a" to 2, "b" to 1, "c" to 3, "d" to 1), history.recentSets)
        assertEquals(emptyMap<String, List<Int>>(), history.intervalsS)
    }

    @Test fun logsWithoutAnExerciseRowAreIgnored() {
        val session = snapshot("orphan", logs = listOf("first" to 0L, "missing" to null, "first" to 60_000L))

        assertEquals(BudgetHistory(mapOf("orphan" to 2), mapOf("orphan" to listOf(60))),
            budgetHistory(listOf(session), today))
    }
}
