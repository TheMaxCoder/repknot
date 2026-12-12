package com.repknot.app

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.repknot.data.CloudState
import com.repknot.data.localWorkoutReview
import com.repknot.domain.WeeklyReview
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext

@Composable
internal fun LocalWorkoutReviewButton() {
    if (!BuildConfig.DEBUG) return
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) { Text("Review recent workouts") }
    if (!open) return

    val app = LocalContext.current.applicationContext as RepknotApplication
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var review by remember { mutableStateOf<WeeklyReview?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(app, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                app.cloud.state.collectLatest { state ->
                    review = null
                    val owner = (state as? CloudState.SignedIn)?.userId
                    val binding = app.getSharedPreferences("sync_account", Context.MODE_PRIVATE)
                    if (owner.isNullOrBlank() || binding.getString("user_id", null) != owner) {
                        message = if (state == CloudState.Loading) null else "Sign in with this phone’s workout account to review."
                        return@collectLatest
                    }
                    app.database.invalidationTracker.createFlow("sessions", "session_exercises", "logged_sets").collectLatest {
                        review = null
                        message = null
                        val result = withContext(Dispatchers.Default) {
                            localWorkoutReview(app.database.sessions().allSnapshots(), LocalDate.now())
                        }
                        if (result == null) message = "No completed workouts to compare, or a sync conflict needs attention."
                        else review = result
                    }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                message = "Could not read workout history. Close and try again."
            } finally {
                review = null
            }
        }
    }
    AlertDialog(onDismissRequest = { open = false }, title = { Text("Workout comparison") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("On this phone only · No training changes", style = MaterialTheme.typography.labelMedium)
                val current = review
                when {
                    current != null -> ReviewDetails(current)
                    message != null -> Text(message.orEmpty())
                    else -> LinearProgressIndicator()
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text("Close") } })
}

@Composable
private fun ReviewDetails(review: WeeklyReview) {
    val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    val latest = review.week.lastOrNull()?.id.orEmpty()
    val summary = workoutReview(review, latest)
    Text("Week ending ${review.through.format(date)}", style = MaterialTheme.typography.titleSmall)
    if (summary.session.isEmpty() && summary.other.isEmpty()) {
        Text("No comparable sets. Matches need the same exercise position, load, unit and number of top sets within 28 days.")
        return
    }
    Text(summary.week, style = MaterialTheme.typography.titleMedium)
    Text("Each exercise counts once. Up and down compare the latest matched sets with the previous match, including reps in reserve when recorded for both.")
    if (summary.session.isNotEmpty()) Evidence("Latest eligible workout", summary.session)
    if (summary.other.isNotEmpty()) Evidence("Earlier in the week", summary.other)
}
