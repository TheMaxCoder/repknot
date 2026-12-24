package com.repknot.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.repknot.app.ui.coachNoteStyle
import com.repknot.data.SetRow
import com.repknot.domain.PastSet
import com.repknot.domain.Prefill
import java.time.LocalDate

enum class LoggerSheet { EXERCISE, WORKOUT }

/** The dialogs a sheet leads to; hoisted, since an open one holds back the automatic switch. */
enum class LoggerDialog { NOTES, DISCARD }

/** The exercise and workout sheets, and the dialogs they lead to. */
@Composable
fun LoggerSheets(
    sheet: LoggerSheet?, session: WorkoutUiState.Session, exercise: ExerciseUi?, selectedId: String?,
    vm: WorkoutViewModel, notes: CoachNotesUiState, now: () -> Long,
    close: () -> Unit, open: (String) -> Unit, editSet: (SetRow) -> Unit, undoLastSet: (ExerciseUi) -> Unit,
    editWorkout: () -> Unit, finish: () -> Unit,
    dialog: LoggerDialog?, show: (LoggerDialog?) -> Unit,
    /** The exercise row being swapped. */
    swap: String?, swapping: (String?) -> Unit,
) {
    // Typed but unsaved exercise notes, by exercise row; kept here because closing the sheet drops its state.
    var noteDrafts by rememberSaveable { mutableStateOf(emptyMap<String, String>()) }

    if (sheet == LoggerSheet.EXERCISE && exercise != null) ExerciseSheet(session, exercise, vm, notes, now, close,
        editSet, undoLastSet, noteDrafts[exercise.row.id], { noteDrafts = noteDrafts + (exercise.row.id to it) },
        swap = { close(); swapping(exercise.row.id) }, sessionNotes = { close(); show(LoggerDialog.NOTES) })
    if (sheet == LoggerSheet.WORKOUT) WorkoutSheet(session, selectedId, vm, now, close, open,
        editWorkout = { close(); editWorkout() }, sessionNotes = { close(); show(LoggerDialog.NOTES) },
        discard = { close(); show(LoggerDialog.DISCARD) }, finish = { close(); finish() })

    swap?.let { id ->
        ExercisePicker(session.choices, session.exercises.map { it.row.exerciseId }.toSet(), onDismiss = { swapping(null) }) {
            vm.replace(id, it)
            swapping(null)
        }
    }
    if (dialog == LoggerDialog.NOTES) SessionNotesDialog(session.row, vm) { show(null) }
    if (dialog == LoggerDialog.DISCARD && session.row.discardable()) DiscardDialog(vm) { show(null) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LoggerBottomSheet(close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding()
            .padding(bottom = 16.dp), content = content)
    }
}

private val Side = Modifier.padding(horizontal = 24.dp)

private fun lastSetText(set: PastSet): String =
    formatSet(SetRow("", "", "", 0, set.load, set.unit.name.lowercase(), set.reps, set.durationS)) +
        set.rir?.let { " · RIR\u00a0$it" }.orEmpty()

@Composable
private fun ExerciseSheet(session: WorkoutUiState.Session, exercise: ExerciseUi, vm: WorkoutViewModel, notes: CoachNotesUiState,
                          now: () -> Long, close: () -> Unit, editSet: (SetRow) -> Unit, undoLastSet: (ExerciseUi) -> Unit,
                          noteDraft: String?, draftNote: (String) -> Unit, swap: () -> Unit,
                          sessionNotes: () -> Unit) = LoggerBottomSheet(close) {
    val row = exercise.row
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val last = (exercise.previous as? Prefill.Previous)?.sets.orEmpty()
    Column(Side, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(row.exerciseName, style = MaterialTheme.typography.titleLarge)
        Prescription(row)
        row.substitutedFor?.let { id ->
            Text(stringResource(R.string.instead_of, session.choices.firstOrNull { it.id == id }?.name
                ?: stringResource(R.string.prescribed_exercise)), color = dim)
        }
        Text(if (last.isEmpty()) stringResource(R.string.no_previous_session)
            else stringResource(R.string.last_time_on, previewDate(exercise.previousOn, LocalDate.now())), color = dim)
        // Like the logger's line, only before the first logged set and never beside an active coach note.
        visibleExerciseCue(exercise.cue, notes.activeItemsFor(row.exerciseId), dismissed = false)
            ?.takeIf { exercise.sets.isEmpty() }?.let { cue ->
                Text(stringResource(R.string.exercise_cue, loggerNumber(cue.load), cue.unit.name.lowercase(),
                    cue.earlierReps, cue.laterReps), style = MaterialTheme.typography.bodySmall, color = dim)
            }
        notes.activeItemsFor(row.exerciseId).forEach { item ->
            val style = coachNoteStyle(item.kind)
            Surface(shape = MaterialTheme.shapes.small, color = style.container, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(painterResource(style.icon), stringResource(style.label), Modifier.size(20.dp), tint = style.tint)
                    Text(item.text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        val sets = maxOf(last.size, exercise.sets.size)
        if (sets > 0) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.sheet_set), Modifier.width(32.dp), style = MaterialTheme.typography.labelMedium, color = dim)
                Text(stringResource(R.string.sheet_last_time), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = dim)
                Text(stringResource(R.string.table_today), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = dim)
                Spacer(Modifier.width(48.dp))
            }
            repeat(sets) { index ->
                val set = exercise.sets.getOrNull(index)
                HorizontalDivider()
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("${index + 1}", Modifier.width(32.dp), color = dim)
                    Text(last.getOrNull(index)?.let(::lastSetText) ?: "–", Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium, color = dim)
                    Column(Modifier.weight(1f)) {
                        if (set == null) Text("–", color = dim) else {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(formatSet(set) + set.rir?.let { " · RIR\u00a0$it" }.orEmpty(), Modifier.weight(1f, fill = false),
                                    style = MaterialTheme.typography.bodyMedium)
                                DeltaHint(exercise.deltas[index])
                            }
                            set.notes?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = dim) }
                        }
                    }
                    if (set == null) Spacer(Modifier.width(48.dp))
                    else SetActions(index, { editSet(set) }) { vm.deleteSet(set.id) }
                }
            }
        }
    }
    HorizontalDivider(Side.padding(vertical = 8.dp))
    RestItems(session, exercise, vm, now)
    if (exercise.sets.isNotEmpty()) MenuItem(R.drawable.ic_delete, stringResource(R.string.undo_last_set), { undoLastSet(exercise) })
    else MenuItem(R.drawable.ic_swap, stringResource(R.string.swap_exercise), swap)
    val note = noteDraft ?: row.notes.orEmpty()
    var noteOpen by rememberSaveable(row.id) { mutableStateOf(note != row.notes.orEmpty()) }
    MenuItem(R.drawable.ic_notes, notesLabel(row.notes), { noteOpen = !noteOpen })
    if (noteOpen) NoteEditor(row.id, note, draftNote) { vm.saveExerciseNotes(row.id, note) }
    MenuItem(R.drawable.ic_notes, stringResource(R.string.session_notes), sessionNotes,
        supporting = session.row.notes?.takeIf { it.isNotBlank() })
}

/** The exercise's saved rest target and, while the running rest is this exercise's, its one-off extra time. */
@Composable
private fun RestItems(session: WorkoutUiState.Session, exercise: ExerciseUi, vm: WorkoutViewModel, now: () -> Long) {
    val row = exercise.row
    val overrides by vm.restOverrides.collectAsState()
    val target = restTargetS(row.exerciseId, exercise.programRestS, overrides)
    MenuItem(R.drawable.ic_bell, stringResource(R.string.sheet_rest_target, restText(target.toLong())),
        { vm.toggleRestTarget(row.exerciseId, exercise.programRestS) })
    val rest by vm.currentRest.collectAsState()
    // A tap may only change the rest this row was drawn for, never one that replaced it meanwhile.
    val shown = rest.key
    val action = currentRestAction(shown, rest.key, row.id, now(), rest.extension)
    if (shown == null || action == null) return
    val undo = action == CurrentRestAction.Undo
    MenuItem(R.drawable.ic_bell, stringResource(if (undo) R.string.rest_undo else R.string.rest_add),
        { vm.changeCurrentRest(shown, row.id, action) },
        supporting = stringResource(R.string.rest_becomes,
            restText((shown.baseTargetS + if (undo) 0 else EXTRA_REST_S).toLong())))
}

/** Typing always works; dictation appends to the same draft. */
@Composable
private fun NoteEditor(rowId: String, note: String, draftNote: (String) -> Unit, save: () -> Unit) {
    val append by rememberUpdatedState(draftNote)
    val voice = remember(rowId) { VoiceDraft { append(it) } }
    val dictating = voice.state.active
    Column(Side, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Locked while dictating, so the transcript cannot overwrite words typed meanwhile.
        OutlinedTextField(note, draftNote, enabled = !dictating, label = { Text(stringResource(R.string.exercise_notes)) },
            modifier = Modifier.fillMaxWidth())
        VoiceInput(voice, note, enabled = true)
        OutlinedButton(enabled = !dictating, onClick = save) { Text(stringResource(R.string.save_notes)) }
    }
}

@Composable
private fun SetActions(index: Int, edit: () -> Unit, delete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        val label = stringResource(R.string.set_menu, index + 1)
        IconButton(onClick = { open = true }, modifier = Modifier.semantics { contentDescription = label }) { Text("⋯") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.edit)) }, onClick = { open = false; edit() })
            DropdownMenuItem(text = { Text(stringResource(R.string.delete)) }, onClick = { open = false; delete() })
        }
    }
}

@Composable
private fun WorkoutSheet(session: WorkoutUiState.Session, selectedId: String?, vm: WorkoutViewModel, now: () -> Long,
                         close: () -> Unit, open: (String) -> Unit, editWorkout: () -> Unit, sessionNotes: () -> Unit,
                         discard: () -> Unit, finish: () -> Unit) = LoggerBottomSheet(close) {
    val row = session.row
    Column(Side.padding(bottom = 8.dp)) {
        Text(row.title, style = MaterialTheme.typography.titleLarge)
        ElapsedText(row, now)
    }
    session.exercises.forEachIndexed { index, exercise ->
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { open(exercise.row.id) }.heightIn(min = 52.dp)
            .padding(horizontal = 24.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${index + 1}. ${exercise.row.exerciseName}",
                    fontWeight = if (exercise.row.id == selectedId) FontWeight.Bold else FontWeight.Normal)
                Prescription(exercise.row)
            }
            val done = stringResource(R.string.exercise_segments, exercise.sets.size, exercise.row.plannedSets ?: exercise.sets.size)
            SetSegments(exercise.sets.size, exercise.row.plannedSets, Modifier.width(60.dp).semantics { contentDescription = done }, 6)
        }
    }
    HorizontalDivider(Side.padding(vertical = 8.dp))
    MenuItem(R.drawable.ic_reorder, stringResource(R.string.edit_workout), editWorkout)
    MenuItem(R.drawable.ic_notes, stringResource(R.string.session_notes), sessionNotes, supporting = row.notes?.takeIf { it.isNotBlank() })
    LightDayItem(row, vm)
    if (row.discardable()) MenuItem(R.drawable.ic_delete, stringResource(R.string.discard_workout), discard,
        color = MaterialTheme.colorScheme.error)
    Button(onClick = finish, modifier = Side.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp)) {
        Text(stringResource(R.string.finish_workout))
    }
}
