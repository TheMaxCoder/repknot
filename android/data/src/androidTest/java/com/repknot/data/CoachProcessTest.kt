package com.repknot.data

import androidx.test.platform.app.InstrumentationRegistry
import com.repknot.domain.LoadUnit
import com.repknot.domain.PastExercise
import com.repknot.domain.PastSession
import com.repknot.domain.PastSet
import com.repknot.domain.ReviewSession
import com.repknot.domain.ReviewSignal
import com.repknot.domain.weeklyReview
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class CoachProcessTest {
    private val day = LocalDate.of(2025, 3, 9)
    private fun session(id: String, ago: Long, reps: Double): ReviewSession {
        val time = day.minusDays(ago).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val set = PastSet(0, 23.0, LoadUnit.KG, reps, null, null)
        return ReviewSession(PastSession(id, null, null, time, listOf(PastExercise(0, "row", listOf(set)))))
    }

    private val review = weeklyReview(listOf(session("prior", 5, 4.0), session("latest", 0, 6.0)), day)
    private val request = CoachRequest(1, "owner", "latest", "revision", "ticket", 100, 200)
    private val pending = request.copy(requestId = "pending")
    private val expiring = request.copy(requestId = "short", expires = 130)
    private val focus = CoachEvidence("row", "KG", "UP", listOf("prior", "latest"))
    private fun reply(target: CoachRequest) = CoachInboxRow(target.requestId, target, false,
        Json.encodeToString(CoachProposal(target, focus)))

    /** Run phases separately for process recovery, or together in the regular connected suite. */
    @Test fun recover() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val phase = InstrumentationRegistry.getArguments().getString("coachPhase")
        val file = context.noBackupFilesDir.resolve(if (phase == null) "coach-suite.json" else "coach-phased.json")
        val phases = listOf("seed", "dismiss", "signout", "retry")
        require(phase == null || phase in phases)
        for (step in phases.filter { phase == null || it == phase }) {
            val receiver = CoachReceiver(file) { CoachAccess(it, review, if (step == "seed") 110 else 140) }
            when (step) {
                "seed" -> {
                    if (file.exists()) check(file.delete())
                    assertTrue(receiver.register(pending))
                    for (target in listOf(request, expiring)) {
                        assertTrue(receiver.register(target))
                        assertEquals(Receipt.RECEIVED, receiver.refresh(target) { reply(it) }?.receipt)
                    }
                }
                "dismiss" -> {
                    receiver.reconcile()
                    assertNull(receiver.visible(expiring))
                    val rollback = CoachReceiver(file) { CoachAccess(it, review, 110) }
                    assertEquals(Receipt.REVOKED, rollback.receive(expiring, null)?.receipt)
                    assertEquals(ReviewSignal.UP, receiver.visible(request)?.signal)
                    assertEquals(Receipt.DISMISSED, receiver.dismiss(request)?.receipt)
                }
                "signout" -> {
                    assertEquals(Receipt.DISMISSED, receiver.receive(request, reply(request).frame)?.receipt)
                    assertNull(receiver.visible(request))
                    assertFalse(receiver.register(pending))
                    receiver.revokeAll()
                }
                "retry" -> {
                    for (target in listOf(request, pending)) {
                        assertEquals(Receipt.REVOKED, receiver.receive(target, reply(target).frame)?.receipt)
                        assertNull(receiver.visible(target))
                        assertNull(receiver.refresh(target) { error("revoked request was fetched") })
                    }
                    check(file.delete())
                }
            }
        }
    }
}
