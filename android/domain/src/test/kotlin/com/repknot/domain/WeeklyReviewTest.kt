package com.repknot.domain

import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class WeeklyReviewTest {
    private val end = LocalDate.of(2026, 2, 1)
    private fun lift(id: String = "row", reps: Double = 7.0, position: Int = 0,
        unit: LoadUnit = LoadUnit.KG, load: Double = 12.5) =
        PastExercise(position, id, listOf(PastSet(0, load, unit, reps, null, 1)), plannedSets = 1)

    private fun day(ago: Int, vararg lifts: PastExercise, id: String = "s$ago"): ReviewSession {
        val date = end.minusDays(ago.toLong()).atStartOfDay().toInstant(ZoneOffset.UTC)
        return ReviewSession(PastSession(id, null, null, date.toEpochMilli(), lifts.toList()), minutes = 31)
    }

    @Test fun isolatesFlatRunAndReplaysTheSameEvidence() {
        val history = listOf(21, 14, 7, 0).mapIndexed { i, ago ->
            day(ago, lift(), lift("press", 5.0 + i, 1))
        }
        val report = weeklyReview(history, end)
        assertEquals(report, weeklyReview(history.reversed() + history.last(), end))
        assertEquals(listOf("s0"), report.week.map { it.id })
        val row = report.findings.single { it.exerciseId == "row" }
        assertEquals(ReviewSignal.FLAT_RUN, row.signal)
        assertEquals(listOf("s21", "s14", "s7", "s0"), row.evidence.map { it.sessionId })
        val press = report.findings.single { it.exerciseId == "press" }
        assertEquals(Comparison.BETTER, press.previous)
        assertEquals(Comparison.BETTER, press.windowStart)
        assertEquals("s7", press.evidence.dropLast(1).last().sessionId)
        assertEquals(8.0, press.evidence.last().sets.single().reps!!, 0.0)
        assertEquals(ReviewSignal.UP, press.signal)
    }

    @Test fun quietWeekCanHoldWithoutInventingAStall() {
        val review = weeklyReview(listOf(day(7, lift()), day(0, lift())), end)
        assertEquals(ReviewSignal.HOLD, review.findings.single().signal)
        assertTrue(weeklyReview(emptyList(), end).findings.isEmpty())
    }
    @Test fun windowsUsePerformedDayAndIgnoreDraftsAndFutureRows() {
        val draft = day(1, lift()).let { it.copy(session = it.session.copy(finishedAtMillis = null)) }
        val history = listOf(28, 27, 16, 7, 6, 0, -1).map { day(it, lift()) } + draft
        val report = weeklyReview(history, end)
        assertEquals(listOf("s6", "s0"), report.week.map { it.id })
        assertEquals(listOf("s27", "s16", "s7", "s6", "s0"),
            report.findings.single().evidence.map { it.sessionId })
    }

    @Test fun skipsIncompatibleAttemptsAndKeepsTheClosestValidOne() {
        val report = weeklyReview(listOf(
            day(9, lift(reps = 9.0)), day(6, lift(unit = LoadUnit.LB)),
            day(5, lift(position = 2)), day(4, lift(load = 11.0)),
            day(0, lift()).copy(minutes = null)), end)
        val result = report.findings.single()
        assertEquals(ReviewSignal.DOWN, result.signal)
        assertEquals(listOf("s9", "s0"), result.evidence.map { it.sessionId })
        assertNull(report.week.last().minutes)
        assertEquals(setOf(ReviewGap.MISSING_TIME, ReviewGap.UNIT_CHANGED, ReviewGap.ORDER_CHANGED,
            ReviewGap.LOAD_CHANGED), report.warnings.map { it.gap }.toSet())
    }

    @Test fun withholdsVerdictForIncompatibleOrInsufficientHistory() {
        val base = lift()
        val one = base.sets.single()
        val timed = base.copy(sets = listOf(one.copy(reps = null, durationS = 15)))
        val two = base.copy(sets = listOf(one, one.copy(position = 1)))
        for ((prior, expected) in listOf(
            day(14, base) to ReviewGap.LONG_GAP,
            day(1, timed) to ReviewGap.MODE_CHANGED,
            day(1, two) to ReviewGap.SET_COUNT_CHANGED,
            day(1, base.copy(sets = emptyList())) to ReviewGap.INCOMPLETE,
            day(1, base.copy(plannedSets = 2)) to ReviewGap.INCOMPLETE,
            day(1, base.copy(sets = listOf(one.copy(load = null)))) to ReviewGap.INCOMPLETE,
            day(1, base).copy(conflicted = true) to ReviewGap.CONFLICT,
            day(1, base).copy(incomplete = true) to ReviewGap.INCOMPLETE,
            day(1, base).let { it.copy(session = it.session.copy(light = true)) } to ReviewGap.LIGHT
        )) {
            val report = weeklyReview(listOf(prior, day(0, base)), end)
            assertEquals(expected, report.warnings.single().gap)
            assertEquals(ReviewSignal.INSUFFICIENT, report.findings.single().signal)
            assertEquals(Comparison.NOT_COMPARABLE, report.findings.single().previous)
        }
    }

    @Test fun duplicateIdentityWithDifferentContentIsNeverResolvedByInputOrder() {
        val inputs = listOf(day(0, lift()), day(0, lift(reps = 12.0)))
        val report = weeklyReview(inputs, end)
        assertEquals(report, weeklyReview(inputs.reversed(), end))
        assertEquals(ReviewGap.CONFLICT, report.warnings.single().gap)
        assertTrue(report.week.isEmpty())
        assertTrue(report.findings.isEmpty())
    }

    @Test fun sameDayOrderingRequiresEvidence() {
        val first = day(0, lift(), id = "z")
        val second = day(0, lift(reps = 9.0), id = "a")
        val ambiguous = weeklyReview(listOf(first, second), end)
        assertTrue(ambiguous.findings.isEmpty())
        assertEquals(setOf(ReviewGap.AMBIGUOUS_ORDER), ambiguous.warnings.map { it.gap }.toSet())
        val ordered = weeklyReview(listOf(second.copy(number = 4), first.copy(number = 3)), end)
        assertEquals(ReviewSignal.UP, ordered.findings.single().signal)
        assertEquals(listOf("z", "a"), ordered.week.map { it.id })
    }

    @Test fun shortRunAndChangingPerformanceDoNotQualifyAsFlat() {
        val short = listOf(3, 2, 1, 0).map { day(it, lift()) }
        assertEquals(ReviewSignal.HOLD, weeklyReview(short, end).findings.single().signal)
        val changed = listOf(21, 14, 7, 0).map { day(it, lift(reps = if (it == 14) 9.0 else 7.0)) }
        assertEquals(ReviewSignal.HOLD, weeklyReview(changed, end).findings.single().signal)
    }

    @Test fun previousAndWindowStartCanPointInOppositeDirections() {
        val history = listOf(day(15, lift(reps = 5.0)), day(7, lift(reps = 10.0)), day(0, lift()))
        val result = weeklyReview(history, end).findings.single()
        assertEquals(Comparison.WORSE, result.previous)
        assertEquals(Comparison.BETTER, result.windowStart)
    }

    @Test fun timedAndEffortAdjustedComparisonsUseDomainThresholds() {
        fun timed(seconds: Int) = PastExercise(1, "hold",
            listOf(PastSet(0, null, LoadUnit.BODYWEIGHT, null, seconds, null)))
        val row = lift()
        val effort = row.copy(sets = listOf(row.sets.single().copy(reps = 6.0, rir = 2)))
        val history = listOf(day(7, row, timed(18)), day(0, effort, timed(23)))
        val report = weeklyReview(history, end).findings.associateBy { it.exerciseId }
        assertEquals(ReviewSignal.HOLD, report.getValue("row").signal)
        assertEquals(ReviewSignal.UP, report.getValue("hold").signal)
    }
}
