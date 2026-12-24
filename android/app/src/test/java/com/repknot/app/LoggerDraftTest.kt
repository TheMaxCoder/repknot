package com.repknot.app

import com.repknot.domain.LoadUnit
import com.repknot.domain.PastSet
import com.repknot.domain.SetDelta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LoggerDraftTest {
    @Test fun prefillStartsAtRirOne() {
        assertEquals(LoggerValues("22.5", "8", 1), prefillValues(SetSuggestion(22.5, LoadUnit.KG, 8.0)))
        assertEquals(LoggerValues("", "", 1), prefillValues(SetSuggestion(null, LoadUnit.KG, null)))
    }

    @Test fun repsStepByOneAndStopAtOne() {
        assertEquals("9", stepReps("8", 1))
        assertEquals("1", stepReps("8", -20))
        assertEquals("1", stepReps("1", -1))
        assertEquals("0.5", stepReps("0.5", -1))
        assertEquals("9.5", stepReps("8,5", 1))
        assertEquals("1", stepReps("", 1))
        assertEquals("", stepReps("", -1))
    }

    @Test fun rirStaysWithinItsRange() {
        assertEquals(0, stepRir(1, -4, 10))
        assertEquals(10, stepRir(9, 4, 10))
    }

    @Test fun weightWithNothingToStepFromHasToBeTyped() {
        assertNull(stepLoadText("", 1, listOf(20.0), LoadUnit.KG))
        assertEquals("22.5", stepLoadText("20", 1, listOf(20.0, 22.5), LoadUnit.KG))
        assertEquals("20,0", stepLoadText("20,0", 0, emptyList(), LoadUnit.KG))
    }

    @Test fun draftComparesAsTheSetItWouldBecome() {
        val last = mapOf(LoadUnit.KG to listOf(PastSet(0, 20.0, LoadUnit.KG, 8.0, null, 1), PastSet(1, 20.0, LoadUnit.KG, 6.0, null, 1)))
        fun delta(reps: String, index: Int) = draftDelta(LoggerValues("20", reps, 1), LoadUnit.KG, index, last)
        assertEquals(SetDelta.DOWN, delta("7", 0))
        assertEquals(SetDelta.UP, delta("7", 1))
        assertEquals(SetDelta.NONE, delta("7", 2))
        assertEquals(SetDelta.NONE, delta("", 0))
    }
}
