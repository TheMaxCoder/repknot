package com.repknot.data

import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject

@Serializable
private data class PushParams(val payload: PushPayload, @SerialName("local_revision") val localRevision: Long,
    @SerialName("base_revision") val baseRevision: Long?)
/** What a running [SessionSync.refreshAndPush] is doing, in order; shown while Upload runs. */
enum class SyncStep { ACCOUNT, REFERENCE, HISTORY, CHECK_INS, WORKOUTS }

@Serializable
private data class PushResult(val status: String, val session: ServerSession? = null)

class SessionSync(
    private val cloud: CloudAccount, private val dao: SessionDao, private val reference: ReferenceDao,
    private val checkIns: CheckInDao? = null,
    private val coachNotes: CoachNoteDao? = null,
    private val checkOwner: (String) -> Boolean = { true },
) {
    private val mutex = Mutex()
    private val checkInUploads = checkIns?.let(::CheckInUploads)
    private val mutableStep = MutableStateFlow<SyncStep?>(null)
    /** The running sync's current step; null when no sync runs. */
    val step: StateFlow<SyncStep?> = mutableStep.asStateFlow()
    private val mutableRefused = MutableStateFlow<Set<String>>(emptySet())
    /**
     * Finished workouts the server refused on their last push (a 4xx other than auth, timeout or
     * rate limit), so retrying cannot help; the owner may discard the phone's copy (task 100).
     * Kept in memory: after a restart the next push refuses again and lists it again.
     */
    val refused: StateFlow<Set<String>> = mutableRefused.asStateFlow()

    private val mutableFailure = MutableStateFlow<UploadFailure?>(null)
    /**
     * Why workouts did not upload on the last attempt, whoever started it (task 103); null once an
     * attempt pushes every one. A cancelled sync, or one where only check-ins or coach notes
     * failed, says nothing about workouts.
     */
    val failure: StateFlow<UploadFailure?> = mutableFailure.asStateFlow()

    suspend fun refreshAndPush() = mutex.withLock {
        var reachedWorkouts = false
        try { refreshAndPushLocked { reachedWorkouts = true } }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            if (!reachedWorkouts) mutableFailure.value = lastFailure(false, uploadFailure(e))
            throw e
        }
        finally { mutableStep.value = null }
    }

    private suspend fun refreshAndPushLocked(reachedWorkouts: () -> Unit) {
        mutableStep.value = SyncStep.ACCOUNT
        val account = cloud.state.first() as? CloudState.SignedIn ?: throw SyncAccountException("Sign in to sync")
        if (account.userId.isBlank() || !checkOwner(account.userId)) throw SyncAccountException("This device is bound to a different account")
        val client = cloud.requireClient()
        // Programs and exercises are read-only on the server: replace the cache wholesale.
        mutableStep.value = SyncStep.REFERENCE
        reference.replaceAll(fetchReference(cloud))
        mutableStep.value = SyncStep.HISTORY
        dao.refreshHistory { offset -> client.page("workout_sessions", SESSION_COLUMNS, offset) }
        mutableStep.value = SyncStep.CHECK_INS
        var firstFailure = checkInUploads?.refresh(::deleteRemote) {
            completeRows { offset -> client.page("checkins", CHECKIN_COLUMNS, offset) }
                .map { codec.decodeFromJsonElement<ServerCheckIn>(it) }
        }
        try {
            if (coachNotes != null) {
                val notes = client.from("coach_notes").select(Columns.raw(COACH_NOTE_COLUMNS)) {
                    order("published_at", Order.DESCENDING); limit(1)
                }.decodeList<ServerCoachNote>()
                coachNotes.replace(notes.firstOrNull()?.toRow())
            }
        }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { if (firstFailure == null) firstFailure = e }
        // Every phone check-in is pushed; sessions only once Upload was tapped (task 028). Check-ins carry the phone's id, so a retried upload is a no-op on the server.
        checkInUploads?.push { row ->
            client.from("checkins").upsert(row.toServer()) { onConflict = "id"; ignoreDuplicates = true }
        }?.let { if (firstFailure == null) firstFailure = it }
        mutableStep.value = SyncStep.WORKOUTS
        val pending = dao.pending()
        reachedWorkouts()
        var pushFailure: UploadFailure? = null
        for (row in pending) {
            try { push(row); mutableRefused.value = refusedAfter(mutableRefused.value, row.id, null) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                mutableRefused.value = refusedAfter(mutableRefused.value, row.id, uploadFailure(e))
                if (pushFailure == null) pushFailure = uploadFailure(e)
                if (firstFailure == null) firstFailure = e
            }
        }
        mutableFailure.value = lastFailure(true, pushFailure)
        firstFailure?.let { throw it }
    }

    /** Queues deletion of one check-in without racing its upload; returns whether it was removed locally. */
    suspend fun deleteCheckIn(id: String): Boolean = checkInUploads?.delete(id, ::deleteRemote) ?: false

    private suspend fun deleteRemote(rowId: String) {
        val user = (cloud.state.first() as? CloudState.SignedIn)?.userId
        check(!user.isNullOrBlank() && checkOwner(user)) { "Sign in with the bound account to sync deletions" }
        cloud.requireClient().from("checkins").delete { filter { eq("id", rowId); eq("user_id", user) } }
        check((cloud.state.first() as? CloudState.SignedIn)?.userId == user) { "Account changed during delete" }
    }

    private suspend fun push(row: SessionRow) {
        val snapshot = dao.snapshot(row.id) ?: return
        val current = snapshot.row
        if (current.status != "finished" || current.localRevision <= current.pushedLocalRevision) return
        val response = cloud.requireClient().postgrest.rpc("push_session", codec.encodeToJsonElement(PushParams(
            snapshot.pushPayload(), current.localRevision, current.baseRevision)).jsonObject).decodeAs<PushResult>()
        val remote = response.session
        when (response.status) {
            "applied", "replay" -> {
                requireNotNull(remote)
                dao.acknowledge(current.id, current.localRevision, remote.revision, remote.number)
            }
            "conflict" -> {
                if (remote == null) dao.deletedConflict(current.id)
                else dao.handleConflict(remote)
            }
            else -> error("Unexpected push status: ${response.status}")
        }
    }

    /**
     * Deletes the phone's copy of a workout the server refused (task 100, owner choice B). Whatever
     * the server already has stays, and the next history refresh brings it back. Returns whether
     * it was removed.
     */
    suspend fun discardRefused(id: String): Boolean = mutex.withLock {
        if (id !in mutableRefused.value || !dao.discardUnuploaded(id)) return@withLock false
        mutableRefused.value = mutableRefused.value - id
        true
    }

    /**
     * Saves the owner's conflict choice without waiting for a running sync; the caller starts the
     * upload. False if the workout was no longer in conflict.
     */
    suspend fun keepMine(id: String): Boolean = dao.resolveKeepMine(id)
    suspend fun takeTheirs(id: String): Boolean = dao.resolveTakeTheirs(id)
}

/**
 * The failure to show after a sync: the first workout push's if the workouts were reached,
 * otherwise what stopped it, which is never "refused" because no workout was sent.
 */
internal fun lastFailure(reachedWorkouts: Boolean, failure: UploadFailure?): UploadFailure? =
    if (!reachedWorkouts && failure == UploadFailure.REJECTED) UploadFailure.OTHER else failure

/** One push's effect on the refused set: a refusal adds the workout; success removes it; other failures leave it. */
internal fun refusedAfter(refused: Set<String>, id: String, failure: UploadFailure?): Set<String> = when (failure) {
    null -> refused - id
    UploadFailure.REJECTED -> refused + id
    else -> refused
}
