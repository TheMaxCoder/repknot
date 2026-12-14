package com.repknot.data

import com.repknot.domain.ReviewGap
import com.repknot.domain.ReviewSignal
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CoachSnapshotTest {
    private val day = LocalDate.of(2025, 3, 9)
    private val request = CoachRequest(1, "owner", "latest",
        "e91bef64453671c9b61404c5b307f1cc4c784a47983e7cffd606b12bf54bc5ea", "ticket", 100, 200)
    private fun snapshot(id: String, ago: Long, version: Long, reps: Double): SessionSnapshot {
        val row = SessionRow(id, day.minusDays(ago).toString(), "Example", null, "pushed",
            3, 3, version, null, version, null, startedAt = 1000, finishedAt = 1810000, uploadRequested = true)
        val exercise = SessionExerciseRow("lift-$id", id, 0, "row", "Row")
        return SessionSnapshot(row, listOf(exercise), listOf(SetRow("set-$id", id, exercise.id, 0, 23.0, "kg", reps)))
    }
    private val latest = snapshot("latest", 0, 2, 6.0)
    private val prior = snapshot("prior", 5, 1, 4.0)
    private fun CoachSnapshot.current() = access(request, "owner", "owner", true, 110)

    @Test fun localReviewDatesOfflineEvidenceAndIgnoresDraftsAndFutureWork() {
        val finish = latest.copy(row = latest.row.copy(status = "finished", uploadRequested = false, baseRevision = null))
        val draft = snapshot("draft", -1, 1, 7.0).let { it.copy(row = it.row.copy(status = "in_progress")) }
        val future = snapshot("future", -60, 1, 8.0)
        assertNull(localWorkoutReview(listOf(draft, future), day.plusDays(30)))
        val review = requireNotNull(localWorkoutReview(listOf(future, draft, finish, prior), day.plusDays(30)))
        assertEquals(day, review.through)
        assertEquals(ReviewSignal.UP, review.findings.single().signal)
        assertEquals(listOf("prior", "latest"), review.findings.single().evidence.map { it.sessionId })
        val disputed = prior.copy(row = prior.row.copy(status = "conflict"))
        assertNull(localWorkoutReview(listOf(finish, disputed), day))
        assertTrue(localWorkoutReview(listOf(prior, finish.copy(sets = emptyList())), day)!!
            .findings.none { it.signal == ReviewSignal.UP })
    }

    @Test fun latestDisputeCannotLeaveAnOlderHomeComparisonVisible() {
        for (status in listOf("conflict", "conflict_deleted")) {
            val newer = snapshot("newer", -1, 1, 9.0).let { it.copy(row = it.row.copy(status = status)) }
            val archive = listOf(prior, latest, newer)
            assertNotNull(localWorkoutReview(archive, day))
            assertNull(localWorkoutReview(archive, day.plusDays(1)))
        }
    }

    @Test fun completionNeedsTheExactFinishedRowButNoUpload() {
        val row = latest.row.copy(status = "finished", uploadRequested = false, baseRevision = null)
        val archive = listOf(prior, latest.copy(row = row))
        assertEquals(ReviewSignal.UP, completionReview(archive, row)?.findings?.single()?.signal)
        assertNull(completionReview(archive, row.copy(localRevision = 5)))
        val draft = row.copy(status = "in_progress")
        assertNull(completionReview(listOf(latest.copy(row = draft)), draft))
        assertNull(completionReview(listOf(prior), row))
    }

    @Test fun laptopDigestMatchesRegardlessOfOrderAndResolvesTheSharedFrame() {
        val frame = requireNotNull(javaClass.getResourceAsStream("/coach-v1.jsonl")).bufferedReader().use {
            it.readLine()
        }
        for (input in listOf(listOf(latest, prior), listOf(prior, latest))) {
            val snapshot = coachSnapshot(input, day)
            val access = requireNotNull(snapshot.current())
            assertEquals(30, access.review.week.first { it.id == "latest" }.minutes)
            assertEquals(ReviewSignal.UP, CoachSlot.pending(access)!!.receive(access, frame).visible(access)?.signal)
            assertNull(snapshot.access(request, "owner", "other", true, 110))
            assertNull(snapshot.access(request, null, "owner", true, 110))
            assertNull(snapshot.access(request, "owner", "owner", false, 110))
        }
    }

    @Test fun sharedUploadedSessionsReproduceTheWireEvidence() {
        fun resource(name: String) = requireNotNull(javaClass.getResourceAsStream(name)).bufferedReader().use { it.readText() }
        val uploaded = codec.decodeFromString<List<ServerSession>>(resource("/coach-sessions-v1.json"))
        val archive = uploaded.map { s ->
            val row = SessionRow(s.id, s.performedOn, "Example", null, "pushed", 1, 1, s.revision,
                null, s.number, null, light = s.light, uploadRequested = true)
            SessionSnapshot(row, s.exerciseRows(), s.setRows())
        }
        val access = requireNotNull(coachSnapshot(archive, day).current())
        val frame = resource("/coach-v1.jsonl").lineSequence().first()
        val slot = requireNotNull(CoachSlot.pending(access)).receive(access, frame)
        assertEquals(ReviewSignal.UP, slot.visible(access)?.signal)
        val ids = listOf("prior", "latest")
        assertNotNull(access.resolve(CoachEvidence("hang", "BODYWEIGHT", "DOWN", ids)))
        assertNotNull(access.resolve(CoachEvidence("press", "LB", "HOLD", ids)))
        assertEquals(3, access.review.findings.size)
    }

    @get:Rule val directory = TemporaryFolder()

    private inner class Mailbox(private val fileName: String = "inbox") {
        val owner = "00000000-0000-4000-a000-000000000001"
        val first = "10000000-0000-4000-a000-000000000001"
        val last = "10000000-0000-4000-a000-000000000002"
        val bound = request.copy(account = owner, workout = last, requestId = "20000000-0000-4000-a000-000000000001",
            revision = "07832315123efc4c736db9f37672e05ea97283963d85ed07a5bf08d9ec4d25e3")
        // Initial insert plus one exercise and one set produce server revision 3.
        val archive = listOf(snapshot(first, 5, 3, 4.0), snapshot(last, 0, 3, 6.0)).map { entry ->
            entry.copy(exercises = entry.exercises.map { it.copy(exerciseId = "30000000-0000-4000-a000-000000000001") })
        }
        private val rows = requireNotNull(javaClass.getResourceAsStream("/coach-inbox-v1.json")).bufferedReader().use {
            Json.decodeFromString<List<CoachInboxRow>>(it.readText())
        }
        val pending = rows[0]
        val delivered = rows[1]
        val withdrawn = rows[2]
        var signedIn: String? = owner
        var enabled = true
        var now = 110L
        var sessions = archive
        fun open() = CoachReceiver(directory.root.resolve(fileName)) { target ->
            coachSnapshot(sessions, day).access(target, signedIn, owner, enabled, now)
        }
    }

    @Test fun isolatedDatabaseFrameResolvesOnlyBeforeCorrectionOrWithdrawal() = with(Mailbox()) {
        val frame = requireNotNull(javaClass.getResourceAsStream("/coach-db-v1.json")).bufferedReader().use { it.readLine() }
        val access = requireNotNull(coachSnapshot(archive, day).access(bound, owner, owner, true, 110))
        val received = requireNotNull(CoachSlot.pending(access)).receive(access, frame)
        assertEquals(ReviewSignal.UP, received.visible(access)?.signal)
        assertNull(received.withdraw(bound).receive(access, frame).visible(access))
        val edited = archive.last().let { it.copy(row = it.row.copy(baseRevision = 4)) }
        val stale = coachSnapshot(listOf(archive.first(), edited), day).access(bound, owner, owner, true, 111)
        assertNull(received.visible(stale))
    }

    @Test fun cancelledFetchAndOfflineRestartRetryOnlyTheRegisteredRequest() = runBlocking {
        with(Mailbox()) {
            val old = open()
            assertNull(old.refresh(bound) { error("unregistered") })
            assertTrue(old.register(bound))
            assertNull(old.refresh(bound) { pending })
            val reply = CompletableDeferred<CoachInboxRow>()
            val cancelled = async(start = CoroutineStart.UNDISPATCHED) { old.refresh(bound) { reply.await() } }
            cancelled.cancelAndJoin()
            reply.complete(delivered)
            assertNull(open().visible(bound))
            assertNull(open().refresh(bound) { throw IOException("offline") })
            assertNull(open().refresh(bound) { delivered.copy(requestId = "other") })
            assertNull(open().refresh(bound) { delivered.copy(body = bound.copy(account = "other")) })
            assertEquals(CoachAck(bound, Receipt.RECEIVED), open().refresh(bound) {
                assertEquals(bound, it)
                delivered
            })
            old.refresh(bound) { throw IOException("offline") }
            open().refresh(bound) { null }
            open().refresh(bound) { withdrawn.copy(requestId = "other") }
            assertEquals(ReviewSignal.UP, open().visible(bound)?.signal)
            assertEquals(Receipt.REVOKED, open().refresh(bound) { withdrawn }?.receipt)
            assertNull(old.refresh(bound) { error("withdrawn") })
            assertNull(open().visible(bound))
        }
    }

    @Test fun suspendedReplyCannotCrossLocalOrRemoteInvalidation() = runBlocking {
        val changes = listOf<suspend Mailbox.() -> Unit>(
            { sessions = archive.map { it.copy(row = it.row.copy(baseRevision = 4)) } },
            { signedIn = null },
            { signedIn = "other" },
            { enabled = false },
            { now = bound.expires },
            { open().revokeAll() },
            { open().refresh(bound) { withdrawn } },
            { open().refresh(bound) { delivered }; open().dismiss(bound) },
        )
        for ((index, change) in changes.withIndex()) with(Mailbox("case-$index")) {
            val old = open()
            assertTrue(old.register(bound))
            val reply = CompletableDeferred<CoachInboxRow>()
            val late = async(start = CoroutineStart.UNDISPATCHED) { old.refresh(bound) { reply.await() } }
            assertFalse(late.isCompleted)
            change()
            reply.complete(delivered)
            assertNotEquals(Receipt.RECEIVED, late.await()?.receipt)
            signedIn = owner
            enabled = true
            sessions = archive
            now = 110L
            assertNull(open().visible(bound))
            assertNull(open().refresh(bound) { error("terminal request fetched again") })
            assertFalse(open().register(bound))
        }
    }

    @Test fun changeToAnySourceOrWindowInvalidatesEarlierReply() {
        for (row in listOf(prior.row.copy(baseRevision = 2), prior.row.copy(localRevision = 4),
            prior.row.copy(uploadRequested = false), prior.row.copy(baseRevision = null),
            prior.row.copy(performedOn = "invalid"))) {
            assertNull(coachSnapshot(listOf(latest, prior.copy(row = row)), day).current())
        }
        assertNull(coachSnapshot(listOf(latest), day).current())
        assertNull(coachSnapshot(listOf(latest, prior, prior), day).current())
        assertNull(coachSnapshot(listOf(latest, prior), day.plusDays(1)).current())
        val extra = snapshot("extra", 27, 1, 1.0)
        assertNull(coachSnapshot(listOf(latest, prior, extra), day).current())
        assertNotNull(coachSnapshot(listOf(latest, prior, snapshot("old", 28, 1, 1.0)), day).current())
    }

    @Test fun localCompletionIsUsefulBeforeUploadWhileDraftIsExcluded() {
        val local = latest.copy(row = latest.row.copy(status = "finished", uploadRequested = false,
            localRevision = 4, finishedAt = null))
        val snapshot = coachSnapshot(listOf(prior, local), day)
        assertNull(snapshot.current())
        assertEquals(ReviewSignal.UP, snapshot.review.findings.single().signal)
        assertTrue(snapshot.review.warnings.any { it.gap == ReviewGap.MISSING_TIME })
        val draft = local.copy(row = local.row.copy(id = "draft", status = "in_progress"))
        assertNotNull(coachSnapshot(listOf(prior, latest, draft), day).current())
    }

    @Test fun missingAndUnknownUnitsNeverCreatePartialComparisons() {
        for (unit in listOf(null, "unknown")) {
            val bad = latest.sets.single().copy(id = "second", position = 1, unit = unit)
            val snapshot = coachSnapshot(listOf(prior, latest.copy(sets = latest.sets + bad)), day)
            assertNull(snapshot.current())
            assertTrue(snapshot.review.warnings.any { it.gap == ReviewGap.INCOMPLETE })
        }
    }

    @Test fun conflictsBlockRemoteAccessAndAreFlaggedLocally() {
        for (state in listOf("conflict", "conflict_deleted")) {
            val snapshot = coachSnapshot(listOf(latest, prior.copy(row = prior.row.copy(status = state))), day)
            assertNull(snapshot.current())
            assertTrue(snapshot.review.warnings.any { it.gap == ReviewGap.CONFLICT })
            assertEquals(ReviewSignal.INSUFFICIENT, snapshot.review.findings.single().signal)
        }
    }
}
