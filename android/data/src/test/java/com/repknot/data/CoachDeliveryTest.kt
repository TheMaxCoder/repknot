package com.repknot.data

import com.repknot.domain.LoadUnit
import com.repknot.domain.PastExercise
import com.repknot.domain.PastSession
import com.repknot.domain.PastSet
import com.repknot.domain.ReviewSession
import com.repknot.domain.weeklyReview
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class CoachDeliveryTest {
    private val request = CoachRequest(1, "owner", "latest", "snapshot", "ticket", 100, 200)
    private val day = LocalDate.of(2025, 3, 9)
    private fun session(id: String, ago: Long, reps: Double): ReviewSession {
        val time = day.minusDays(ago).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val set = PastSet(0, 23.0, LoadUnit.KG, reps, null, null)
        return ReviewSession(PastSession(id, null, null, time, listOf(PastExercise(0, "row", listOf(set)))))
    }
    private fun review(reps: Double) = weeklyReview(listOf(session("prior", 5, 4.0),
        session("latest", 0, reps)), day)
    private val access = CoachAccess(request, review(6.0), 120)
    private val focus = CoachEvidence("row", "KG", "UP", listOf("prior", "latest"))
    private fun wire(r: CoachRequest = request, f: CoachEvidence = focus) = Json.encodeToString(CoachProposal(r, f))
    private val pending = CoachSlot.pending(access)!!
    private val received = pending.receive(access, wire())
    private fun restart(slot: CoachSlot) = Json.decodeFromString<CoachSlot>(Json.encodeToString(slot))

    @Test fun disconnectRetryAndRestartShowOnlyLocalEvidence() {
        assertNull(pending.receive(access, null).ack)
        assertEquals(CoachAck(request, Receipt.RECEIVED), received.ack)
        val cached = restart(received).receive(access, null)
        assertSame(access.review.findings.single(), cached.visible(access))
        assertSame(cached, cached.receive(access, wire()))
        assertSame(cached, cached.receive(access, "{"))
        assertNull(cached.visible(access.copy(review = review(2.0))))
    }

    @Test fun exactScopeRequiredAtReceiptAndDisplay() {
        for (changed in listOf(request.copy(account = "second"), request.copy(workout = "prior"),
            request.copy(requestId = "retry"), request.copy(revision = "edited"),
            request.copy(expires = 201), request.copy(issued = 99), request.copy(version = 2))) {
            assertSame(pending, pending.receive(access, wire(changed)))
            val updated = access.copy(request = changed)
            assertNull(received.visible(updated))
            assertNull(pending.receive(updated, wire()).visible(access))
            assertSame(received, received.withdraw(changed))
        }
    }

    @Test fun rejectInvalidWindowsAndUnknownSources() {
        for (invalid in listOf(request.copy(version = 2), request.copy(workout = "unknown"),
            request.copy(account = " "), request.copy(requestId = ""), request.copy(revision = ""),
            request.copy(expires = Long.MAX_VALUE), request.copy(issued = -1)))
            assertNull(CoachSlot.pending(access.copy(request = invalid)))
        for (time in listOf(99L, 200L, 201L)) {
            val stale = access.copy(now = time)
            assertNull(CoachSlot.pending(stale))
            assertNull(received.visible(stale))
            assertNull(received.reconcile(stale).visible(access))
        }
    }

    @Test fun rejectWrongUnitReferenceOrderSignalAndDuplicates() {
        for (bad in listOf(focus.copy(unit = "LB"), focus.copy(unit = "unknown"), focus.copy(signal = "DOWN"),
            focus.copy(exercise = "other"), focus.copy(sessions = listOf("latest")),
            focus.copy(sessions = focus.sessions.reversed()), focus.copy(sessions = focus.sessions + "latest")))
            assertSame(pending, pending.receive(access, wire(f = bad)))
    }

    @Test fun malformedPartialAndApprovalMessagesLeaveRetryOpen() {
        val valid = wire()
        for (bad in listOf("", "{", valid.dropLast(1), "x".repeat(8193), valid + valid,
            valid.replaceFirst("{", "{\"approve\":true,"), valid.replace("UP", "APPLY"),
            valid.replace("\"version\":1", "\"version\":2,\"version\":1"))) {
            val slot = pending.receive(access, bad)
            assertNull(slot.ack)
            assertNotNull(slot.receive(access, valid).visible(access))
        }
    }

    @Test fun dismissalAndRevocationSurviveLateFetchAndRestart() {
        val dismissed = received.dismiss(access)
        assertEquals(Receipt.DISMISSED, dismissed.ack?.receipt)
        assertNull(received.visible(null))
        for (slot in listOf(dismissed, received.withdraw(request), pending.withdraw(request),
            received.reconcile(null), pending.receive(null, wire()))) {
            val replay = restart(slot).receive(access, wire())
            assertNull(replay.visible(access))
            assertEquals(slot.ack, replay.ack)
            assertFalse(Json.encodeToString(replay).contains("prior"))
        }
    }
}
