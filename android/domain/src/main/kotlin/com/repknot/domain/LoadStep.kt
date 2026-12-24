package com.repknot.domain

import kotlin.math.abs
import kotlin.math.roundToLong

/** Distinct loads recorded for an exercise in one unit, lightest first. */
fun knownLoads(exerciseId: String, unit: LoadUnit, history: List<PastSession>): List<Double> =
    history.flatMap { it.exercises }.filter { it.exerciseId == exerciseId }.flatMap { it.sets }
        .filter { it.unit == unit }.mapNotNull { it.load }.distinct().sorted()

/**
 * The weight [steps] (signed) away from [from]. Plates move one by one. Other weights walk through
 * [known], since a gym only has certain ones; outside them there is no reference, so 0.5 kg (1 lb),
 * stopping at the heaviest or lightest on the way back in.
 */
fun stepLoad(from: Double, steps: Int, known: Collection<Double>, unit: LoadUnit): Double =
    (1..abs(steps)).fold(from) { load, _ -> oneLoadStep(load, steps > 0, known, unit) }

private fun oneLoadStep(from: Double, up: Boolean, known: Collection<Double>, unit: LoadUnit): Double {
    val step = when (unit) { LoadUnit.PLATES, LoadUnit.LB -> 1.0; else -> 0.5 }
    // Only computed steps are rounded: a rounded known weight would no longer match itself.
    val plain = ((if (up) from + step else from - step).coerceAtLeast(0.0) * 100).roundToLong() / 100.0
    val lightest = known.minOrNull()
    val heaviest = known.maxOrNull()
    return when {
        unit == LoadUnit.PLATES || lightest == null || heaviest == null -> plain
        up && from < lightest -> minOf(plain, lightest)
        up && from >= heaviest -> plain
        up -> known.filter { it > from }.min()
        from > heaviest -> maxOf(plain, heaviest)
        from <= lightest -> plain
        else -> known.filter { it < from }.max()
    }
}
