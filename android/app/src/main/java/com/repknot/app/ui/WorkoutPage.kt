package com.repknot.app.ui

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.repknot.app.*
import com.repknot.app.R
import com.repknot.app.ui.theme.DeltaDown
import com.repknot.app.ui.theme.DeltaUp
import com.repknot.app.ui.theme.GlassSurface
import com.repknot.data.SessionRow
import com.repknot.data.SessionSnapshot
import com.repknot.data.SyncStep
import java.time.LocalDate

/**
 * The Workout page (task 109): the current finished workout, or any recorded one. It is read only, as
 * the owner never edits a finished workout; the current one is uploaded and closed here. [closed]
 * runs after Done, [removed] when a choice or a discard deleted the workout.
 */
@Composable
internal fun WorkoutPage(id: String, vm: WorkoutViewModel, history: HistoryUiState, session: WorkoutUiState.Session?,
                         refused: Boolean, openExercise: (String) -> Unit, closed: () -> Unit, removed: () -> Unit) {
    val current = session?.takeIf { it.row.id == id && it.row.status != "in_progress" }
    // The current workout is read from its own state, which is never behind the history.
    val snapshot = remember(current, history.sessions) {
        current?.let { shown -> SessionSnapshot(shown.row, shown.exercises.map { it.row }, shown.exercises.flatMap { it.sets }) }
            ?: history.sessions.firstOrNull { it.row.id == id }
    }
    if (history.loading || snapshot == null) {
        Page {
            if (history.loading) CircularProgressIndicator()
            else Text(stringResource(if (history.error) R.string.history_error else R.string.workout_gone))
        }
        return
    }
    val model = remember(snapshot, history.past) { workoutPageModel(snapshot, history.past) }
    val actions = workoutPageActions(snapshot.row.status, current != null, snapshot.row.uploadRequested, refused)
    val error by vm.error.collectAsState()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val foot: (@Composable () -> Unit)? = when {
        PageAction.DONE in actions -> ({ MainButton(stringResource(R.string.done), onClick = { vm.done(id, closed) }) })
        PageAction.UPLOAD in actions -> ({ MainButton(stringResource(R.string.upload), onClick = { vm.upload(id) }) })
        else -> null
    }
    Page(foot) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PageTitle(model.title, Modifier.weight(1f))
                if (PageAction.COPY in actions) CopyButton(snapshot)
            }
            Text(facts(model), color = muted, style = homeText(13.5f))
            Summary(model, snapshot.row.id in history.dipSessionIds)
        }
        // Only where an action can fail: a past workout must not show what went wrong elsewhere.
        if (current != null || actions.any { it != PageAction.COPY }) error?.let {
            Text(stringResource(it), color = MaterialTheme.colorScheme.error)
        }
        if (current != null) {
            CurrentUpload(current.row, vm, actions, removed)
            if (current.row.status == "finished" || current.row.status == "pushed") key(current.row) {
                val review by remember(current.row) { vm.review(current.row) }.collectAsState(initial = null)
                review?.let { CompletionFeedback(current, it, model.up + model.same + model.down) }
            }
        } else {
            val state = uploadState(snapshot.row)
            when {
                PageAction.CHOOSE_VERSION in actions ->
                    ConflictChoice(snapshot.row.status, { vm.keepMine(id) }, { vm.takeTheirs(id, removed) })
                PageAction.DISCARD_REFUSED in actions -> RefusedWorkout(model.setCount) { vm.discardRefused(id, removed) }
                state != null -> Text(uploadStateText(state), color = muted, style = homeText(14f))
            }
        }
        Records(model, Modifier.layoutId(GROWS), openExercise)
    }
}

/** "Wed 30 Dec, 52 min, 15 sets", the minutes only when the workout was timed. */
@Composable
private fun facts(model: WorkoutPageModel): String {
    val sets = pluralStringResource(R.plurals.home_sets, model.setCount, model.setCount)
    val rest = model.minutes?.let { stringResource(R.string.home_minutes_and_sets, it, sets) } ?: sets
    return listOfNotNull(model.date?.let { dayDate(it, LocalDate.now()) }, rest).joinToString(", ")
}

/** How many exercises moved up, stayed or went down; a light day compares nothing. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Summary(model: WorkoutPageModel, dip: Boolean) {
    val compared = model.up + model.same + model.down
    if (!model.light && !dip && compared == 0) return
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (compared > 0) {
            Tag(stringResource(R.string.workout_up, model.up), if (model.up > 0) DeltaUp else muted)
            Tag(stringResource(R.string.workout_same, model.same), muted)
            Tag(stringResource(R.string.workout_down, model.down), if (model.down > 0) DeltaDown else muted)
        }
        if (model.light) Tag(stringResource(R.string.light_day), MaterialTheme.colorScheme.primary)
        if (dip) Tag(stringResource(R.string.workout_broad_dip), muted)
    }
}

/** The current workout's upload: running, waiting or failed (with Retry), done, or a conflict to settle. */
@Composable
private fun CurrentUpload(row: SessionRow, vm: WorkoutViewModel, actions: Set<PageAction>, removed: () -> Unit) {
    val step by vm.uploadStep.collectAsState()
    val failure by vm.uploadFailure.collectAsState()
    val running = step
    when {
        running != null -> UploadProgress(running)
        PageAction.CHOOSE_VERSION in actions ->
            ConflictChoice(row.status, { vm.keepMine(row.id) }, { vm.takeTheirs(row.id, removed) })
        row.status == "pushed" -> Text(stringResource(R.string.sync_uploaded), color = MaterialTheme.colorScheme.primary)
        row.status == "finished" -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // Offline keeps the calm line; a refusal or a sign-in problem says it did not upload (task 097).
            val reason = failure?.takeIf { row.uploadRequested }?.let { uploadFailureReason(it) }
            Text(when {
                reason != null -> stringResource(R.string.upload_not_uploaded, reason)
                row.uploadRequested -> stringResource(R.string.finish_upload_pending)
                else -> stringResource(R.string.saved_not_uploaded)
            }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                color = if (reason != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            if (PageAction.RETRY in actions) TextButton(onClick = { vm.upload(row.id) }) { Text(stringResource(R.string.retry)) }
        }
    }
}

/** Why the workout conflicts and the owner's two ways out. */
@Composable
private fun ConflictChoice(status: String, keepMine: () -> Unit, takeTheirs: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(if (status == "conflict") R.string.sync_conflict else R.string.sync_deleted_conflict))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = keepMine, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.keep_mine)) }
            OutlinedButton(onClick = takeTheirs, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.take_theirs)) }
        }
    }
}

/** Live upload state: what the sync is doing now, with a bar that advances step by step. */
@Composable
private fun UploadProgress(step: SyncStep) {
    val label = stringResource(when (step) {
        SyncStep.ACCOUNT -> R.string.upload_step_account
        SyncStep.REFERENCE -> R.string.upload_step_reference
        SyncStep.HISTORY -> R.string.upload_step_history
        SyncStep.CHECK_INS -> R.string.upload_step_check_ins
        SyncStep.WORKOUTS -> R.string.upload_step_workout
    })
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.uploading), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.upload_step_count, step.ordinal + 1, SyncStep.entries.size),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        WavyLinearProgress(progress = { uploadFraction(step) }, modifier = Modifier.fillMaxWidth(),
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun uploadStateText(state: UploadState): String = stringResource(when (state) {
    UploadState.WAITING -> R.string.state_waiting
    UploadState.ON_PHONE -> R.string.state_on_phone
    UploadState.CONFLICT -> R.string.state_conflict
    UploadState.DELETED_ELSEWHERE -> R.string.state_deleted
})

/** The server refused this workout on every push; the way out is discarding the phone's copy (task 100). */
@Composable
private fun RefusedWorkout(sets: Int, discard: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.refused_explanation), color = MaterialTheme.colorScheme.error)
        OutlinedButton(onClick = { confirm = true }) { Text(stringResource(R.string.discard_phone_copy)) }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.discard_refused_title)) },
        text = { Text(pluralStringResource(R.plurals.discard_refused_message, sets, sets)) },
        confirmButton = { TextButton(onClick = { confirm = false; discard() }) { Text(stringResource(R.string.discard)) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } })
}

@Composable
private fun CopyButton(workout: SessionSnapshot) {
    val context = LocalContext.current
    val label = stringResource(R.string.clipboard_workout)
    val copied = stringResource(R.string.workout_copied)
    // Set out by the button's own padding, so the icon ends where the card does.
    IconButton(onClick = {
        val clip = ClipData.newPlainText(label, formatHistoryWorkout(workout))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Keep workout data and notes out of Android's clipboard preview.
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
        }
    }, modifier = Modifier.offset(x = 12.dp)) {
        Icon(painterResource(R.drawable.ic_copy), stringResource(R.string.copy_workout))
    }
}

/** Every exercise with today's sets, last time's and what changed, then the notes. */
@Composable
private fun Records(model: WorkoutPageModel, modifier: Modifier, openExercise: (String) -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val hairline = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)
    GlassSurface(HomeCardShape, modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 4.dp)) {
            if (model.exercises.isEmpty()) Text(stringResource(R.string.workout_no_exercises),
                Modifier.padding(horizontal = 15.dp, vertical = 12.dp), color = muted)
            model.exercises.forEachIndexed { index, exercise ->
                if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 15.dp), color = hairline)
                ExerciseRecord(exercise, model.light) { openExercise(exercise.exerciseId) }
            }
            model.note?.let { note ->
                HorizontalDivider(Modifier.padding(horizontal = 15.dp), color = hairline)
                Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.workout_your_note), color = muted, style = homeText(12.5f))
                    Text(note, style = homeText(14f))
                }
            }
        }
    }
}

@Composable
private fun ExerciseRecord(exercise: PageExercise, light: Boolean, open: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .clickable(onClickLabel = stringResource(R.string.open_exercise), role = Role.Button, onClick = open)
        .padding(horizontal = 15.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)) {
        val moved = exercise.moved
        FittingRow(Modifier.fillMaxWidth(), byBaseline = true) {
            Text(exercise.name, style = homeText(15.5f, FontWeight.SemiBold))
            if (exercise.sets == null) Text(stringResource(R.string.home_no_sets), color = muted, style = homeText(12.5f))
            else if (!light && moved != null)
                Text(movedText(moved), color = movedColor(moved), style = homeText(12.5f, FontWeight.SemiBold))
        }
        exercise.sets?.let { Text(it, style = homeText(14.5f)) }
        exercise.last?.let { Text(stringResource(R.string.workout_last_time, it), color = muted, style = homeText(12.5f)) }
        exercise.notes.forEach { note ->
            Text(note.set?.let { stringResource(R.string.workout_set_note, it, note.text) } ?: note.text,
                color = muted, style = homeText(12.5f))
        }
    }
}
