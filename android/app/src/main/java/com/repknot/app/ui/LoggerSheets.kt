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

/** The exercise and workout sheets, and the dialogs they lead to. */
@Composable
fun LoggerSheets(
    sheet: LoggerSheet?, session: WorkoutUiState.Session, exercise: ExerciseUi?, selectedId: String?,
    vm: WorkoutViewModel, notes: CoachNotesUiState, now: () -> Long,
    close: () -> Unit, open: (String) -> Unit, editSet: (SetRow) -> Unit, undoLastSet: (ExerciseUi) -> Unit,
    editWorkout: () -> Unit, finish: () -> Unit,
) {
    var swap by rememberSaveable { mutableStateOf<String?>(null) }
    var notesOpen by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val context = exercise?.let { QuestionContext(session.row.id, it.row.id, it.row.exerciseId) }
    var quickOpen by remember(context) { mutableStateOf(false) }
    var captured by remember(context) { mutableStateOf<CurrentRestKey?>(null) }

    // Typed but unsaved exercise notes, by exercise row; kept here because closing the sheet drops its state.
    var noteDrafts by rememberSaveable { mutableStateOf(emptyMap<String, String>()) }

    if (sheet == LoggerSheet.EXERCISE && exercise != null) ExerciseSheet(session, exercise, vm, notes, close,
        editSet, undoLastSet, noteDrafts[exercise.row.id], { noteDrafts = noteDrafts + (exercise.row.id to it) }, swap = { close(); swap = exercise.row.id },
        quickInput = { close(); captured = vm.currentRest.value.key; quickOpen = true })
    if (sheet == LoggerSheet.WORKOUT) WorkoutSheet(session, selectedId, vm, now, close, open,
        editWorkout = { close(); editWorkout() }, sessionNotes = { close(); notesOpen = true },
        discard = { close(); confirmDiscard = true }, finish = { close(); finish() })

    swap?.let { id ->
        ExercisePicker(session.choices, session.exercises.map { it.row.exerciseId }.toSet(), onDismiss = { swap = null }) {
            vm.replace(id, it)
            swap = null
        }
    }
    if (notesOpen) SessionNotesDialog(session.row, vm) { notesOpen = false }
    if (confirmDiscard && session.row.discardable()) DiscardDialog(vm) { confirmDiscard = false }
    if (quickOpen && context != null) {
        val rest by vm.currentRest.collectAsState()
        QuickInputDialog(context, exercise.row.exerciseName, captured, rest, now, vm::changeCurrentRest) { quickOpen = false }
    }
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
        set.rir?.let { " · RIR $it" }.orEmpty()

@Composable
private fun ExerciseSheet(session: WorkoutUiState.Session, exercise: ExerciseUi, vm: WorkoutViewModel, notes: CoachNotesUiState,
                          close: () -> Unit, editSet: (SetRow) -> Unit, undoLastSet: (ExerciseUi) -> Unit,
                          noteDraft: String?, draftNote: (String) -> Unit, swap: () -> Unit, quickInput: () -> Unit) = LoggerBottomSheet(close) {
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
                                Text(formatSet(set) + set.rir?.let { " · RIR $it" }.orEmpty(), Modifier.weight(1f, fill = false),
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
    if (exercise.sets.isNotEmpty()) MenuItem(R.drawable.ic_delete, stringResource(R.string.undo_last_set), { undoLastSet(exercise) })
    else MenuItem(R.drawable.ic_swap, stringResource(R.string.swap_exercise), swap)
    val note = noteDraft ?: row.notes.orEmpty()
    var noteOpen by rememberSaveable(row.id) { mutableStateOf(note != row.notes.orEmpty()) }
    MenuItem(R.drawable.ic_notes, notesLabel(row.notes), { noteOpen = !noteOpen })
    if (noteOpen) Column(Side, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(note, draftNote, label = { Text(stringResource(R.string.exercise_notes)) }, modifier = Modifier.fillMaxWidth())
        OutlinedButton(onClick = { vm.saveExerciseNotes(row.id, note) }) { Text(stringResource(R.string.save_notes)) }
    }
    MenuItem(R.drawable.ic_notes, stringResource(R.string.quick_input), quickInput)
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
