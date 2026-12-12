package com.repknot.app

import com.repknot.data.SessionExerciseRow
import com.repknot.domain.TimePlan

/** Each selection starts with the original rows. A manual edit creates a fresh
 * draft without options so a subsequent tap cannot overwrite the user's work. */
internal data class PreviewDraft(
    val programId: String,
    val workoutKey: String,
    val original: List<SessionExerciseRow>,
    val plans: Map<Int, TimePlan> = emptyMap(),
    val selected: Int? = null,
) {
    val plan = selected?.let { plans.getValue(it) }
    val rows = if (plan == null) original else original.mapIndexedNotNull { i, row ->
        plan.counts[i].takeIf { it > 0 }?.let { row.copy(plannedSets = it) }
    }.mapIndexed { i, row -> row.copy(position = i) }

    fun matches(activeProgramId: String?, key: String) = programId == activeProgramId && workoutKey == key

    fun edited(rows: List<SessionExerciseRow>) = PreviewDraft(programId, workoutKey, rows)

    fun select(limit: Int?) = if (limit == null || limit in plans) copy(selected = limit) else this
}

/** Late estimates belong to exactly one draft, even if another has identical rows. */
internal fun PreviewDraft?.withEstimates(request: PreviewDraft, plans: Map<Int, TimePlan>): PreviewDraft? {
    if (this !== request) return this
    val rows = request.original
    val accepted = buildMap {
        for ((limit, plan) in plans) {
            if (limit !in setOf(20, 30, 45) || plan.minutes !in 1..limit) continue
            val counts = plan.counts.toList()
            if (rows.isEmpty() || counts.size != rows.size) continue
            if (rows.indices.all { i ->
                val sets = rows[i].plannedSets ?: return@all false
                val minimum = if (i == 0) minOf(2, sets) else 0
                sets > 0 && counts[i] in minimum..sets
            }) put(limit, plan.copy(counts = counts))
        }
    }
    return request.copy(plans = accepted, selected = request.selected?.takeIf { it in accepted })
}
