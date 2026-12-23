package com.repknot.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Sync state follows ADR 001: status, local/pushed/base revisions and the conflict snapshot. */
@Entity(tableName = "sessions")
data class SessionRow(
    @PrimaryKey val id: String,
    val performedOn: String,
    val title: String,
    val notes: String?,
    val status: String,
    val localRevision: Long,
    val pushedLocalRevision: Long,
    val baseRevision: Long?,
    val sharedLocalRevision: Long?,
    val number: Long?,
    val serverSnapshot: String?,
    val programId: String? = null,
    val programWorkoutKey: String? = null,
    /** Intentionally light / modified day: excluded from progress statuses (task 019). */
    @ColumnInfo(defaultValue = "0") val light: Boolean = false,
    /** Epoch millis when Start was tapped / Finish first tapped (task 027); null for older sessions. */
    val startedAt: Long? = null,
    val finishedAt: Long? = null,
    /** Upload was tapped, or the session came from / reached the server (task 028). Only marked sessions sync. */
    @ColumnInfo(defaultValue = "0") val uploadRequested: Boolean = false,
    /** Server `source` (`android`, `import`, …); null until downloaded. Display only (Airtable imports hide notes). */
    val source: String? = null,
)

/** One exercise in a session, with the prescription snapshot it was started from (ADR 002). */
@Entity(tableName = "session_exercises")
data class SessionExerciseRow(
    @PrimaryKey val id: String,
    val sessionId: String,
    val position: Int,
    val exerciseId: String,
    val exerciseName: String,
    val plannedSets: Int? = null,
    val plannedRepMin: Int? = null,
    val plannedRepMax: Int? = null,
    val plannedRirMin: Int? = null,
    val plannedRirMax: Int? = null,
    val plannedLoad: Double? = null,
    val plannedUnit: String? = null,
    val substitutedFor: String? = null,
    val notes: String? = null,
)

/** Units are stored as the server's lowercase strings (`kg|lb|plates|bodyweight`). */
@Entity(tableName = "logged_sets")
data class SetRow(
    @PrimaryKey val id: String,
    val sessionId: String,
    val sessionExerciseId: String,
    val position: Int,
    val load: Double?,
    val unit: String?,
    val reps: Double?,
    val durationS: Int? = null,
    val rir: Int? = null,
    val notes: String? = null,
    /** Epoch millis when the set was first saved; edits keep it (task 027). */
    val loggedAt: Long? = null,
    /** Effective timer after this set, including extra seconds; not measured rest. */
    val restTargetS: Int? = null,
    val restExtraS: Int? = null,
)

data class SessionSnapshot(val row: SessionRow, val exercises: List<SessionExerciseRow>, val sets: List<SetRow>)

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions WHERE id = :id")
    fun observe(id: String): Flow<SessionRow?>
    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun get(id: String): SessionRow?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(row: SessionRow)
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(row: SessionRow): Long
    @Query("SELECT * FROM sessions WHERE status = 'finished' AND localRevision > pushedLocalRevision AND uploadRequested = 1")
    suspend fun pending(): List<SessionRow>
    @Query("SELECT * FROM session_exercises WHERE sessionId = :id ORDER BY position, id")
    suspend fun exercises(id: String): List<SessionExerciseRow>
    @Query("SELECT * FROM session_exercises WHERE sessionId = :id ORDER BY position, id")
    fun observeExercises(id: String): Flow<List<SessionExerciseRow>>
    @Query("SELECT * FROM logged_sets WHERE sessionId = :id ORDER BY position, id")
    suspend fun sets(id: String): List<SetRow>
    @Query("SELECT * FROM logged_sets WHERE sessionId = :id ORDER BY position, id")
    fun observeSets(id: String): Flow<List<SetRow>>
    @Query("SELECT * FROM logged_sets WHERE id = :id")
    suspend fun getSet(id: String): SetRow?
    @Query("SELECT * FROM session_exercises WHERE id = :id")
    suspend fun getExercise(id: String): SessionExerciseRow?
    @Query("DELETE FROM logged_sets WHERE sessionExerciseId = :id")
    suspend fun deleteExerciseSets(id: String)
    @Query("DELETE FROM session_exercises WHERE id = :id")
    suspend fun deleteExerciseRow(id: String)

    fun observeSession(id: String): Flow<SessionSnapshot?> =
        combine(observe(id), observeExercises(id), observeSets(id)) { row, exercises, sets ->
            row?.let { SessionSnapshot(it, exercises, sets) }
        }

    @Transaction
    suspend fun addExercise(row: SessionExerciseRow) {
        insertExercise(row, Int.MAX_VALUE)
    }
    @Transaction
    suspend fun insertExercise(row: SessionExerciseRow, index: Int) {
        if (get(row.sessionId)?.status != "in_progress" || getExercise(row.id) != null) return
        val rows = exercises(row.sessionId)
        putExercises(insertAt(rows, row, index))
        bump(row.sessionId)
    }
    @Transaction
    suspend fun removeExercise(id: String) {
        val row = getExercise(id) ?: return
        if (get(row.sessionId)?.status != "in_progress") return
        val rows = exercises(row.sessionId)
        deleteExerciseSets(id)
        deleteExerciseRow(id)
        putExercises(remove(rows, id))
        bump(row.sessionId)
    }
    @Transaction
    suspend fun moveExercise(id: String, delta: Int) {
        if (delta != -1 && delta != 1) return
        val row = getExercise(id) ?: return
        moveExerciseTo(id, row.position + delta)
    }
    @Transaction
    suspend fun moveExerciseTo(id: String, toIndex: Int) {
        val row = getExercise(id) ?: return
        if (get(row.sessionId)?.status != "in_progress") return
        val rows = exercises(row.sessionId)
        val updated = moveTo(rows, id, toIndex)
        if (updated == rows) return
        putExercises(updated)
        bump(row.sessionId)
    }
    @Transaction
    suspend fun substituteExercise(id: String, exerciseId: String, exerciseName: String) {
        val row = getExercise(id) ?: return
        if (get(row.sessionId)?.status != "in_progress") return
        // Logged sets belong to the exercise they were done on; the UI hides Replace then, but a stale tap must not move them.
        if (sets(row.sessionId).any { it.sessionExerciseId == id }) return
        val rows = exercises(row.sessionId)
        val updated = replace(rows, id, exerciseId, exerciseName)
        if (updated == rows) return
        putExercises(updated)
        bump(row.sessionId)
    }
    @Transaction
    suspend fun saveExerciseNotes(id: String, notes: String?) {
        val row = getExercise(id) ?: return
        putExercises(listOf(row.copy(notes = notes)))
        bump(row.sessionId)
    }
    @Query("SELECT * FROM sessions")
    suspend fun allSessions(): List<SessionRow>
    /** Emits whenever any session row changes (refresh, finish, edits); used as a reload trigger. */
    @Query("SELECT * FROM sessions")
    fun observeAllSessions(): Flow<List<SessionRow>>
    @Query("SELECT * FROM session_exercises")
    suspend fun allExercises(): List<SessionExerciseRow>
    @Query("SELECT * FROM session_exercises")
    fun observeAllExercises(): Flow<List<SessionExerciseRow>>
    @Query("SELECT * FROM logged_sets")
    suspend fun allSets(): List<SetRow>
    @Query("SELECT * FROM logged_sets")
    fun observeAllSets(): Flow<List<SetRow>>

    /** Read the archive as one consistent snapshot, without changing any records. */
    @Transaction
    suspend fun allSnapshots(): List<SessionSnapshot> {
        val rows = allSessions()
        val exercises = allExercises().groupBy { it.sessionId }
        val sets = allSets().groupBy { it.sessionId }
        return rows.map { SessionSnapshot(it, exercises[it.id].orEmpty(), sets[it.id].orEmpty()) }
    }

    /** The first finish records the time; Retry upload finishes again and keeps it. */
    @Query("UPDATE sessions SET status = 'finished', finishedAt = COALESCE(finishedAt, :now) WHERE id = :id AND status NOT IN ('conflict', 'conflict_deleted')")
    suspend fun finishAt(id: String, now: Long)
    suspend fun finish(id: String) = finishAt(id, System.currentTimeMillis())
    /**
     * Reopens a finished workout that was never uploaded (e.g. Finish tapped by accident), so
     * it can be continued or discarded. Clears the finish time and the upload mark; returns whether it reopened.
     */
    @Query("UPDATE sessions SET status = 'in_progress', finishedAt = NULL, uploadRequested = 0 WHERE id = :id AND status = 'finished' AND number IS NULL AND baseRevision IS NULL")
    suspend fun resume(id: String): Int
    /** Every local edit bumps the local revision; an uploaded session becomes pending again. */
    /**
     * Finish means finish (task 095): one write marks the workout finished and for upload, so a
     * process death cannot leave it finished but never uploaded. Conflicts stay untouched.
     */
    @Query("UPDATE sessions SET status = 'finished', finishedAt = COALESCE(finishedAt, :now), uploadRequested = 1 WHERE id = :id AND status NOT IN ('conflict', 'conflict_deleted')")
    suspend fun finishAndRequestUpload(id: String, now: Long): Int
    /** Marks a finished workout for upload (the explicit Upload tap); returns whether it was marked. */
    @Query("UPDATE sessions SET uploadRequested = 1 WHERE id = :id AND status = 'finished'")
    suspend fun requestUpload(id: String): Int
    @Query("UPDATE sessions SET localRevision = localRevision + 1, status = CASE WHEN status = 'pushed' THEN 'finished' ELSE status END WHERE id = :id")
    suspend fun bump(id: String)
    @Query("UPDATE sessions SET notes = :notes WHERE id = :id")
    suspend fun setSessionNotes(id: String, notes: String?)
    @Transaction
    suspend fun saveSessionNotes(id: String, notes: String?) {
        setSessionNotes(id, notes)
        bump(id)
    }
    @Query("UPDATE sessions SET light = :light WHERE id = :id")
    suspend fun setLightRow(id: String, light: Boolean)
    @Transaction
    suspend fun setLight(id: String, light: Boolean) {
        setLightRow(id, light)
        bump(id)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putExercises(rows: List<SessionExerciseRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putSets(rows: List<SetRow>)
    @Query("DELETE FROM logged_sets WHERE id = :id")
    suspend fun deleteSetRow(id: String)
    @Query("DELETE FROM logged_sets WHERE sessionId = :id")
    suspend fun deleteSets(id: String)
    @Query("DELETE FROM session_exercises WHERE sessionId = :id")
    suspend fun deleteExercises(id: String)

    /** Starts a session from a prescription snapshot; an existing session is left untouched. */
    @Transaction
    suspend fun start(row: SessionRow, exercises: List<SessionExerciseRow>): Boolean {
        if (insertIfAbsent(row) == -1L) return false
        putExercises(exercises)
        return true
    }
    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteSessionRow(id: String)
    /**
     * Abandons a workout that never left the phone: in progress or finished, no server number or
     * base revision, and Upload not tapped. Returns whether it was discarded.
     */
    @Transaction
    suspend fun discard(id: String): Boolean {
        val row = get(id) ?: return false
        if (row.status !in setOf("in_progress", "finished") || row.uploadRequested || row.number != null || row.baseRevision != null) return false
        deleteSets(id)
        deleteExercises(id)
        deleteSessionRow(id)
        return true
    }
    /**
     * Deletes a finished workout whose latest changes never reached the server, even though
     * Upload was requested. Only for a workout the server refused (SessionSync.discardRefused).
     */
    @Transaction
    suspend fun discardUnuploaded(id: String): Boolean {
        val row = get(id) ?: return false
        if (row.status != "finished" || row.localRevision <= row.pushedLocalRevision) return false
        deleteSets(id)
        deleteExercises(id)
        deleteSessionRow(id)
        return true
    }
    /** Values and the new revision are written in one transaction. */
    @Transaction
    suspend fun saveSet(set: SetRow) {
        putSets(listOf(set))
        bump(set.sessionId)
    }
    /** A queued timer tap must not overwrite another set or a finished workout. */
    @Transaction
    suspend fun recordRest(sessionId: String, setId: String, loggedAt: Long, targetS: Int, extraS: Int) {
        if (targetS !in 1..900 || extraS !in listOf(0, 30) || targetS <= extraS) return
        if (get(sessionId)?.status != "in_progress") return
        val latest = sets(sessionId).singleOrNull { (it.loggedAt ?: Long.MIN_VALUE) >= loggedAt } ?: return
        if (latest.id != setId || latest.loggedAt != loggedAt) return
        if (latest.restTargetS == targetS && latest.restExtraS == extraS) return
        putSets(listOf(latest.copy(restTargetS = targetS, restExtraS = extraS)))
        bump(sessionId)
    }
    @Transaction
    suspend fun deleteSet(id: String) {
        val set = getSet(id) ?: return
        deleteSetRow(id)
        bump(set.sessionId)
    }

    @Query("UPDATE sessions SET sharedLocalRevision = localRevision WHERE id = :id")
    suspend fun shared(id: String)
    @Query("UPDATE sessions SET pushedLocalRevision = MAX(pushedLocalRevision, :revision), baseRevision = :serverRevision, number = :number, uploadRequested = 1, status = CASE WHEN localRevision > :revision THEN 'finished' ELSE 'pushed' END WHERE id = :id")
    suspend fun acknowledge(id: String, revision: Long, serverRevision: Long, number: Long)
    @Query("UPDATE sessions SET status = 'conflict', serverSnapshot = :snapshot WHERE id = :id")
    suspend fun conflict(id: String, snapshot: String)
    @Query("UPDATE sessions SET status = 'conflict_deleted', serverSnapshot = NULL WHERE id = :id")
    suspend fun deletedConflict(id: String)
    @Query("UPDATE sessions SET status = 'finished', baseRevision = NULL, localRevision = localRevision + 1, serverSnapshot = NULL WHERE id = :id AND status = 'conflict_deleted'")
    suspend fun recreateDeleted(id: String)
    @Query("DELETE FROM sessions WHERE id = :id AND status = 'conflict_deleted'")
    suspend fun deleteConflictRow(id: String)
    @Transaction
    suspend fun takeDeleted(id: String) {
        if (get(id)?.status != "conflict_deleted") return
        deleteSets(id)
        deleteExercises(id)
        deleteConflictRow(id)
    }
    @Query("UPDATE sessions SET status = 'finished', baseRevision = :revision, localRevision = MAX(localRevision, :clientRevision) + 1, serverSnapshot = NULL WHERE id = :id")
    suspend fun keepMine(id: String, revision: Long, clientRevision: Long)
    /**
     * The owner's **Keep mine**: the phone's copy goes on top of the server's revision, or recreates
     * a deleted one, and is marked for upload. Does nothing unless the row is still in conflict (a
     * double tap, or a sync that settled it first); returns whether it applied.
     */
    @Transaction
    suspend fun resolveKeepMine(id: String): Boolean {
        val row = get(id) ?: return false
        when (row.status) {
            "conflict" -> {
                val remote = codec.decodeFromString<ServerSession>(requireNotNull(row.serverSnapshot))
                keepMine(id, remote.revision, remote.clientRevision ?: 0)
            }
            "conflict_deleted" -> recreateDeleted(id)
            else -> return false
        }
        requestUpload(id)
        return true
    }
    /** The owner's **Take theirs**, under the same condition as [resolveKeepMine]. */
    @Transaction
    suspend fun resolveTakeTheirs(id: String): Boolean {
        val row = get(id) ?: return false
        when (row.status) {
            "conflict" -> adopt(codec.decodeFromString<ServerSession>(requireNotNull(row.serverSnapshot)), row.localRevision)
            "conflict_deleted" -> takeDeleted(id)
            else -> return false
        }
        return true
    }
    @Query("SELECT id FROM sessions WHERE status = 'pushed'")
    suspend fun cachedIds(): List<String>
    @Query("DELETE FROM sessions WHERE id = :id AND status = 'pushed'")
    suspend fun deleteCached(id: String)

    @Transaction
    suspend fun snapshot(id: String): SessionSnapshot? {
        val row = get(id) ?: return null
        return SessionSnapshot(row, exercises(id), sets(id))
    }

    @Transaction
    suspend fun shareSnapshot(id: String): SessionSnapshot? {
        val result = snapshot(id) ?: return null
        shared(id)
        return result
    }

    /** All sessions as domain history for today's workout and prefill. */
    @Transaction
    suspend fun history(): List<com.repknot.domain.PastSession> = pastSessions(allSessions(), allExercises(), allSets())

    @Transaction
    suspend fun handleConflict(remote: ServerSession) {
        val local = get(remote.id) ?: return
        if (local.baseRevision == null && local.sharedLocalRevision != null && local.localRevision == local.sharedLocalRevision)
            adopt(remote, local.localRevision)
        else conflict(local.id, remote.json())
    }

    @Transaction
    suspend fun replaceCache(snapshots: List<ServerSession>) {
        // Run only after the full response has been decoded. Never remove a draft.
        val remoteIds = snapshots.map { it.id }.toSet()
        cachedIds().filter { it !in remoteIds }.forEach { id ->
            deleteSets(id)
            deleteExercises(id)
            deleteCached(id)
        }
        snapshots.forEach { remote ->
            val local = get(remote.id)
            when {
                local == null -> adopt(remote, remote.clientRevision ?: 0)
                local.status == "pushed" -> adopt(remote, maxOf(local.localRevision, remote.clientRevision ?: 0))
                // A requested upload that was never acknowledged may be this very copy, saved with its reply
                // lost; only push_session can tell (it answers replay or conflict), so leave it pending.
                local.status == "finished" && local.uploadRequested -> {}
                local.status != "in_progress" && local.localRevision > local.pushedLocalRevision && local.baseRevision == null -> handleConflict(remote)
            }
        }
    }

    @Transaction
    suspend fun adopt(remote: ServerSession, revision: Long) {
        deleteSets(remote.id)
        deleteExercises(remote.id)
        val acknowledged = maxOf(revision, remote.clientRevision ?: 0)
        put(SessionRow(remote.id, remote.performedOn, remote.title ?: "Workout", remote.notes,
            "pushed", acknowledged, acknowledged, remote.revision, null, remote.number, null,
            remote.programId, remote.programWorkoutKey, remote.light, remote.startedAt.toMillis(), remote.finishedAt.toMillis(),
            uploadRequested = true, source = remote.source))
        putExercises(remote.exerciseRows())
        putSets(remote.setRows())
    }
}
