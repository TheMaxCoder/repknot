package com.repknot.app

import org.junit.Assert.assertEquals
import org.junit.Test

class ActionGuardTest {
    @Test fun aDoubleTapReachesOnlyTheFirstAction() {
        val guard = ActionGuard("log:a:2")
        assertEquals(true, guard.tap(1_000))
        assertEquals(false, guard.tap(1_100))
        assertEquals(true, guard.tap(1_400))
    }

    @Test fun anyChangeOfTheActionHoldsTapsBackForAMoment() {
        val guard = ActionGuard("log:a:2")
        // The last set is stored and the button now opens the next exercise.
        guard.show("go:b", 5_000)
        assertEquals(false, guard.tap(5_100))
        // The automatic switch arrives just before the tap meant for Go to.
        guard.show("log:b:0", 9_000)
        assertEquals(false, guard.tap(9_399))
        assertEquals(true, guard.tap(9_400))
    }

    @Test fun showingTheSameActionAgainHoldsNothingBack() {
        val guard = ActionGuard("log:a:0")
        guard.show("log:a:0", 100)
        assertEquals(true, guard.tap(100))
    }
}
