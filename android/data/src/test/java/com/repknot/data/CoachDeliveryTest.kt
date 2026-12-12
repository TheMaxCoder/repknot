package com.repknot.data

import com.repknot.domain.LoadUnit
import com.repknot.domain.PastExercise
import com.repknot.domain.PastSession
import com.repknot.domain.PastSet
import com.repknot.domain.Prefill
import com.repknot.domain.Prescription
import com.repknot.domain.Program
import com.repknot.domain.ProgramWorkout
import com.repknot.domain.prefill
import com.repknot.domain.todaysWorkout
import com.repknot.domain.ReviewSession
import com.repknot.domain.weeklyReview
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CoachDeliveryTest {
    private val request = CoachRequest(1, "owner", "latest", "e91bef64453671c9b61404c5b307f1cc4c784a47983e7cffd606b12bf54bc5ea", "ticket", 100, 200)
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

    @get:Rule val directory = TemporaryFolder()
    private val cache get() = directory.root.resolve("receiver.json")
    private var now = 120L
    private var authorized = true
    private fun open() = CoachReceiver(cache) { target ->
        if (authorized) access.copy(request = target, now = now) else null
    }

    @Test fun diskReopenPreservesReceiptAndDismissalAgainstLateFetch() {
        val old = open()
        assertNull(old.receive(request, wire()))
        assertTrue(old.register(request))
        assertFalse(old.register(request.copy(revision = "replacement")))
        assertEquals(received.ack, open().receive(request, wire()))
        assertEquals(received.ack, open().receive(request, null))
        assertSame(access.review.findings.single(), open().visible(request))
        val dismissed = CoachAck(request, Receipt.DISMISSED)
        assertEquals(dismissed, open().dismiss(request))
        assertFalse(open().register(request))
        assertEquals(dismissed, old.receive(request, wire()))
        assertNull(open().visible(request))
    }

    @Test fun signOutAndDisableFenceBothPendingAndReceivedAcrossReenable() {
        val other = request.copy(requestId = "another")
        val old = open()
        assertTrue(old.register(request))
        assertTrue(old.register(other))
        old.receive(request, wire())
        open().revokeAll()
        for (target in listOf(request, other)) {
            assertEquals(CoachAck(target, Receipt.REVOKED), old.receive(target, wire(target)))
            assertNull(open().visible(target))
        }
        val fresh = request.copy(requestId = "fresh")
        assertTrue(open().register(fresh))
        authorized = false
        assertNull(old.receive(fresh, wire(fresh)))
        authorized = true
        assertEquals(Receipt.REVOKED, open().receive(fresh, wire(fresh))?.receipt)
    }

    @Test fun offlineExpiryWakesWithoutFetchAndCannotBeUndoneByClockRollback() = runBlocking {
        val later = request.copy(requestId = "later", expires = 220)
        for (target in listOf(request, later)) {
            open().register(target)
            open().receive(target, wire(target))
        }
        val waits = mutableListOf<Long>()
        open().expireOffline { millis ->
            check(waits.size < 2)
            waits.add(millis)
            now += millis / 1000
        }
        assertEquals(listOf(80000L, 20000L), waits)
        now = 120
        assertNull(open().visible(request))
        assertNull(open().visible(later))
    }

    @Test fun withdrawalAndSourceChangeAreDurableWithoutAnotherFetch() {
        val other = request.copy(requestId = "other")
        open().register(request)
        open().register(other)
        open().receive(request, wire())
        open().withdraw(other)
        assertEquals(Receipt.REVOKED, open().receive(other, wire(other))?.receipt)
        CoachReceiver(cache) { access.copy(request = it.copy(revision = "edited")) }.reconcile()
        assertNull(open().visible(request))
    }

    @Test fun failedCommitReturnsNoAckAndLeavesThePreviousDecisionIntact() {
        val failing = CoachReceiver(cache, commit = { _, _ -> throw IOException("move failed") }) { access }
        open().register(request)
        assertThrows(IOException::class.java) { failing.receive(request, wire()) }
        assertNull(open().receive(request, null))
        assertEquals(received.ack, open().receive(request, wire()))
        assertThrows(IOException::class.java) { failing.dismiss(request) }
        assertEquals(received.ack, open().receive(request, null))
        assertSame(access.review.findings.single(), open().visible(request))
        assertEquals(Receipt.DISMISSED, open().dismiss(request)?.receipt)
        assertEquals(listOf(cache), directory.root.listFiles()!!.toList())
    }

    @Test fun corruptSnapshotDoesNotResetTerminalStateToPending() {
        cache.writeText("[")
        assertThrows(IllegalArgumentException::class.java) { open().register(request) }
        assertEquals("[", cache.readText())
    }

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

    @Test fun laptopFrameAndReceiptAgreeAfterInterruptedSave() {
        val frames = requireNotNull(javaClass.getResourceAsStream("/coach-v1.jsonl"))
            .bufferedReader().use { it.readLines() }
        val saved = Json.encodeToString(pending)
        val candidate = pending.receive(access, frames.first())
        assertEquals(frames.last(), Json.encodeToString(candidate.ack))
        // Lose the candidate before the atomic commit. Only the old slot survives.
        val restored = Json.decodeFromString<CoachSlot>(saved)
        assertNull(restored.ack)
        val retry = restart(restored.receive(access, frames.first()))
        assertEquals(candidate.ack, retry.ack)
        assertSame(access.review.findings.single(), retry.visible(access))
    }

    @Test fun disablingDropsFocusAndPreservesStockRotationAndPrefill() {
        val lift = Prescription(0, "row", "Row", 1, null, null, null, null, null, LoadUnit.KG)
        val first = ProgramWorkout("first", "First", 0, listOf(lift))
        val next = ProgramWorkout("second", "Second", 1, listOf(lift))
        val program = Program("base", listOf(first, next))
        val latest = session("latest", 0, 6.0).session.copy(programId = program.id, programWorkoutKey = first.key)
        val history = listOf(latest)
        val scope = access.copy(review = weeklyReview(listOf(session("prior", 5, 4.0), ReviewSession(latest)), day))
        val result = received.visible(scope)
        assertNotNull(result)
        val disabled = restart(received.reconcile(null))
        assertNull(disabled.receive(scope, wire()).visible(scope))
        assertEquals(next, todaysWorkout(program, history))
        assertEquals(Prefill.Previous("latest", listOf(PastSet(0, 23.0, LoadUnit.KG, 6.0, null, null))),
            prefill(lift, history))
    }
}
