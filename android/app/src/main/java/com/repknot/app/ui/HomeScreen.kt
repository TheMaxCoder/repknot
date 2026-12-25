package com.repknot.app.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.repknot.app.CoachLabPanel
import com.repknot.app.CoachNotesUiState
import com.repknot.app.HomeCard
import com.repknot.app.HomeWeek
import com.repknot.app.HomeWorkout
import com.repknot.app.LocalWorkoutReviewButton
import com.repknot.app.PendingUploads
import com.repknot.app.ProgressUiState
import com.repknot.app.R
import com.repknot.app.WorkoutEditor
import com.repknot.app.WorkoutUiState
import com.repknot.app.WorkoutViewModel
import com.repknot.app.RestAlertEffect
import com.repknot.app.checkInDue
import com.repknot.app.dipAlertText
import com.repknot.app.editorPlan
import com.repknot.app.elapsedWorkoutText
import com.repknot.app.homeCard
import com.repknot.app.sessionPlanLoad
import com.repknot.app.uploadFailureReason
import com.repknot.data.CloudState
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import com.repknot.app.ui.theme.GlassSurface

@Composable
private fun AttentionRows(progress: ProgressUiState, uploads: PendingUploads, openUploads: () -> Unit, openWorkout: (String) -> Unit, openStrength: () -> Unit, openCheckIn: () -> Unit) {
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
    if (alert != null) AttentionRow(alert, R.drawable.ic_note_focus, openStrength)
}

@Composable
private fun AttentionRow(title: String, icon: Int, onClick: () -> Unit) {
    GlassSurface(RoundedCornerShape(8.dp), Modifier.fillMaxWidth().heightIn(min = 48.dp), onClick) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), null)
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Icon(painterResource(R.drawable.ic_expand_more), null, Modifier.rotate(-90f))
        }
    }
}

/**
 * Home (task 109): the week's boxes, one card for today and the ways to the other pages; Reorder
 * shows the editor in its place. [open] pushes a route, [resume] returns to the logger.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(vm: WorkoutViewModel, state: WorkoutUiState, progress: ProgressUiState,
               addCheckIn: (String, String, String, String) -> Boolean, coachNotes: CoachNotesUiState,
               account: CloudState, uploads: PendingUploads, checkInAsked: Boolean, askCheckIn: (Boolean) -> Unit,
               open: (String) -> Unit, resume: () -> Unit, openUploads: () -> Unit) {
    val home = state as? WorkoutUiState.Home
    val session = state as? WorkoutUiState.Session
    // With no current workout, no rest alert or countdown may stay scheduled.
    if (home != null || state == WorkoutUiState.NoProgram) RestAlertEffect(null)
    if (home?.editing == true) {
        WorkoutEditor(null, home, vm) { vm.closeEditor() }
        return
    }
    val error by vm.error.collectAsState()
    val week = home?.week ?: session?.week
    val exerciseIds = (home?.workout?.rows?.map { it.exerciseId } ?: session?.exercises?.map { it.row.exerciseId }).orEmpty().toSet()
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(week?.programName.orEmpty(), Modifier.weight(1f), color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            SettingsButton(account is CloudState.SignedOut) { open("settings") }
        }
        error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        if (home != null || state == WorkoutUiState.NoProgram) CoachLabPanel()
        // While a workout is current the boxes offer no Start: a done one opens its workout.
        week?.let {
            val selected = if (state.homeCard() == HomeCard.WORKOUT) home?.workout?.key else session?.row?.programWorkoutKey
            WeekBoxes(it, selected) { key ->
                if (session == null) vm.select(key) else it.doneSessions[key]?.let { id -> open("workout:$id") }
            }
        }
        when (state) {
            WorkoutUiState.Loading -> CircularProgressIndicator()
            WorkoutUiState.NoProgram -> Text(stringResource(R.string.no_program))
            is WorkoutUiState.Session -> CurrentCard(state, resume)
            is WorkoutUiState.Home -> when (state.homeCard()) {
                HomeCard.DONE_TODAY -> DoneCard(state, open)
                HomeCard.REST -> RestCard(state)
                else -> state.workout?.let { WorkoutCard(it, vm, open) }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { open("body") }) { Text(stringResource(R.string.body)) }
            OutlinedButton(onClick = { open("strength") }) { Text(stringResource(R.string.strength)) }
            OutlinedButton(onClick = { open("weeks") }) { Text(stringResource(R.string.past_weeks)) }
        }
        CoachNotesCard(coachNotes, exerciseIds) { open("coach-notes") }
        LocalWorkoutReviewButton()
        AttentionRows(progress, uploads, openUploads, { open("workout:$it") }, { open("strength") }) { askCheckIn(true) }
    }
    if (checkInAsked) CheckInDialog(progress, addCheckIn) { askCheckIn(false) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeekBoxes(week: HomeWeek, selected: String?, tap: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.home_week_done, week.plan.done, week.plan.slots.size),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            week.plan.slots.forEach { slot ->
                FilterChip(selected = slot.key == selected, onClick = { tap(slot.key) },
                    label = { Text(if (slot.doneOn != null) "${slot.name} ✓" else slot.name) })
            }
        }
    }
}

@Composable
private fun HomeCardSurface(content: @Composable ColumnScope.() -> Unit) {
    GlassSurface(RoundedCornerShape(12.dp), Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun WorkoutCard(workout: HomeWorkout, vm: WorkoutViewModel, open: (String) -> Unit) {
    HomeCardSurface {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(workout.name, style = MaterialTheme.typography.titleLarge)
                workout.usualMinutes?.let {
                    Text(stringResource(R.string.home_usual_minutes, it), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (workout.edited) TextButton(onClick = vm::resetDraft) { Text(stringResource(R.string.home_reset)) }
            TextButton(onClick = { vm.edit(workout) }) { Text(stringResource(R.string.home_reorder)) }
        }
        workout.exercises.forEach { exercise ->
            HorizontalDivider()
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clickable(role = Role.Button) { open("exercise:${exercise.row.exerciseId}") },
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(exercise.row.exerciseName, Modifier.weight(1f))
                Text(if (exercise.row.plannedSets == null) stringResource(R.string.added_no_plan) else editorPlan(exercise.row),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                sessionPlanLoad(exercise.lastLoad, exercise.unit.name.lowercase(), substituted = false)?.let {
                    Text(it, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
        Button(onClick = { vm.start(workout) }, enabled = workout.exercises.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.home_start)) }
    }
}

@Composable
private fun DoneCard(home: WorkoutUiState.Home, open: (String) -> Unit) {
    val done = home.doneToday ?: return
    HomeCardSurface {
        Text(stringResource(R.string.home_done_title, done.title), style = MaterialTheme.typography.titleLarge)
        OutlinedButton(onClick = { open("workout:${done.sessionId}") }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.home_see_workout))
        }
        Tomorrow(home.tomorrow)
    }
}

@Composable
private fun RestCard(home: WorkoutUiState.Home) {
    HomeCardSurface {
        Text(stringResource(R.string.home_rest_day), style = MaterialTheme.typography.titleLarge)
        Tomorrow(home.tomorrow)
    }
}

@Composable
private fun Tomorrow(name: String?) {
    if (name != null) Text(stringResource(R.string.home_tomorrow, name), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun CurrentCard(session: WorkoutUiState.Session, resume: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(session.row.id, session.row.status) {
        while (session.row.status == "in_progress") { now = System.currentTimeMillis(); delay(1000) }
    }
    val status = when (session.row.status) {
        "in_progress" -> listOfNotNull(stringResource(R.string.home_in_progress), elapsedWorkoutText(session.row.startedAt, now, session.row.status)).joinToString(" · ")
        "finished" -> stringResource(if (session.row.uploadRequested) R.string.upload_pending else R.string.saved_not_uploaded)
        "pushed" -> stringResource(R.string.sync_uploaded)
        else -> stringResource(R.string.home_needs_decision)
    }
    val button = when (session.row.status) {
        "in_progress" -> stringResource(R.string.home_resume)
        "finished" -> stringResource(R.string.home_review_upload)
        else -> stringResource(R.string.home_open)
    }
    HomeCardSurface {
        Text(session.row.title, style = MaterialTheme.typography.displaySmall)
        Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = resume, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(button) }
    }
}
