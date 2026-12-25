package com.repknot.app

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
import com.repknot.domain.WeeklyReview
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun LocalWorkoutReviewButton() {
    // Only the Coach Lab build shows it: its harness taps it (task 109).
    if (BuildConfig.BUILD_TYPE != "coachLab") return
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) { Text("Review recent workouts") }
    if (!open) return

    val app = LocalContext.current.applicationContext as RepknotApplication
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val owner = remember(app) { localWorkoutReviewOwner(app) }
    var state by remember { mutableStateOf(LocalReviewState()) }
    LaunchedEffect(owner, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            owner.observe { state = it }
        }
    }
    AlertDialog(onDismissRequest = { open = false }, title = { Text("Workout comparison") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("On this phone only · No training changes", style = MaterialTheme.typography.labelMedium)
                val current = state.review
                when {
                    current != null -> ReviewDetails(current)
                    state.message != null -> Text(state.message.orEmpty())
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
