package com.repknot.app

import com.repknot.data.CheckInRow
import com.repknot.domain.BodySummary
import com.repknot.domain.BodyTrend
import com.repknot.domain.BodyVerdict
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class BodyTextTest {
    private val today = LocalDate.parse("2026-11-09")
    private val waist = BodyTrend(91.5, today, -0.6, weeks = 12, recentPerWeek = -0.1)
    private val weight = BodyTrend(74.6, today, -0.1)
    private val s = BodySummary(waist, weight, 80.0, 11.5, LocalDate.parse("2026-12-20"), -0.2, BodyVerdict.ON_TRACK)

    @Test fun rates() {
        assertEquals("−0.6 cm/week over 12 weeks · 80 cm around Dec 20", rateLine(s))
        assertEquals("+0.6 cm/week over 5 weeks", rateLine(s.copy(waist = waist.copy(perWeek = 0.6, weeks = 5), goalDate = null)))
        assertEquals("Not enough check-ins for a trend (needs 3 different weeks)", rateLine(s.copy(waist = waist.copy(perWeek = null))))
        assertEquals("", rateLine(s.copy(waist = null)))
        assertEquals("Last 4 weeks: −0.1 cm/week", recentRateLine(s))
        assertEquals("", recentRateLine(s.copy(waist = waist.copy(recentPerWeek = null))))
        assertEquals("", recentRateLine(s.copy(waist = waist.copy(perWeek = null))))
        assertEquals("Last 4 weeks: 0 cm/week", recentRateLine(s.copy(waist = waist.copy(recentPerWeek = -0.04))))
    }
    @Test fun measurementsAndTheWeightTrend() {
        assertEquals("91.75 cm", bodyMeasurement(91.75, "cm"))
        assertEquals("74.6 kg", bodyMeasurement(74.6, "kg"))
        assertEquals("−0.1 kg/week (−0.2 %/week)", weightTrendLine(s))
        assertEquals("−0.1 kg/week", weightTrendLine(s.copy(weightPctPerWeek = null)))
        assertEquals("", weightTrendLine(s.copy(weight = weight.copy(perWeek = null))))
        assertEquals("", weightTrendLine(s.copy(weight = null)))
    }
    @Test fun verdicts() {
        assertEquals("On track — waist down, strength holding.", verdictLine(s, 0, false))
        assertEquals("On track — waist down; keep an eye on your strength.", verdictLine(s, 1, false))
        assertEquals("On track — waist down; keep an eye on your strength.", verdictLine(s, 0, true))
        assertEquals("Waist hasn't moved in 12 weeks — consider tightening the deficit.", verdictLine(s.copy(verdict = BodyVerdict.STALLED), 0, false))
        assertEquals("Losing over 1 % of bodyweight a week while strength slips — consider eating a bit more.", verdictLine(s.copy(verdict = BodyVerdict.TOO_FAST), 0, false))
        assertEquals("Goal reached — time to set the next phase.", verdictLine(s.copy(verdict = BodyVerdict.GOAL_REACHED), 0, false))
        assertEquals("", verdictLine(s.copy(verdict = BodyVerdict.NOT_ENOUGH_DATA), 0, false))
    }
    @Test fun aStalledWaistDropsTheGoalDateFromTheLongTrend() {
        assertEquals("−0.6 cm/week over 12 weeks · 80 cm around Dec 20", longRateLine(s, stalled = false))
        assertEquals("−0.6 cm/week over 12 weeks", longRateLine(s, stalled = true))
    }
    @Test fun aFallingWaistIsNotToldToTightenTheDeficit() {
        val stalled = s.copy(verdict = BodyVerdict.STALLED)
        assertEquals("", pageVerdict(stalled, WaistTag.DOWN, 0, false))
        assertEquals(verdictLine(stalled, 0, false), pageVerdict(stalled, null, 0, false))
        assertEquals(verdictLine(s, 0, false), pageVerdict(s, WaistTag.DOWN, 0, false))
    }
    @Test fun rowsAndParsing() {
        val row = CheckInRow("id", "2026-10-31", 74.6, 91.5, pending = true)
        assertEquals("Oct 31 · 74.6 kg · 91.5 cm · waiting to upload", checkInLine(row))
        assertEquals("Oct 31 · 74.6 kg · 91.5 cm · waiting to upload", checkInLine(row.copy(uploadRequested = true)))
        assertEquals("Oct 31 · waist 91.5 cm", checkInLine(row.copy(weightKg = null, pending = false)))
        assertEquals("Oct 25 · 74.5 kg · 91.75 cm", checkInLine(row.copy(checkedOn = "2026-10-25", weightKg = 74.5, waistCm = 91.75, pending = false)))
        assertEquals("Sep 30 · chest 104 · arms 36.5", checkInLine(row.copy(checkedOn = "2026-09-30", weightKg = null, waistCm = null, chestCm = 104.0, armsCm = 36.5, pending = false)))
        assertEquals("Oct 31 · 74.6 kg", checkInLine(row.copy(waistCm = null, pending = false)))
        val parsed = parseCheckIn("2026-10-31", "74,6", "", " hi ")!!
        assertEquals(74.6, parsed.weightKg!!, 0.0)
        assertEquals("hi", parsed.notes)
        listOf("0", "1000", "NaN", "x").forEach { assertNull(parseCheckIn("2026-10-31", it, "80", "")) }
        assertNull(parseCheckIn("bad", "74", "", ""))
        assertNull(parseCheckIn("2026-10-31", "", "", ""))
    }
}
