package com.repknot.data

import com.repknot.domain.LoadUnit
import com.repknot.domain.ReviewGap
import com.repknot.domain.ReviewSession
import com.repknot.domain.WeeklyReview
import com.repknot.domain.weeklyReview
import java.security.MessageDigest
import java.time.LocalDate
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Local feedback can include a finished, unuploaded workout. Only a fully acknowledged
 * window is comparable to laptop evidence. No rows or notes leave this projection. */
internal class CoachSnapshot(val review: WeeklyReview, val revision: String?) {
    fun access(request: CoachRequest, signedIn: String?, deviceOwner: String?, enabled: Boolean, now: Long): CoachAccess? {
        if (!enabled || signedIn != deviceOwner || signedIn != request.account || request.revision != revision) return null
        return CoachAccess(request, review, now).takeIf { it.valid() }
    }
}

private val storedUnits = LoadUnit.entries.map { it.name.lowercase() }.toSet()

/** Input must come from one SessionDao.allSnapshots transaction. The anchor is the
 * local training date. Day rollover deliberately expires the comparison. */
internal fun coachSnapshot(archive: List<SessionSnapshot>, through: LocalDate): CoachSnapshot {
    val first = through.minusDays(27)
    var synced = true
    val versions = mutableListOf<List<String>>()
    val inputs = mutableListOf<ReviewSession>()
    for (entry in archive) {
        val row = entry.row
        if (row.status == "in_progress") continue
        val date = try {
            LocalDate.parse(row.performedOn)
        } catch (_: java.time.format.DateTimeParseException) {
            synced = false
            continue
        }
        if (date !in first..through) continue
        if (row.status != "pushed" || !row.uploadRequested || row.localRevision != row.pushedLocalRevision ||
            row.baseRevision == null || row.baseRevision <= 0 || row.id.isBlank() || row.serverSnapshot != null) {
            synced = false
        } else {
            versions += listOf(row.id, row.baseRevision.toString())
        }

        val ids = entry.exercises.map { it.id }.toSet()
        val incomplete = ids.size != entry.exercises.size || entry.exercises.any { it.sessionId != row.id } ||
            entry.sets.any { it.sessionId != row.id || it.sessionExerciseId !in ids || it.unit !in storedUnits }
        val conflict = row.status !in setOf("pushed", "finished") || row.serverSnapshot != null
        val number = row.number?.takeIf { it in 1..Int.MAX_VALUE }?.toInt()
        val minutes = if (row.startedAt != null && row.startedAt >= 0 && row.finishedAt != null &&
            row.finishedAt > row.startedAt) ((row.finishedAt - row.startedAt) / 60000L)
                .takeIf { it in 1..Int.MAX_VALUE }?.toInt() else null
        // pastSessions drops missing units. Never turn the remaining sets into a full exposure.
        val session = pastSessions(listOf(row), entry.exercises, if (incomplete) emptyList() else entry.sets).single()
        inputs += ReviewSession(session, minutes, conflict, incomplete, number)
    }
    val revision = if (synced && versions.distinctBy { it.first() }.size == versions.size) {
        // Compact UTF-8 JSON array of ordered [session UUID, decimal server revision] pairs.
        val material = "weekly-v1\n$through\n" + Json.encodeToString(versions.sortedBy { it.first() })
        MessageDigest.getInstance("SHA-256").digest(material.toByteArray()).joinToString("") { "%02x".format(it) }
    } else null
    return CoachSnapshot(weeklyReview(inputs, through), revision)
}

/** On-demand local review, not an uploaded-evidence request. Include offline finishes,
 * but do not compare across disputed history or silently substitute the current day. */
fun localWorkoutReview(archive: List<SessionSnapshot>, today: LocalDate): WeeklyReview? {
    val through = archive.asSequence().map { it.row }
        // A newer disputed completion must enter the window before we check warnings.
        .filter { it.status != "in_progress" }
        .map { LocalDate.parse(it.performedOn) }
        .filter { it <= today }.maxOrNull() ?: return null
    val review = coachSnapshot(archive, through).review
    return review.takeUnless { it.warnings.any { gap -> gap.gap == ReviewGap.CONFLICT } }
}

/** Local-only completion view. Anchor even a reopened summary to its training day. */
fun completionReview(archive: List<SessionSnapshot>, row: SessionRow): WeeklyReview? {
    if (row.status !in setOf("finished", "pushed") || archive.singleOrNull { it.row.id == row.id }?.row != row) return null
    return coachSnapshot(archive, LocalDate.parse(row.performedOn)).review
}
