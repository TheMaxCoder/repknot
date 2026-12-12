package com.repknot.domain

/** The counts align with the unedited preview, including repeated exercises. */
data class TimePlan(val counts: List<Int>, val minutes: Int, val sparse: Boolean)

/** A conservative preview estimate. Reserve setup time and a full rest allowance per set.
 * Adjacent log intervals already contain rest, so use them as a floor without adding rest twice. */
fun timePlan(
    workout: ProgramWorkout, program: Program, minutes: Int, restSeconds: Map<String, Int>,
    recentSets: Map<String, Int>, intervalsS: Map<String, List<Int>>,
): TimePlan? {
    val rows = workout.exercises.sortedBy { it.position }
    if (rows.isEmpty() || rows.any { it.sets <= 0 } || minutes !in 1..240) return null
    val rotation = program.workouts.sortedBy { it.sequencePosition }
    val index = rotation.indexOfFirst { it.key == workout.key }
    if (index < 0) return null
    val upcoming = (rotation.drop(index + 1) + rotation.take(index)).take(2)
        .flatMap { it.exercises }.map { it.exerciseId }.toSet()
    val priority = rows.indices.drop(1).sortedWith(compareBy(
        { rows[it].exerciseId in upcoming }, { recentSets[rows[it].exerciseId] ?: 0 }, { it }))
    val costs = rows.map { row ->
        val samples = intervalsS[row.exerciseId].orEmpty().sorted()
        val observed = if (samples.size >= 3) samples[samples.size / 2] else 0
        maxOf(60L + (restSeconds[row.exerciseId] ?: 120).coerceAtLeast(0), observed.toLong())
    }
    var remaining = minutes * 60L - 300
    val counts = MutableList(rows.size) { 0 }
    fun add(i: Int): Boolean {
        val cost = costs[i] + if (counts[i] == 0) 60 else 0
        if (counts[i] >= rows[i].sets || remaining < cost) return false
        remaining -= cost
        counts[i]++
        return true
    }
    // Protect the first movement. Cover the others in pairs before allocating extra sets.
    repeat(minOf(2, rows.first().sets)) { if (!add(0)) return null }
    priority.forEach { i -> repeat(minOf(2, rows[i].sets)) { add(i) } }
    val order = listOf(0) + priority
    do {
        var added = false
        for (i in order) if (add(i)) added = true
    } while (added)
    val sparse = rows.indices.any { counts[it] > 0 && intervalsS[rows[it].exerciseId].orEmpty().size < 3 }
    return TimePlan(counts, minutes - (remaining / 60).toInt(), sparse)
}
