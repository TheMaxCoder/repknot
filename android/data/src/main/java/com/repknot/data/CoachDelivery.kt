package com.repknot.data

import com.repknot.domain.ExerciseFinding
import com.repknot.domain.WeeklyReview
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Locally reproduced from the bound account and current sources, never from a reply.
 * Revision covers the entire input snapshot, including corrections and local edits.
 * Times are UTC epoch seconds. A request is immutable and single-use. */
@Serializable
internal data class CoachRequest(
    val version: Int,
    val account: String,
    val workout: String,
    val revision: String,
    val requestId: String,
    val issued: Long,
    val expires: Long,
)

@Serializable
internal data class CoachEvidence(
    val exercise: String,
    val unit: String,
    val signal: String,
    val sessions: List<String>,
)

@Serializable
internal data class CoachProposal(val request: CoachRequest, val focus: CoachEvidence)

internal enum class Receipt { RECEIVED, DISMISSED, REVOKED }

@Serializable
internal data class CoachAck(val request: CoachRequest, val receipt: Receipt)

private const val MAX_AGE_SECONDS = 7 * 24 * 60 * 60
private const val MAX_FRAME = 8192

/** Null access means coaching disabled, signed out or device owner mismatch.
 * Rebuild on every read and after any suspended fetch. */
internal data class CoachAccess(val request: CoachRequest, val review: WeeklyReview, val now: Long) {
    fun valid(): Boolean = with(request) {
        version == 1 && listOf(account, workout, revision, requestId).all { it.isNotBlank() } &&
            issued >= 0 && now in issued until expires && expires - issued <= MAX_AGE_SECONDS &&
            review.week.singleOrNull { it.id == workout } != null
    }

    fun resolve(focus: CoachEvidence): ExerciseFinding? {
        val finding = review.findings.singleOrNull { it.exerciseId == focus.exercise } ?: return null
        val rows = finding.evidence
        if (focus.exercise.isBlank() || rows.lastOrNull()?.sessionId != request.workout ||
            rows.any { it.unit.name != focus.unit || it.sessionId.isBlank() } ||
            rows.map { it.sessionId } != focus.sessions || focus.sessions.distinct().size != rows.size ||
            finding.signal.name != focus.signal) return null
        return finding
    }
}

/** One local slot per request. Commit the returned snapshot atomically with its ack.
 * Serialize transitions against the latest slot so late fetches cannot undo dismissal.
 * Only locally computed findings can be displayed. No remote approval or edit verb. */
@Serializable
internal class CoachSlot private constructor(
    private val request: CoachRequest,
    private val focus: CoachEvidence?,
    private val receipt: Receipt?,
) {
    companion object {
        fun pending(access: CoachAccess): CoachSlot? =
            if (access.valid()) CoachSlot(access.request, null, null) else null
    }

    val ack: CoachAck? get() = receipt?.let { CoachAck(request, it) }

    private fun matches(access: CoachAccess?) = access != null && access.request == request && access.valid()

    fun visible(access: CoachAccess?): ExerciseFinding? =
        if (matches(access) && receipt == Receipt.RECEIVED && focus != null) access?.resolve(focus) else null

    /** Call on local authorization/source changes too, even without a refresh. */
    fun reconcile(access: CoachAccess?): CoachSlot =
        if (matches(access) || receipt == Receipt.REVOKED) this else CoachSlot(request, null, Receipt.REVOKED)

    fun withdraw(target: CoachRequest): CoachSlot =
        if (target == request) CoachSlot(request, null, Receipt.REVOKED) else this

    fun dismiss(access: CoachAccess): CoachSlot =
        if (visible(access) != null) CoachSlot(request, null, Receipt.DISMISSED) else reconcile(access)

    /** Null is disconnected or missing. A withdrawal is a separate authenticated event.
     * The mailbox stores compact JSON as text. Exact round-trip rejects duplicate keys,
     * alternate representations and unrecognized fields. */
    fun receive(access: CoachAccess?, frame: String?): CoachSlot {
        val current = reconcile(access)
        if (current.receipt != null || access == null || frame == null || frame.length !in 1..MAX_FRAME) return current
        val proposal = try {
            Json.decodeFromString<CoachProposal>(frame)
        } catch (_: IllegalArgumentException) {
            return current
        }
        if (proposal.request != request || Json.encodeToString(proposal) != frame ||
            access.resolve(proposal.focus) == null) return current
        return CoachSlot(request, proposal.focus, Receipt.RECEIVED)
    }
}
