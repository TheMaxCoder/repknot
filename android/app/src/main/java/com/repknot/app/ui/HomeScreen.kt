package com.repknot.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.repknot.app.CoachNotesUiState
import com.repknot.app.LocalWorkoutReviewButton
import com.repknot.app.PendingUploads
import com.repknot.app.uploadFailureReason
import com.repknot.app.ProgressUiState
import com.repknot.app.R
import com.repknot.app.WorkoutUiState
import com.repknot.app.checkInDue
import com.repknot.app.dipAlertText
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.delay

@Composable
fun AttentionRows(progress: ProgressUiState, uploads: PendingUploads, openUploads: () -> Unit, openWorkout: (String) -> Unit, openProgress: () -> Unit, openCheckIn: () -> Unit) {
    // A conflict waits for the owner wherever the workout is, so it has its own row (task 102).
    uploads.conflictId?.let { id ->
        AttentionRow(pluralStringResource(R.plurals.home_conflicts, uploads.conflicts, uploads.conflicts), R.drawable.ic_nav_history) { openWorkout(id) }
    }
    if (uploads.count > 0) {
        // Stays until every finished workout has uploaded (task 097); tapping retries the upload.
        val reason = uploads.failure?.let { uploadFailureReason(it) }
        val title = when {
            uploads.running -> pluralStringResource(R.plurals.home_uploads_running, uploads.count, uploads.count)
            reason != null -> pluralStringResource(R.plurals.home_uploads_failed, uploads.count, uploads.count, reason)
            else -> pluralStringResource(R.plurals.home_uploads_waiting, uploads.count, uploads.count)
        }
        AttentionRow(title, R.drawable.ic_nav_history, openUploads)
    }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { now = LocalDateTime.now(); delay(60_000) } }
    if (!progress.loading && checkInDue(now, progress.checkIns.mapNotNull { runCatching { LocalDate.parse(it.checkedOn) }.getOrNull() }))
        AttentionRow(stringResource(R.string.home_check_in_due), R.drawable.ic_nav_progress, openCheckIn)
    val alert = progress.dipAlert?.let { dipAlertText(it, progress.names) }
        ?: if (progress.declines > 0) pluralStringResource(R.plurals.home_declines, progress.declines, progress.declines) else null
    if (alert != null) AttentionRow(alert, R.drawable.ic_note_focus, openProgress)
}

@Composable
private fun AttentionRow(title: String, icon: Int, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), null)
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Icon(painterResource(R.drawable.ic_expand_more), null, Modifier.rotate(-90f))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(today: WorkoutUiState.Today, progress: ProgressUiState,
               coachNotes: CoachNotesUiState, openCoachNotes: () -> Unit,
               uploads: PendingUploads, openUploads: () -> Unit, openWorkout: (String) -> Unit,
               onPreview: (String) -> Unit, onStart: (String) -> Unit, openProgress: () -> Unit, openCheckIn: () -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    val workout = today.suggested
    val exercises = workout.exercises.sortedBy { it.position }
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.home_next_rotation), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                    Text(workout.name, style = MaterialTheme.typography.titleLarge)
                    Text(pluralStringResource(R.plurals.preview_exercises, exercises.size, exercises.size),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    TextButton(onClick = { choosing = true }, modifier = Modifier.heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)) {
                        Text(stringResource(R.string.other_workouts), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onPreview(workout.key) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(stringResource(R.string.home_preview_short)) }
                Button(onClick = { onStart(workout.key) }, enabled = exercises.isNotEmpty(), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(stringResource(R.string.home_start)) }
            }
        }
    }
    CoachNotesCard(coachNotes, exercises.map { it.exerciseId }.toSet(), openCoachNotes)
    LocalWorkoutReviewButton()
    AttentionRows(progress, uploads, openUploads, openWorkout, openProgress, openCheckIn)
    if (choosing) {
        ModalBottomSheet(onDismissRequest = { choosing = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp)) {
                Text(stringResource(R.string.other_workouts), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(12.dp))
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    today.workouts.forEach { item ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium)
                                Text(pluralStringResource(R.plurals.preview_exercises, item.exercises.size, item.exercises.size), style = MaterialTheme.typography.bodySmall)
                                if (item.key == workout.key) Text(stringResource(R.string.home_next), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(onClick = { choosing = false; onPreview(item.key) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) { Text(stringResource(R.string.home_preview_short)) }
                            FilledTonalButton(onClick = { choosing = false; onStart(item.key) }, enabled = item.exercises.isNotEmpty(), modifier = Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) { Text(stringResource(R.string.home_start)) }
                        }
                    }
                }
            }
        }
    }
}
