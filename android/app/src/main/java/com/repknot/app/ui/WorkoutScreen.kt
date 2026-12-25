package com.repknot.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import com.repknot.app.ui.WavyLinearProgress
import com.repknot.domain.CoachNoteItem
import com.repknot.domain.ExerciseCue
import com.repknot.data.ExerciseRow
import com.repknot.data.SessionExerciseRow
import com.repknot.data.SessionRow
import com.repknot.data.UploadFailure
import com.repknot.domain.SetDelta
import com.repknot.app.ui.theme.barEdge

/** The current workout: the logger or its editor while it runs, else [finished], the Workout page. */
@Composable
fun WorkoutScreen(session: WorkoutUiState.Session, vm: WorkoutViewModel, coachNotes: CoachNotesUiState,
                  openExercise: (String) -> Unit, finished: @Composable () -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    val screens = rememberSaveableStateHolder()
    LaunchedEffect(editing) { if (!editing) screens.removeState("editor") }  // the editor opens fresh each time
    LaunchedEffect(session.row.id, session.row.status) {
        if (session.row.status != "in_progress") editing = false
    }
    val defaults by vm.restOverrides.collectAsState()
    val rest by vm.currentRest.collectAsState()
    val overrides = effectiveRestOverrides(session, defaults, rest.extension)
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(session.row.id, session.row.status, lifecycle) {
        if (session.row.status == "in_progress") lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) { now = System.currentTimeMillis(); delay(1000) }
        }
    }
    // End-of-rest alert: rescheduled whenever the newest logged set or its target changes,
    // cancelled when there is no running rest (finished, discarded, no sets, past target).
    RestAlertEffect(restAlertPlan(session, overrides))
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(session.row.status == "in_progress") {
        if (session.row.status == "in_progress" && Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    // The in-progress logger is one full screen of its own.
    if (session.row.status != "in_progress") finished()
    else if (!editing) screens.SaveableStateProvider("logger") {
        key(session.row.id) { LoggerScreen(session, vm, coachNotes, { now }, overrides, openExercise) { editing = true } }
    } else Scaffold(containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface,
        bottomBar = { RestStrip(session, vm, { now }, overrides) }) { padding ->
        // The editor replaces the logger in composition; the holder keeps the logger's saveable state
        // (unfinished set input, selected exercise, note drafts, scroll) across an editor round trip.
        screens.SaveableStateProvider("editor") {
            WorkoutEditor(session, null, vm, Modifier.padding(padding).consumeWindowInsets(padding)) { editing = false }
        }
    }
}

/** Schedules the end-of-rest alert and countdown for [alert]; cancels both when there is none. */
@Composable
internal fun RestAlertEffect(alert: RestAlertPlan?) {
    val context = LocalContext.current
    val alertText = alert?.let { stringResource(R.string.rest_alert_text, it.exerciseName, restText(it.targetS.toLong())) }
    LaunchedEffect(alert, alertText) {
        if (alert != null && alertText != null && alert.atMillis > System.currentTimeMillis()) {
            RestAlert.schedule(context, alert.atMillis, alertText)
            RestCountdown.start(context, alert.atMillis - alert.targetS * 1000L, alert.atMillis, alert.exerciseName)
        } else {
            RestAlert.cancel(context)
            RestCountdown.stop(context)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RestLine(session: WorkoutUiState.Session, vm: WorkoutViewModel, now: () -> Long, overrides: Map<String, Int>) {
    val rest = restState(now(), session.row.status, session.exercises.flatMap { it.sets })
    val restedExercise = session.exercises.firstOrNull { it.row.id == rest?.sessionExerciseId }
    if (rest == null || restedExercise == null) return
    val target = restTargetS(restedExercise.row.exerciseId, restedExercise.programRestS, overrides)
    val description = stringResource(R.string.rest_target_description, restedExercise.row.exerciseName)
    Column(Modifier.fillMaxWidth()) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalArrangement = Arrangement.Center) {
            Text(stringResource(R.string.rest_elapsed, restText(rest.elapsedS)),
                color = if (rest.elapsedS >= target) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium, modifier = Modifier.align(Alignment.CenterVertically))
            TextButton(onClick = { vm.toggleRestTarget(restedExercise.row.exerciseId, restedExercise.programRestS) },
                modifier = Modifier.semantics { contentDescription = description },
                contentPadding = PaddingValues(horizontal = 8.dp)) { Text(restText(target.toLong())) }
        }
        WavyLinearProgress(progress = { restProgress(rest.elapsedS, target) },
            modifier = Modifier.fillMaxWidth(),
            color = if (rest.elapsedS >= target) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest)
    }
}

@Composable
private fun RestStrip(session: WorkoutUiState.Session, vm: WorkoutViewModel, now: () -> Long, overrides: Map<String, Int>) {
    // Read the clock only here, so the rest of the footer does not tick.
    val rest = restState(now(), session.row.status, session.exercises.flatMap { it.sets })
    if (rest != null && session.exercises.any { it.row.id == rest.sessionExerciseId }) {
        Surface(Modifier.imePadding().barEdge(), color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface) {
            Column(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 4.dp)) {
                RestLine(session, vm, now, overrides)
            }
        }
    }
}

@Composable
internal fun FinishDialog(session: WorkoutUiState.Session, vm: WorkoutViewModel, dismiss: () -> Unit) {
    val sets = session.exercises.sumOf { it.sets.size }
    // One stray tap must not end the workout.
    AlertDialog(
        onDismissRequest = dismiss, title = { Text(stringResource(R.string.finish_confirm_title)) },
        text = { Text(pluralStringResource(R.plurals.finish_confirm_message, sets, sets)) },
        confirmButton = { TextButton(onClick = { vm.finish(); dismiss() }) { Text(stringResource(R.string.finish)) } },
        dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
internal fun SessionNotesDialog(row: SessionRow, vm: WorkoutViewModel, dismiss: () -> Unit) {
    var notes by rememberSaveable(row.id) { mutableStateOf(row.notes.orEmpty()) }
    AlertDialog(onDismissRequest = dismiss, title = { Text(stringResource(R.string.session_notes)) },
        text = { OutlinedTextField(notes, { notes = it }, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(onClick = { vm.saveSessionNotes(notes); dismiss() }) { Text(stringResource(R.string.save_notes)) } },
        dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.cancel)) } })
}

@Composable
internal fun DiscardDialog(vm: WorkoutViewModel, dismiss: () -> Unit) = AlertDialog(
    onDismissRequest = dismiss, title = { Text(stringResource(R.string.discard_confirm_title)) },
    text = { Text(stringResource(R.string.discard_confirm_message)) },
    confirmButton = { TextButton(onClick = { vm.discard(); dismiss() }) { Text(stringResource(R.string.discard)) } },
    dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.cancel)) } },
)

internal fun visibleExerciseCue(cue: ExerciseCue?, activeNotes: List<CoachNoteItem>, dismissed: Boolean): ExerciseCue? =
    if (dismissed || activeNotes.isNotEmpty()) null else cue

@Composable
internal fun notesLabel(notes: String?): String = stringResource(R.string.notes) +
    if (notes.isNullOrEmpty()) "" else " · ${notes.take(30)}${if (notes.length > 30) "…" else ""}"

private fun number(value: Double?): String = value?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() }.orEmpty()
private fun range(min: Int?, max: Int?): String? = when {
    min == null -> max?.toString()
    max == null || min == max -> min.toString()
    else -> "$min–$max"
}

@Composable
internal fun Prescription(row: SessionExerciseRow) {
    PrescriptionLine(row.plannedSets, row.plannedRepMin, row.plannedRepMax, row.plannedRirMin,
        row.plannedRirMax, sessionPlanLoad(row.plannedLoad, row.plannedUnit, row.substitutedFor != null))
}

@Composable
private fun PrescriptionLine(sets: Int?, repMin: Int?, repMax: Int?, rirMin: Int?, rirMax: Int?, load: String?) {
    val parts = listOfNotNull(
        sets?.let { pluralStringResource(R.plurals.prescription_sets, it, it) },
        range(repMin, repMax)?.let { stringResource(R.string.prescription_reps, it) },
        range(rirMin, rirMax)?.let { stringResource(R.string.prescription_rir, it) },
        load,
    )
    if (parts.isNotEmpty()) Text(parts.joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun DeltaHint(delta: SetDelta) {
    val (symbol, label, color) = when (delta) {
        SetDelta.UP -> Triple("▲", R.string.delta_better, MaterialTheme.colorScheme.primary)
        SetDelta.SAME -> Triple("=", R.string.delta_same, MaterialTheme.colorScheme.onSurfaceVariant)
        SetDelta.DOWN -> Triple("▼", R.string.delta_below, MaterialTheme.colorScheme.error)
        SetDelta.NONE -> return
    }
    val description = stringResource(label)
    Text(symbol, color = color, modifier = Modifier.semantics { contentDescription = description })
}

@Composable
internal fun ExercisePicker(choices: List<ExerciseRow>, inWorkout: Set<String>, onDismiss: () -> Unit, onChoose: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(R.string.choose_exercise)) }, text = {
        Column {
            OutlinedTextField(query, { query = it }, label = { Text(stringResource(R.string.search)) }, singleLine = true)
            Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                choices.filter { it.name.contains(query, ignoreCase = true) }.forEach { choice ->
                    TextButton(onClick = { onChoose(choice.id) }, modifier = Modifier.fillMaxWidth()) { Text(choice.name + if (choice.id in inWorkout) stringResource(R.string.in_workout) else "") }
                }
            }
        }
    }, confirmButton = {}, dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } })
}

/** A few words on why an upload failed; null when offline, which later syncs retry on their own. */
@Composable
internal fun uploadFailureReason(failure: UploadFailure): String? = when (failure) {
    UploadFailure.OFFLINE -> null
    UploadFailure.ACCOUNT -> stringResource(R.string.upload_failure_account)
    UploadFailure.REJECTED -> stringResource(R.string.upload_failure_rejected)
    UploadFailure.OTHER -> stringResource(R.string.upload_failure_other)
}

/** Mirrors SessionDao.discard: the workout never left the phone and Upload was not tapped. */
internal fun SessionRow.discardable(): Boolean =
    (status == "in_progress" || status == "finished") && !uploadRequested && number == null && baseRevision == null

@Composable
internal fun MenuItem(icon: Int, text: String, onClick: () -> Unit, supporting: String? = null,
                     color: Color = Color.Unspecified, trailing: (@Composable () -> Unit)? = null) = ListItem(
    headlineContent = { Text(text, color = color) },
    supportingContent = supporting?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
    leadingContent = { Icon(painterResource(icon), contentDescription = null,
        tint = if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else color) },
    trailingContent = trailing,
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    modifier = Modifier.clickable(role = Role.Button, onClick = onClick).padding(horizontal = 8.dp),
)

@Composable
internal fun LightDayItem(row: SessionRow, vm: WorkoutViewModel) = ListItem(
    headlineContent = { Text(stringResource(R.string.light_day)) },
    supportingContent = { Text(stringResource(R.string.light_day_description)) },
    leadingContent = { Icon(painterResource(R.drawable.ic_light_day), contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant) },
    trailingContent = { Switch(checked = row.light, onCheckedChange = null) },
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    modifier = Modifier.toggleable(value = row.light, role = Role.Switch, onValueChange = vm::setLight)
        .padding(horizontal = 8.dp),
)
