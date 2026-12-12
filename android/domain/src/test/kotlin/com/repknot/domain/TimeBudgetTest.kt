package com.repknot.domain

import org.junit.Assert.*
import org.junit.Test

class TimeBudgetTest {
    private fun exercise(id: String, i: Int) =
        Prescription(i, id, id, 3, 8, 12, null, null, null, LoadUnit.KG)
    private val workout = ProgramWorkout("a", "A", 3,
        listOf("open", "soon", "busy", "rare").mapIndexed { i, id -> exercise(id, i) })
    private val program = Program("p", listOf(workout,
        ProgramWorkout("b", "B", 1, listOf(exercise("soon", 0)))))
    private fun plan(minutes: Int, rest: Int = 120, intervals: List<Int> = emptyList()) =
        timePlan(workout, program, minutes, mapOf("open" to rest),
            mapOf("busy" to 5, "rare" to 1), mapOf("open" to intervals))

    @Test fun preservesOrderAndFullPlanWhenItFits() {
        assertEquals(TimePlan(listOf(3, 3, 3, 3), 45, true), plan(45))
        assertEquals(listOf(2, 0, 0, 2), plan(19)!!.counts)
        assertEquals(listOf(2, 1, 2, 2), plan(30)!!.counts)
        assertEquals(listOf(3, 3, 3, 3), workout.exercises.map { it.sets })
    }

    @Test fun respectsRestAndDeclinesWhenTheOpenerCannotFit() {
        assertNull(plan(11))
        assertNull(plan(12, 180))
        assertEquals(TimePlan(listOf(2, 0, 0, 0), 14, true), plan(14, 180))
    }

    @Test fun observedIntervalsIncludeRestAndNeedThreeSamples() {
        assertEquals(12, plan(12, intervals = listOf(300, 300))!!.minutes)
        val samples = listOf(600, 240, 120)
        assertNull(plan(13, intervals = samples))
        assertEquals(TimePlan(listOf(2, 0, 0, 0), 14, false), plan(14, intervals = samples))
        assertEquals(12, plan(12, intervals = listOf(50, 60, 90))!!.minutes)
    }

    @Test fun exhaustiveBudgetsRespectPrescriptionAndCost() {
        for (budget in 1..90) {
            val result = plan(budget) ?: continue
            assertTrue(result.counts.first() >= 2)
            assertTrue(result.counts.all { it in 0..3 })
            assertEquals(5 + result.counts.count { it > 0 } + result.counts.sum() * 3, result.minutes)
            assertTrue(result.minutes <= budget)
        }
    }
}
