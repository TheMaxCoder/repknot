package com.repknot.data

import com.repknot.domain.ExerciseFinding
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.from
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** One synthetic ticket per disposable installation. Never derive registration from an inbox row. */
class LabCoach(
    private val cloud: CloudAccount,
    private val dao: SessionDao,
    private val file: File,
    private val boundOwner: () -> String?,
) {
    private val finding = MutableStateFlow<ExerciseFinding?>(null)
    val visible = finding.asStateFlow()
    private val refresh = MutableStateFlow(0L)
    private val ticket = "20000000-0000-4000-a000-000000000001"
    private val workout = "10000000-0000-4000-a000-000000000002"

    suspend fun startDemo() {
        check(boundOwner() == null)
        cloud.requireClient().auth.signUpWith(Email) {
            email = "${UUID.randomUUID()}@example.invalid"
            password = UUID.randomUUID().toString()
        }
    }

    fun requestRefresh() { refresh.value++ }

    private fun revoke() {
        finding.value = null
        CoachReceiver(file) { null }.revokeAll()
    }

    suspend fun signOut() {
        revoke()
        cloud.signOut()
    }

    fun observe(scope: CoroutineScope) {
        scope.launch {
            cloud.state.collectLatest { state ->
                finding.value = null
                if (state !is CloudState.SignedIn) {
                    if (state is CloudState.SignedOut) {
                        // A damaged file must not crash logging or allow a later cache read.
                        try { revoke() } catch (_: Exception) { throw CancellationException("Receiver storage unavailable") }
                    }
                    return@collectLatest
                }
                combine(dao.observeAllSessions(), dao.observeAllExercises(), dao.observeAllSets(), refresh) {
                    _, _, _, _ -> Unit
                }.collectLatest {
                    finding.value = null
                    try {
                        load(state.userId, dismiss = false)
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        finding.value = null
                    }
                }
            }
        }
    }

    suspend fun dismiss() {
        val owner = (cloud.state.first() as? CloudState.SignedIn)?.userId ?: return
        load(owner, dismiss = true)
    }

    private suspend fun load(owner: String, dismiss: Boolean) {
        val day = LocalDate.now(ZoneOffset.UTC)
        val start = day.atStartOfDay(ZoneOffset.UTC).toEpochSecond()
        var snapshot = coachSnapshot(dao.allSnapshots(), day)
        var signedIn = (cloud.state.first() as? CloudState.SignedIn)?.userId
        val receiver = CoachReceiver(file) { request ->
            snapshot.access(request, signedIn, boundOwner(), true, Instant.now().epochSecond)
        }
        receiver.reconcile()
        val request = CoachRequest(1, owner, workout, snapshot.revision ?: return, ticket, start, start + 86400)
        if (dismiss) {
            receiver.dismiss(request)
            finding.value = null
            return
        }
        receiver.register(request)
        finding.value = receiver.visible(request)
        // Avoid waiting on the network to remove an expired observation.
        kotlinx.coroutines.coroutineScope {
            launch {
                delay((request.expires * 1000 - System.currentTimeMillis()).coerceAtLeast(0))
                finding.value = null
                receiver.reconcile()
            }
            receiver.refresh(request) {
                val row = try {
                    cloud.requireClient().from("coach_inbox").select {
                        filter { eq("request_id", ticket) }
                    }.decodeList<CoachInboxRow>().singleOrNull()
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    null // An unavailable optional mailbox does not withdraw an offline result.
                }
                snapshot = coachSnapshot(dao.allSnapshots(), day)
                signedIn = (cloud.state.first() as? CloudState.SignedIn)?.userId
                row
            }
            finding.value = receiver.visible(request)
        }
    }
}
