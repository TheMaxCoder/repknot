package com.repknot.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.repknot.app.CoachNotesUiState
import com.repknot.app.R
import com.repknot.app.coachHomeCueItem
import com.repknot.app.coachCueExercise
import com.repknot.app.briefHeadline
import com.repknot.app.coachDate
import com.repknot.app.coachNoteDate
import com.repknot.app.coachNoteLines
import com.repknot.domain.groupCoachNotes
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun CoachNotesCard(state: CoachNotesUiState, exerciseIds: Set<String>, open: () -> Unit) {
    val note = state.note ?: return
    val groups = groupCoachNotes(note.items, exerciseIds, state.done)
    val cue = coachHomeCueItem(groups)
    val remaining = note.items.size - groups.done.size
    Surface(
        onClick = open, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.coach_notes), style = MaterialTheme.typography.labelLarge)
                // A replaced brief can keep the same first cue, so flag it until the brief is opened.
                if (state.unseen) Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary) {
                    Text(stringResource(R.string.coach_new), Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelSmall)
                }
                Spacer(Modifier.weight(1f))
                if (remaining > 0) Text(pluralStringResource(R.plurals.coach_notes_to_try, remaining, remaining),
                    style = MaterialTheme.typography.labelMedium)
            }
            cue?.let { item ->
                coachCueExercise(item, state.exerciseNames)?.let { name ->
                    Text(name, style = MaterialTheme.typography.labelMedium,
                        color = LocalContentColor.current.copy(alpha = .8f))
                }
            }
            Text(
                cue?.let { coachNoteLines(it.text).first } ?: when {
                    note.items.isEmpty() -> note.headline.ifBlank { stringResource(R.string.coach_read_brief) }
                    remaining == 0 -> stringResource(R.string.coach_brief_all_done)
                    else -> stringResource(R.string.coach_brief_no_more_here)
                },
                style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis,
            )
            HorizontalDivider(color = LocalContentColor.current.copy(alpha = .24f))
            Text(stringResource(R.string.coach_read_brief), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun CoachNotesScreen(state: CoachNotesUiState, workoutName: String?, exerciseIds: Set<String>, markSeen: () -> Unit, toggleDone: (Int) -> Unit) {
    val note = state.note
    LaunchedEffect(note?.id) { if (note != null) markSeen() }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.coach_notes), style = MaterialTheme.typography.headlineMedium)
        if (note == null) {
            Text(stringResource(R.string.coach_brief_unavailable))
            return@Column
        }
        val today = LocalDate.now()
        val date = coachNoteDate(note.publishedAt, ZoneId.systemDefault(), today)
        val context = listOfNotNull(workoutName?.takeIf { it.isNotBlank() }, date)
        if (context.isNotEmpty()) Text(context.joinToString(" · "), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        briefHeadline(note)?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        val groups = groupCoachNotes(note.items, exerciseIds, state.done)
        val active = groups.forWorkout + groups.general + groups.other
        val items = active + groups.done
        if (items.isEmpty()) {
            Text(note.headline.ifBlank { stringResource(R.string.coach_brief_unavailable) }, style = MaterialTheme.typography.bodyLarge)
        } else Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.fillMaxWidth()) {
                items.forEachIndexed { position, item ->
                    if (position > 0) {
                        if (position == active.size) {
                            HorizontalDivider(Modifier.padding(vertical = 6.dp), thickness = 2.dp,
                                color = MaterialTheme.colorScheme.outline)
                        } else HorizontalDivider(Modifier.padding(horizontal = 14.dp))
                    }
                    key(item.index) {
                        val (action, contextText) = coachNoteLines(item.text)
                        val done = item.index in state.done
                        val status = stringResource(if (done) R.string.coach_done else R.string.coach_not_done)
                        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                coachCueExercise(item, state.exerciseNames)?.let { name ->
                                    Text(name, style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(action, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
                                    color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                                if (contextText.isNotEmpty()) Text(contextText, style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { toggleDone(item.index) },
                                modifier = Modifier.size(48.dp).semantics { stateDescription = status }) {
                                Icon(painterResource(R.drawable.ic_note_done),
                                    stringResource(if (done) R.string.coach_mark_not_done else R.string.coach_mark_done),
                                    tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        val based = note.basedOn?.let { runCatching { coachDate(LocalDate.parse(it), today) }.getOrNull() }
        if (based != null) Text(stringResource(R.string.coach_based_on, based),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
