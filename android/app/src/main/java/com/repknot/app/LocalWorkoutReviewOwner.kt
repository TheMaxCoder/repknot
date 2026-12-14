package com.repknot.app

import android.content.Context
import com.repknot.data.CloudState
import com.repknot.data.localWorkoutReview
import com.repknot.domain.WeeklyReview
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext

internal data class LocalReviewState(val review: WeeklyReview? = null, val message: String? = null)

internal fun reviewAccess(state: CloudState, binding: String?): Boolean {
    val owner = (state as? CloudState.SignedIn)?.userId
    return !owner.isNullOrBlank() && owner == binding
}

internal class LocalWorkoutReviewOwner(
    private val accounts: Flow<CloudState>,
    private val binding: () -> String?,
    private val invalidations: () -> Flow<*>,
    private val read: suspend () -> WeeklyReview?,
) {
    suspend fun observe(update: (LocalReviewState) -> Unit) {
        try {
            accounts.collectLatest { state ->
                update(LocalReviewState())
                if (!reviewAccess(state, binding())) {
                    if (state != CloudState.Loading) update(LocalReviewState(message = "Sign in with this phone’s workout account to review."))
                    return@collectLatest
                }
                invalidations().collectLatest {
                    update(LocalReviewState())
                    val result = read()
                    update(if (result == null) LocalReviewState(message = "No completed workouts to compare, or a sync conflict needs attention.") else LocalReviewState(review = result))
                }
            }
        } catch (e: CancellationException) {
            update(LocalReviewState())
            throw e
        } catch (_: Exception) {
            update(LocalReviewState(message = "Could not read workout history. Close and try again."))
        }
    }
}

internal fun localWorkoutReviewOwner(app: RepknotApplication) = LocalWorkoutReviewOwner(
    app.cloud.state,
    { app.getSharedPreferences("sync_account", Context.MODE_PRIVATE).getString("user_id", null) },
    { app.database.invalidationTracker.createFlow("sessions", "session_exercises", "logged_sets") },
    { withContext(Dispatchers.Default) { localWorkoutReview(app.database.sessions().allSnapshots(), LocalDate.now()) } },
)
