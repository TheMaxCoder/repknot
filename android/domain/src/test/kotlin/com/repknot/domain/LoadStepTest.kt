package com.repknot.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class LoadStepTest {
    private val known = listOf(10.0, 12.0, 14.0)
    private fun step(from: Double, steps: Int, loads: List<Double> = known, unit: LoadUnit = LoadUnit.KG) =
        stepLoad(from, steps, loads, unit)

    @Test fun walksThroughWeightsUsedBefore() {
        assertEquals(12.0, step(10.0, 1), 0.0)
        assertEquals(14.0, step(10.0, 2), 0.0)
        assertEquals(10.0, step(14.0, -2), 0.0)
    }

    @Test fun typedValueBetweenKnownWeights() {
        assertEquals(12.0, step(11.25, 1), 0.0)
        assertEquals(10.0, step(11.25, -1), 0.0)
    }

    @Test fun halfKiloPastTheHeaviestAndBackTheSameWay() {
        assertEquals(14.5, step(14.0, 1), 0.0)
        assertEquals(15.0, step(14.0, 2), 0.0)
        assertEquals(14.0, step(14.5, -1), 0.0)
        assertEquals(14.0, step(15.0, -2), 0.0)
        // Coming back stops at the heaviest instead of passing it.
        assertEquals(14.0, step(14.3, -1), 0.0)
    }

    @Test fun halfKiloBelowTheLightestAndBackTheSameWay() {
        assertEquals(9.5, step(10.0, -1), 0.0)
        assertEquals(10.0, step(9.5, 1), 0.0)
        assertEquals(10.0, step(9.8, 1), 0.0)
    }

    @Test fun nothingKnownMovesByTheSmallStep() {
        assertEquals(20.5, step(20.0, 1, emptyList()), 0.0)
        assertEquals(19.5, step(20.0, -1, emptyList()), 0.0)
        assertEquals(46.0, step(45.0, 1, emptyList(), LoadUnit.LB), 0.0)
        assertEquals(44.0, step(45.0, -1, emptyList(), LoadUnit.LB), 0.0)
    }

    @Test fun neverBelowZeroAndRoundsToTwoDecimals() {
        assertEquals(0.0, step(0.0, -1, emptyList()), 0.0)
        assertEquals(0.0, step(0.3, -2), 0.0)
        assertEquals(0.83, step(0.333, 1, emptyList()), 0.0)
    }

    @Test fun aKnownWeightIsNeverRounded() {
        val known = listOf(8.0, 10.625, 12.5)
        assertEquals(10.625, step(12.5, -1, known), 0.0)
        assertEquals(8.0, step(12.5, -2, known), 0.0)
    }

    @Test fun platesMoveOneByOne() {
        assertEquals(10.0, step(9.0, 1, listOf(9.0, 12.0), LoadUnit.PLATES), 0.0)
        assertEquals(7.0, step(9.0, -2, listOf(3.0, 12.0), LoadUnit.PLATES), 0.0)
        assertEquals(0.0, step(0.0, -1, emptyList(), LoadUnit.PLATES), 0.0)
    }

    @Test fun knownWeightsAreThisExerciseInThisUnit() {
        fun set(load: Double?, unit: LoadUnit) = PastSet(0, load, unit, 8.0, null, 1)
        val history = listOf(PastSession("s", null, null, 1, listOf(
            PastExercise(0, "x", listOf(set(14.0, LoadUnit.KG), set(12.0, LoadUnit.KG), set(12.0, LoadUnit.KG), set(30.0, LoadUnit.LB), set(null, LoadUnit.KG))),
            PastExercise(1, "y", listOf(set(50.0, LoadUnit.KG))))))
        assertEquals(listOf(12.0, 14.0), knownLoads("x", LoadUnit.KG, history))
    }
}
