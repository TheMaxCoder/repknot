package com.repknot.app

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutPreviewTextTest {
    @Test fun sessionPlanLoadHidesASubstitutesInheritedLoad() {
        assertEquals("25 kg", sessionPlanLoad(25.0, "kg", substituted = false))
        assertEquals("12p", sessionPlanLoad(12.0, "plates", substituted = false))
        assertEquals("bodyweight", sessionPlanLoad(null, "bodyweight", substituted = false))
        assertEquals("7.5", sessionPlanLoad(7.5, null, substituted = false))
        assertEquals(null, sessionPlanLoad(null, "kg", substituted = false))
        // The slot's load belongs to the exercise that was replaced.
        assertEquals(null, sessionPlanLoad(25.0, "kg", substituted = true))
        assertEquals(null, sessionPlanLoad(null, "bodyweight", substituted = true))
    }

    @Test fun datesAreCompactAndUnambiguous() {
        val today = LocalDate.of(2026, 11, 1)
        assertEquals("–", previewDate(null, today))
        assertEquals("today", previewDate(today, today))
        for (days in 1L..6L) assertEquals("${days}d ago", previewDate(today.minusDays(days), today))
        assertEquals("Oct 25", previewDate(today.minusDays(7), today))
        assertEquals("Dec 31, 2025", previewDate(LocalDate.of(2025, 12, 31), today))
        assertEquals("Nov 2", previewDate(today.plusDays(1), today))
        assertEquals("Jan 1, 2027", previewDate(LocalDate.of(2027, 1, 1), today))
    }
}
