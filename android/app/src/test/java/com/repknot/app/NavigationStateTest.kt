package com.repknot.app

import org.junit.Assert.*
import org.junit.Test

class NavigationStateTest {
    @Test fun pagesStackUnderHomeAndBackPopsThem() {
        val exercise = NavigationState().push("weeks").push("workout:id").push("exercise:id")
        assertEquals("exercise:id", exercise.route)
        assertEquals(listOf("weeks", "workout:id"), exercise.back()!!.stack)
        assertEquals("weeks", exercise.back()!!.back()!!.route)
        assertNull(exercise.back()!!.back()!!.back()!!.route)
        assertNull(NavigationState().back())
    }

    @Test fun reminderOnColdStartKeepsHomeWhenTheWorkoutLoadsLater() {
        // Activity starts: workout still loading, the reminder opens Home, then the workout loads.
        val f = LoggerFocus().sessionLoaded(null, loading = true)
            .reminderOpened(loading = true)
            .sessionLoaded("w1", loading = false)
        assertFalse(f.focused)
        assertFalse(f.holdForReminder)
        // A workout started afterwards takes focus as usual.
        assertTrue(f.sessionLoaded("w2", loading = false).focused)
    }

    @Test fun reminderWithTheWorkoutAlreadyLoadedOrAbsent() {
        val loaded = LoggerFocus().sessionLoaded("w1", loading = false)
        assertTrue(loaded.focused)
        val warm = loaded.reminderOpened(loading = false)
        assertFalse(warm.focused)
        assertFalse(warm.holdForReminder)
        assertTrue(warm.sessionLoaded("w2", loading = false).focused)
        // No current workout: the hold ends once loading finishes without one.
        val none = LoggerFocus().reminderOpened(loading = true).sessionLoaded(null, loading = false)
        assertFalse(none.holdForReminder)
        assertTrue(none.sessionLoaded("w3", loading = false).focused)
    }

    @Test fun newWorkoutTakesFocusAndTheSameOneDoesNotRefocus() {
        val f = LoggerFocus().sessionLoaded("w1", loading = false).copy(focused = false)
        assertFalse(f.sessionLoaded("w1", loading = false).focused)
        assertTrue(f.sessionLoaded(null, loading = false).sessionLoaded("w1", loading = false).focused)
    }
}
