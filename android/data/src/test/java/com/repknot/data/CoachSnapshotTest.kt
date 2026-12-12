package com.repknot.data

import com.repknot.domain.ReviewGap
import com.repknot.domain.ReviewSignal
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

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

    @Test fun isolatedDatabaseFrameResolvesOnlyBeforeCorrectionOrWithdrawal() {
        val frame = requireNotNull(javaClass.getResourceAsStream("/coach-db-v1.json")).bufferedReader().use { it.readLine() }
        val owner = "00000000-0000-4000-a000-000000000001"
        val first = "10000000-0000-4000-a000-000000000001"
        val last = "10000000-0000-4000-a000-000000000002"
        val bound = request.copy(account = owner, workout = last, requestId = "20000000-0000-4000-a000-000000000001",
            revision = "07832315123efc4c736db9f37672e05ea97283963d85ed07a5bf08d9ec4d25e3")
        // Initial insert plus one exercise and one set produce server revision 3.
        val archive = listOf(snapshot(first, 5, 3, 4.0), snapshot(last, 0, 3, 6.0)).map { entry ->
            entry.copy(exercises = entry.exercises.map { it.copy(exerciseId = "30000000-0000-4000-a000-000000000001") })
        }
        val access = requireNotNull(coachSnapshot(archive, day).access(bound, owner, owner, true, 110))
        val received = requireNotNull(CoachSlot.pending(access)).receive(access, frame)
        assertEquals(ReviewSignal.UP, received.visible(access)?.signal)
        assertNull(received.withdraw(bound).receive(access, frame).visible(access))
        val edited = archive.last().let { it.copy(row = it.row.copy(baseRevision = 4)) }
        val stale = coachSnapshot(listOf(archive.first(), edited), day).access(bound, owner, owner, true, 111)
        assertNull(received.visible(stale))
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
