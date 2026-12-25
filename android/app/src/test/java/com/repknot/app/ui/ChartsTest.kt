package com.repknot.app.ui

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ChartsTest {
    @Test fun theRangeTakesInTheGoalWithAirAroundIt() {
        val range = chartRange(listOf(90.0, 86.0), goal = 80.0)
        assertEquals(79.0, range.start, 1e-9)
        assertEquals(91.0, range.endInclusive, 1e-9)
        // Readings that hardly move stay a small wiggle, not a full-height swing.
        val flat = chartRange(listOf(86.0, 86.1), goal = null)
        assertEquals(1.2, flat.endInclusive - flat.start, 1e-9)
        assertTrue(86.0 in flat && 86.1 in flat)
    }

    @Test fun gridlinesAreRoundNumbersAroundTheLoads() {
        assertEquals(listOf(85.0, 90.0, 95.0), chartTicks(85.0, 92.5))
        assertEquals(listOf(7.0, 8.0, 9.0), chartTicks(7.0, 9.0))
        // One load sits between two gridlines, or on the middle one.
        assertEquals(listOf(90.0, 95.0), chartTicks(92.5, 92.5))
        assertEquals(listOf(13.0, 14.0, 15.0), chartTicks(14.0, 14.0))
        assertEquals(listOf(0.0, 0.5), chartTicks(0.0, 0.0))
    }

    @Test fun monthsAreNamedWhereTheyStart() {
        val first = LocalDate.of(2026, 10, 5)
        assertEquals(listOf(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1)),
            monthStarts(first, LocalDate.of(2026, 12, 28)))
        assertEquals(emptyList<LocalDate>(), monthStarts(first, LocalDate.of(2026, 10, 31)))
        assertEquals(listOf(LocalDate.of(2027, 1, 1)), monthStarts(LocalDate.of(2026, 12, 20), LocalDate.of(2027, 1, 5)))
    }
}
