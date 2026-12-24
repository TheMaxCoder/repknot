package com.repknot.app

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.repknot.app.ui.RestWave
import com.repknot.app.ui.coachNoteStyle
import com.repknot.app.ui.theme.DeltaDown
import com.repknot.app.ui.theme.DeltaUp
import com.repknot.app.ui.theme.RestOvertime
import com.repknot.data.SetRow
import com.repknot.domain.LoadUnit
import com.repknot.domain.SetDelta

/** Changed, unlogged values. They apply while the exercise still has [sets] sets in [unit]. */
private data class Draft(val sets: Int, val unit: LoadUnit, val values: LoggerValues)

/** A saved set loaded into the controls. [origin] detects a correction from elsewhere. */
private data class SetEdit(val setId: String, val origin: String, val values: LoggerValues)

private enum class Field { REPS, LOAD, RIR }

/** Keyed by exercise, so a replacement (same row, another exercise) does not inherit a draft (F030). */
private fun draftKey(exercise: ExerciseUi) = "${exercise.row.id}/${exercise.row.exerciseId}"

private val draftsSaver = listSaver<Map<String, Draft>, String>(
    save = { map -> map.flatMap { (key, d) -> listOf(key, d.sets.toString(), d.unit.name, d.values.load, d.values.reps, d.values.rir.toString()) } },
    restore = { list -> list.chunked(6).associate { it[0] to Draft(it[1].toInt(), LoadUnit.valueOf(it[2]), LoggerValues(it[3], it[4], it[5].toInt())) } },
)

private val editSaver = Saver<SetEdit?, List<String>>(
    save = { edit -> edit?.let { listOf(it.setId, it.origin, it.values.load, it.values.reps, it.values.rir.toString()) } },
    restore = { SetEdit(it[0], it[1], LoggerValues(it[2], it[3], it[4].toInt())) },
)

private fun origin(set: SetRow) = "${set.load}|${set.reps}|${set.rir}"

private fun setValues(set: SetRow) =
    LoggerValues(set.load?.let(::loggerNumber).orEmpty(), set.reps?.let(::loggerNumber).orEmpty(), set.rir ?: 1)

private fun completions(exercises: List<ExerciseUi>) =
    exercises.map { ExerciseCompletion(it.row.id, it.row.plannedSets, it.sets.size) }

/** The in-progress workout: one screen with the table, the rest clock and wave, and the controls. */
@Composable
fun LoggerScreen(session: WorkoutUiState.Session, vm: WorkoutViewModel, notes: CoachNotesUiState,
                 now: () -> Long, overrides: Map<String, Int>, editWorkout: () -> Unit) {
    val exercises = session.exercises
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val newest = newestTimedSet(exercises.flatMap { it.sets })?.sessionExerciseId
    val selectedId = loggerSelection(selected, completions(exercises), newest)
    LaunchedEffect(selectedId) { selected = selectedId }
    val exercise = exercises.firstOrNull { it.row.id == selectedId }
    val allDone = exercise == null
    // The all-done screen keeps the last exercise's name, which opens its sheet.
    val shown = exercise ?: exercises.firstOrNull { it.row.id == newest } ?: exercises.lastOrNull()

    var drafts by rememberSaveable(stateSaver = draftsSaver) { mutableStateOf(emptyMap<String, Draft>()) }
    var edit by rememberSaveable(stateSaver = editSaver) { mutableStateOf<SetEdit?>(null) }
    var dismissedCues by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var sheet by rememberSaveable { mutableStateOf<LoggerSheet?>(null) }
    var confirmFinish by rememberSaveable { mutableStateOf(false) }
    var typing by rememberSaveable { mutableStateOf<Field?>(null) }

    // A draft does not follow a replaced or removed exercise.
    LaunchedEffect(exercises.map(::draftKey)) {
        val keys = exercises.map(::draftKey).toSet()
        if (drafts.keys.any { it !in keys }) drafts = drafts.filterKeys { it in keys }
    }
    // Only a correction, deletion or Cancel ends an edit, never a timer write (F031).
    val editedSet = edit?.let { e -> exercises.flatMap { it.sets }.firstOrNull { it.id == e.setId } }
    LaunchedEffect(editedSet?.let(::origin), edit?.setId) {
        val current = edit ?: return@LaunchedEffect
        if (editedSet == null || origin(editedSet) != current.origin) edit = null
    }

    val logged by vm.logged.collectAsState()
    var handled by rememberSaveable { mutableStateOf<String?>(null) }
    val undoable = logged?.takeIf { last -> exercises.any { e -> e.sets.any { it.id == last.setId } } }
    LaunchedEffect(undoable?.setId) {
        val last = undoable ?: return@LaunchedEffect
        if (handled == last.setId) return@LaunchedEffect
        handled = last.setId
        val source = exercises.firstOrNull { it.row.id == last.sessionExerciseId } ?: return@LaunchedEffect
        drafts = drafts - draftKey(source)
        if (selected == last.sessionExerciseId) selected = afterLog(last.sessionExerciseId, completions(exercises))
    }

    val editing = editedSet?.takeIf { set -> exercise?.sets?.any { it.id == set.id } == true }
    val unit = editing?.let { unitOf(it.unit) } ?: exercise?.suggestion?.unit ?: LoadUnit.KG
    val prefill = exercise?.let { prefillValues(it.suggestion) } ?: LoggerValues("", "", 1)
    val draft = exercise?.let { e -> drafts[draftKey(e)]?.takeIf { it.sets == e.sets.size && it.unit == e.suggestion.unit } }
    val values = if (editing != null) edit!!.values else draft?.values ?: prefill
    fun change(next: LoggerValues) {
        val target = exercise ?: return
        if (editing != null) edit = edit?.copy(values = next)
        else drafts = drafts + (draftKey(target) to Draft(target.sets.size, target.suggestion.unit, next))
    }

    fun open(id: String) { selected = id; sheet = null }
    fun startEdit(set: SetRow) {
        edit = SetEdit(set.id, origin(set), setValues(set))
        open(set.sessionExerciseId)  // the all-done screen has no exercise open
    }
    fun restore(target: ExerciseUi, sets: Int, setUnit: LoadUnit, old: LoggerValues) {
        drafts = drafts + (draftKey(target) to Draft(sets, setUnit, old))
    }
    fun undo(last: LoggedSet) {
        val target = exercises.firstOrNull { it.row.id == last.sessionExerciseId } ?: return
        restore(target, last.setsBefore, last.unit, last.values)
        selected = target.row.id
        edit = null
        vm.undoLogged(last)
    }
    fun undoLastSet(target: ExerciseUi) {
        val set = target.sets.lastOrNull() ?: return
        restore(target, target.sets.size - 1, unitOf(set.unit) ?: target.suggestion.unit, setValues(set))
        vm.deleteSet(set.id)
        open(target.row.id)
    }
    fun log() {
        val target = exercise ?: return
        val set = editing
        // Nothing to write; a save that changes nothing would never end the edit.
        if (set != null && set.rir != null && values == setValues(set)) { edit = null; return }
        vm.logSet(target.row.id, set?.id, values.load, unit, values.reps, values.rir.toString())
    }

    // The button changes meaning in place (Update set, Log set, Finish workout), so the second half
    // of a double tap must not reach the next one.
    var lastTap by remember { mutableLongStateOf(0L) }
    fun primary() {
        val at = SystemClock.uptimeMillis()
        if (at - lastTap < LOG_SETTLE_MS) return
        lastTap = at
        if (allDone) confirmFinish = true else log()
    }

    val error by vm.error.collectAsState()
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        LoggerWave(session, allDone, now, overrides)
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 18.dp)) {
            if (shown != null) Header(shown, session.row.light, editing?.let { set -> shown.sets.indexOfFirst { it.id == set.id } },
                allDone, undo = undoable?.let { last -> { undo(last) } }, cancelEdit = { edit = null }) { sheet = LoggerSheet.EXERCISE }
            if (exercise != null) OverviewTable(remember(exercise) { loggerTable(exercise) })
            error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            // Only this part scrolls when a small screen or large font cannot fit everything.
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight),
                    verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier)
                    if (exercise == null) AllDone(exercises.sumOf { it.sets.size })
                    else Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        NoteLine(exercise, notes, exercise.row.id in dismissedCues,
                            dismiss = { dismissedCues = dismissedCues + exercise.row.id }) { sheet = LoggerSheet.EXERCISE }
                        RestClock(session, exercise.row.id, vm, now, overrides)
                    }
                    if (exercise == null) Spacer(Modifier)
                    else Controls(exercise, values, unit, draft != null || editing != null, prefill, editing,
                        change = ::change) { typing = it }
                }
            }
            Button(onClick = ::primary,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 60.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    contentColor = MaterialTheme.colorScheme.primaryContainer)) {
                Text(when {
                    exercise == null -> stringResource(R.string.finish_workout)
                    editing != null -> stringResource(R.string.update_set)
                    else -> stringResource(R.string.log_set_number, exercise.sets.size + 1)
                }, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            }
            WorkoutLine(session, selectedId, now, step = { delta ->
                val index = exercises.indexOfFirst { it.row.id == shown?.row?.id }
                exercises.getOrNull(index + delta)?.let { selected = it.row.id }
            }) { sheet = LoggerSheet.WORKOUT }
        }
    }

    typing?.let { field ->
        if (exercise != null) TypeField(field, exercise, values, unit, editing, dismiss = { typing = null }, change = ::change)
    }
    LoggerSheets(sheet, session, shown, selectedId, vm, notes, now, close = { sheet = null }, open = ::open,
        editSet = ::startEdit, undoLastSet = ::undoLastSet, editWorkout = editWorkout) { confirmFinish = true }
    if (confirmFinish) FinishDialog(session, vm) { confirmFinish = false }
}

@Composable
private fun LoggerWave(session: WorkoutUiState.Session, allDone: Boolean, now: () -> Long, overrides: Map<String, Int>) {
    // Read the clock only here and in the clock itself, so the rest of the screen does not tick.
    val rest = if (allDone) null else restState(now(), session.row.status, session.exercises.flatMap { it.sets })
    val rested = session.exercises.firstOrNull { it.row.id == rest?.sessionExerciseId }
    val target = rested?.let { restTargetS(it.row.exerciseId, it.programRestS, overrides) }
    RestWave(
        progress = { if (allDone) 1f else if (rest != null && target != null) restProgress(rest.elapsedS, target) else 0f },
        full = { allDone || rest != null && target != null && rest.elapsedS >= target },
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun RestClock(session: WorkoutUiState.Session, shownId: String, vm: WorkoutViewModel, now: () -> Long, overrides: Map<String, Int>) {
    val rest = restState(now(), session.row.status, session.exercises.flatMap { it.sets }) ?: return
    val rested = session.exercises.firstOrNull { it.row.id == rest.sessionExerciseId } ?: return
    val target = restTargetS(rested.row.exerciseId, rested.programRestS, overrides)
    val over = rest.elapsedS >= target
    val color = if (over) RestOvertime else MaterialTheme.colorScheme.onSurface
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(restText(rest.elapsedS), fontSize = displaySize(44), lineHeight = displaySize(52), fontWeight = FontWeight.Light, color = color)
        val dim = if (over) RestOvertime else MaterialTheme.colorScheme.onSurfaceVariant
        Row(Modifier.clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button,
            onClickLabel = stringResource(R.string.rest_target_change)) { vm.toggleRestTarget(rested.row.exerciseId, rested.programRestS) }
            .heightIn(min = 48.dp).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_bell), contentDescription = null, Modifier.size(16.dp), tint = dim)
            val label = if (over) stringResource(R.string.rest_over, restText(rest.elapsedS - target))
                else stringResource(R.string.rest_target, restText(target.toLong()))
            // After auto-advance the rest, and the target a tap changes, belong to another exercise.
            Text(if (rested.row.id == shownId) label else stringResource(R.string.rest_of_exercise, rested.row.exerciseName, label),
                color = dim, fontSize = 14.sp, maxLines = 2, textAlign = TextAlign.Center)
        }
    }
}

/** One quiet line until the exercise's first set: the coach note, else the earlier-sessions comparison. */
@Composable
private fun NoteLine(exercise: ExerciseUi, notes: CoachNotesUiState, cueDismissed: Boolean, dismiss: () -> Unit, open: () -> Unit) {
    if (exercise.sets.isNotEmpty()) return
    val active = notes.activeItemsFor(exercise.row.exerciseId)
    val note = active.firstOrNull()
    if (note != null) {
        val style = coachNoteStyle(note.kind)
        Row(Modifier.clickable(role = Role.Button, onClick = open).heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(style.icon), stringResource(style.label), Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(note.text, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val cue = visibleExerciseCue(exercise.cue, active, cueDismissed) ?: return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.exercise_cue, loggerNumber(cue.load), cue.unit.name.lowercase(),
            cue.earlierReps, cue.laterReps), Modifier.weight(1f), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val label = stringResource(R.string.dismiss_exercise_cue)
        IconButton(onClick = dismiss, modifier = Modifier.semantics { contentDescription = label }) {
            Text("×", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AllDone(sets: Int) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Text(sets.toString(), fontSize = displaySize(132), lineHeight = displaySize(136), fontWeight = FontWeight.Medium)
        Text(stringResource(R.string.sets_all_done), fontSize = 19.sp)
    }
}

@Composable
private fun Header(exercise: ExerciseUi, light: Boolean, editingIndex: Int?, allDone: Boolean, undo: (() -> Unit)?,
                   cancelEdit: () -> Unit, open: () -> Unit) {
    val name = exercise.row.exerciseName
    val description = stringResource(R.string.exercise_details, name)
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.weight(1f).heightIn(min = 48.dp).clickable(role = Role.Button, onClick = open)
            .clearAndSetSemantics { contentDescription = description }, verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f, fill = false), fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Icon(painterResource(R.drawable.ic_expand_more), contentDescription = null, Modifier.padding(start = 4.dp).size(22.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(Modifier.heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            val planned = exercise.row.plannedSets ?: 0
            val count = exercise.sets.size
            val dim = MaterialTheme.colorScheme.onSurfaceVariant
            if (light) Text(stringResource(R.string.light_day), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary)
            val link: @Composable (String, () -> Unit) -> Unit = { text, action ->
                Text(text, Modifier.clickable(role = Role.Button, onClick = action).heightIn(min = 44.dp)
                    .wrapContentHeight().padding(start = 12.dp), fontSize = 16.sp, textDecoration = TextDecoration.Underline)
            }
            when {
                editingIndex != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.editing_set, editingIndex + 1), fontSize = 15.sp, color = dim)
                    link(stringResource(R.string.cancel), cancelEdit)
                }
                undo != null -> link(stringResource(R.string.undo), undo)
                !allDone -> Text(when {
                    planned <= 0 -> stringResource(R.string.set_number, count + 1)
                    count >= planned -> stringResource(R.string.extra_set)
                    else -> stringResource(R.string.set_of, count + 1, planned)
                }, fontSize = 15.sp, color = dim)
            }
        }
    }
}

private const val LABEL_WEIGHT = 0.20f
private const val REPS_WEIGHT = 0.32f
private const val RIR_WEIGHT = 0.28f
private const val LOAD_WEIGHT = 0.20f

@Composable
private fun OverviewTable(table: LoggerTable) {
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val height = (29 * scale).dp
    val size = when { table.slots > 4 -> 13.sp; table.slots > 3 -> 14.5.sp; else -> 16.sp }
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val line = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val divided = Modifier.fillMaxHeight().drawBehind { drawLine(line, Offset.Zero, Offset(0f, this.size.height), 1.dp.toPx()) }

    @Composable
    fun values(label: String, labelColor: Color, height: androidx.compose.ui.unit.Dp, spoken: String?,
               reps: @Composable () -> Unit, rir: @Composable () -> Unit, load: @Composable () -> Unit) {
        Row(Modifier.fillMaxWidth().height(height).clearAndSetSemantics { spoken?.let { contentDescription = it } },
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(LABEL_WEIGHT)) { Fit(label, 15.sp, labelColor, TextAlign.Start) }
            Box(Modifier.weight(REPS_WEIGHT), contentAlignment = Alignment.Center) { reps() }
            Box(Modifier.weight(RIR_WEIGHT).then(divided), contentAlignment = Alignment.Center) { rir() }
            Box(Modifier.weight(LOAD_WEIGHT).then(divided).padding(start = 4.dp), contentAlignment = Alignment.CenterEnd) { load() }
        }
    }

    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        values("", dim, (25 * scale).dp, null,
            { Fit(stringResource(R.string.label_reps), 14.sp, dim) },
            { Fit(stringResource(R.string.label_rir), 14.sp, dim) },
            { Fit(if (table.unit == "Load") stringResource(R.string.table_load) else table.unit, 14.sp, dim, TextAlign.End) })
        val text = MaterialTheme.colorScheme.onSurface
        values(stringResource(R.string.preview_plan), dim, height, table.plan.spoken,
            { Fit(table.plan.reps, 16.sp, text) }, { Fit(table.plan.rir, 16.sp, text) },
            { Fit(table.plan.load, 16.sp, text, TextAlign.End) })
        val last = table.last
        if (last == null) Row(Modifier.fillMaxWidth().height(height), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(LABEL_WEIGHT)) { Fit(stringResource(R.string.preview_last), 15.sp, dim, TextAlign.Start) }
            Box(Modifier.weight(1f - LABEL_WEIGHT), contentAlignment = Alignment.Center) {
                Fit(stringResource(R.string.no_previous_session), 14.sp, dim)
            }
        } else values(stringResource(R.string.preview_last), dim, height, last.spoken,
            { Series(last.reps, size, dim) }, { Series(last.rir.map(::LoggerCell), size, dim) },
            { Loads(last.loads, dim, FontWeight.Normal) })
        values(stringResource(R.string.table_today), text, height, table.today.spoken,
            { Series(table.today.reps, size, text, FontWeight.SemiBold) },
            { Series(table.today.rir.map(::LoggerCell), size, text, FontWeight.SemiBold) },
            { Loads(table.today.loads, text, FontWeight.SemiBold) })
    }
}

/** Table text never clips: it shrinks to its cell. */
@Composable
private fun Fit(text: String, size: TextUnit, color: Color, align: TextAlign = TextAlign.Center,
                weight: FontWeight = FontWeight.Normal, lines: Int = 1, fill: Boolean = true) {
    Text(text, if (fill) Modifier.fillMaxWidth() else Modifier, color = color, textAlign = align, fontWeight = weight, maxLines = lines,
        softWrap = lines > 1, lineHeight = androidx.compose.ui.unit.TextUnit(1.15f, androidx.compose.ui.unit.TextUnitType.Em),
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = size, stepSize = 0.5.sp))
}

@Composable
private fun Loads(loads: List<String>, color: Color, weight: FontWeight) =
    Fit(loads.joinToString(" / "), 16.sp, color, TextAlign.End, weight, lines = when { loads.size > 4 -> 3; loads.size > 1 -> 2; else -> 1 })

/** One slot per set, so position n lines up between rows. */
@Composable
private fun Series(cells: List<LoggerCell>, size: TextUnit, color: Color, weight: FontWeight = FontWeight.Normal) {
    Row(Modifier.fillMaxSize().padding(horizontal = if (cells.size > 3) 2.dp else 6.dp), verticalAlignment = Alignment.CenterVertically) {
        cells.forEach { cell ->
            val empty = cell.text == "–"
            val tone = when {
                empty -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                cell.delta == SetDelta.UP -> DeltaUp
                cell.delta == SetDelta.DOWN -> DeltaDown
                else -> color
            }
            val mark = when (cell.delta) { SetDelta.UP -> "↑"; SetDelta.DOWN -> "↓"; else -> null }
            Marked(Modifier.weight(1f),
                number = { Fit(cell.text, size, tone, weight = if (empty) FontWeight.Normal else weight, fill = false) },
                mark = mark?.let { { Text(it, color = tone, fontSize = size * 0.8f, maxLines = 1) } })
        }
    }
}

/** The number stays centred in its slot, with the mark just after it where there is room. */
@Composable
private fun Marked(modifier: Modifier, number: @Composable () -> Unit, mark: (@Composable () -> Unit)?) {
    Layout({ Box { number() }; if (mark != null) Box { mark() } }, modifier) { measurables, constraints ->
        val width = constraints.maxWidth
        val arrow = measurables.getOrNull(1)?.measure(Constraints())
        val room = (width - (arrow?.width ?: 0)).coerceAtLeast(0)
        val placed = measurables[0].measure(Constraints(maxWidth = room))
        val height = maxOf(placed.height, arrow?.height ?: 0)
        layout(width, height) {
            val x = ((width - placed.width) / 2).coerceAtMost(room - placed.width).coerceAtLeast(0)
            placed.place(x, (height - placed.height) / 2)
            arrow?.place(x + placed.width, (height - arrow.height) / 2)
        }
    }
}

@Composable
private fun Controls(exercise: ExerciseUi, values: LoggerValues, unit: LoadUnit, changed: Boolean, prefill: LoggerValues,
                     editing: SetRow?, change: (LoggerValues) -> Unit, type: (Field) -> Unit) {
    val index = editing?.let { set -> exercise.sets.indexOfFirst { it.id == set.id } } ?: exercise.sets.size
    // An untouched prefill previews nothing.
    val delta = if (changed && (editing != null || values != prefill))
        draftDelta(values, unit, index, exercise.comparison) else SetDelta.NONE
    val reps = stringResource(if (values.reps == "1") R.string.unit_rep else R.string.unit_reps)
    val rirMax = maxOf(10, editing?.rir ?: 0)
    fun spoken(value: String, name: String) = "$value $name"
    Column(Modifier.fillMaxWidth()) {
        val repsField = stringResource(R.string.field_reps)
        LoggerControl(ControlSpec(values.reps, reps,
            if (values.reps.isEmpty()) stringResource(R.string.no_value, repsField) else spoken(values.reps, reps),
            stringResource(R.string.more_reps), stringResource(R.string.less_reps), stringResource(R.string.type_value, repsField),
            step = ::stepReps, set = { change(values.copy(reps = it)) }, type = { type(Field.REPS) }),
            big = true, Modifier.fillMaxWidth().height(if (LocalDensity.current.fontScale > 1f) 86.dp else 82.dp), delta)
        Row(Modifier.fillMaxWidth().height(76.dp)) {
            if (unit != LoadUnit.BODYWEIGHT) {
                val name = editing?.takeIf { it.unit == null }?.let { stringResource(R.string.table_load) } ?: unitLabel(unit)
                val field = stringResource(R.string.field_weight)
                LoggerControl(ControlSpec(values.load, name,
                    if (values.load.isEmpty()) stringResource(R.string.no_value, field) else spoken(values.load, name),
                    stringResource(R.string.more_weight), stringResource(R.string.less_weight), stringResource(R.string.type_value, field),
                    step = { from, steps -> stepLoadText(from, steps, exercise.knownLoads[unit].orEmpty(), unit) },
                    set = { change(values.copy(load = it)) }, type = { type(Field.LOAD) }),
                    big = false, Modifier.weight(1f).fillMaxHeight())
                VerticalDivider(Modifier.padding(vertical = 18.dp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f))
            }
            val rir = stringResource(R.string.field_rir)
            LoggerControl(ControlSpec(values.rir.toString(), rir, "$rir ${values.rir}",
                stringResource(R.string.more_rir), stringResource(R.string.less_rir), stringResource(R.string.type_value, rir),
                step = { from, steps -> stepRir(from.toInt(), steps, rirMax).toString() },
                set = { change(values.copy(rir = it.toInt())) }, type = { type(Field.RIR) }),
                big = false, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun TypeField(field: Field, exercise: ExerciseUi, values: LoggerValues, unit: LoadUnit, editing: SetRow?,
                      dismiss: () -> Unit, change: (LoggerValues) -> Unit) {
    val rirMax = maxOf(10, editing?.rir ?: 0)
    when (field) {
        Field.REPS -> TypeValueDialog(stringResource(R.string.title_reps), values.reps, decimal = true,
            accept = { parseSetInput("", LoadUnit.BODYWEIGHT, it, "")?.let { input -> loggerNumber(input.reps) } },
            dismiss) { change(values.copy(reps = it)) }
        Field.LOAD -> TypeValueDialog(stringResource(R.string.title_weight, unitLabel(unit)), values.load, decimal = true,
            accept = { parseSetInput(it, unit, "1", "")?.load?.let(::loggerNumber) }, dismiss) { change(values.copy(load = it)) }
        Field.RIR -> TypeValueDialog(stringResource(R.string.title_rir, rirMax), values.rir.toString(), decimal = false,
            accept = { text -> text.trim().toIntOrNull()?.takeIf { it in 0..rirMax }?.toString() },
            dismiss) { change(values.copy(rir = it.toInt())) }
    }
}

/** One segment per exercise, the current one split by set, then the elapsed time. */
@Composable
private fun WorkoutLine(session: WorkoutUiState.Session, currentId: String?, now: () -> Long, step: (Int) -> Unit, open: () -> Unit) {
    val latestStep by rememberUpdatedState(step)
    val description = stringResource(R.string.show_all_exercises)
    val index = session.exercises.indexOfFirst { it.row.id == currentId }
    val position = if (index < 0) "" else stringResource(R.string.workout_position, index + 1, session.exercises.size)
    val next = stringResource(R.string.next_exercise_action)
    val previous = stringResource(R.string.previous_exercise_action)
    Row(Modifier.fillMaxWidth().height(52.dp).systemGestureExclusion()
        .semantics {
            contentDescription = description
            stateDescription = position
            customActions = listOf(CustomAccessibilityAction(next) { latestStep(1); true },
                CustomAccessibilityAction(previous) { latestStep(-1); true })
        }
        .clickable(role = Role.Button, onClick = open)
        .pointerInput(Unit) {
            var total = 0f
            detectHorizontalDragGestures(onDragStart = { total = 0f }, onDragEnd = {
                if (kotlin.math.abs(total) > 48.dp.toPx()) latestStep(if (total < 0) 1 else -1)
            }) { change, amount -> total += amount; change.consume() }
        }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        session.exercises.forEach { exercise ->
            val done = exercise.sets.size
            if (exercise.row.id == currentId) SetSegments(done, exercise.row.plannedSets, Modifier.weight(2.8f), 12)
            else Segment(done.toFloat() / (exercise.row.plannedSets?.takeIf { it > 0 } ?: 1), Modifier.weight(1f), 6)
        }
        LineTime(session, now)
    }
}

@Composable
private fun LineTime(session: WorkoutUiState.Session, now: () -> Long) {
    Text(elapsedWorkoutText(session.row.startedAt, now(), session.row.status).orEmpty(),
        Modifier.padding(start = 8.dp).widthIn(min = 48.dp), textAlign = TextAlign.End, fontSize = 15.sp, maxLines = 1)
}

@Composable
internal fun SetSegments(done: Int, planned: Int?, modifier: Modifier, height: Int) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(maxOf(planned ?: 0, done, 1)) { Segment(if (it < done) 1f else 0f, Modifier.weight(1f), height) }
    }
}

@Composable
private fun Segment(fraction: Float, modifier: Modifier, height: Int) {
    Box(modifier.height(height.dp).clip(RoundedCornerShape(height.dp / 2))
        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).background(MaterialTheme.colorScheme.primary))
    }
}
