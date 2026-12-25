package com.repknot.app

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.repknot.data.SetRow
import com.repknot.domain.LoadUnit
import com.repknot.domain.SetDelta
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/** Changed, unlogged values. They apply while the exercise still has [sets] sets in [unit]. */
private data class Draft(val sets: Int, val unit: LoadUnit, val values: LoggerValues)

/** A saved set loaded into the controls. [origin] detects a correction from elsewhere. */
private data class SetEdit(val setId: String, val origin: String, val values: LoggerValues)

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

/** Where a logger without saved state starts: a fresh screen or a restarted app. */
private fun openingPosition(session: WorkoutUiState.Session, overrides: Map<String, Int>): LoggerPosition {
    val sets = session.exercises.flatMap { it.sets }
    val newest = newestTimedSet(sets)
    val rest = restState(System.currentTimeMillis(), session.row.status, sets)
    return startPosition(newest?.id, newest?.sessionExerciseId, completions(session.exercises), rest?.elapsedS,
        targetOf(session, rest, overrides))
}

/** The effective target of the running rest, the same one the button counts to. */
private fun targetOf(session: WorkoutUiState.Session, rest: RestState?, overrides: Map<String, Int>): Int {
    val rested = session.exercises.firstOrNull { it.row.id == rest?.sessionExerciseId } ?: return 0
    return restTargetS(rested.row.exerciseId, rested.programRestS, overrides)
}

/** The in-progress workout: one screen with the table, the controls and the timer button. */
@Composable
fun LoggerScreen(session: WorkoutUiState.Session, vm: WorkoutViewModel, notes: CoachNotesUiState,
                 now: () -> Long, overrides: Map<String, Int>, openPast: (String) -> Unit, editWorkout: () -> Unit) {
    val exercises = session.exercises
    val completions = completions(exercises)
    val newest = newestTimedSet(exercises.flatMap { it.sets })
    // Used only when nothing was saved.
    val opening = remember { openingPosition(session, overrides) }
    var selected by rememberSaveable { mutableStateOf(opening.selected) }
    var held by rememberSaveable { mutableStateOf(opening.heldSetId) }
    var seenAt by rememberSaveable { mutableLongStateOf(newest?.loggedAt ?: 0L) }
    val selectedId = loggerSelection(selected, completions, newest?.sessionExerciseId)
    LaunchedEffect(selectedId) { selected = selectedId }
    val exercise = exercises.firstOrNull { it.row.id == selectedId }
    // The all-done screen keeps the last exercise's comparison.
    val shown = exercise ?: exercises.firstOrNull { it.row.id == newest?.sessionExerciseId } ?: exercises.lastOrNull()

    // A hold starts with the set that completes the exercise, in the same frame that shows the set.
    val fresh = newest?.takeIf { (it.loggedAt ?: 0L) > seenAt }
    val completing = fresh?.takeIf {
        it.sessionExerciseId == selectedId && holdFor(selectedId, selectedId, completions) != null
    }
    LaunchedEffect(fresh?.id) {
        val set = fresh ?: return@LaunchedEffect
        held = completing?.id
        seenAt = set.loggedAt ?: seenAt
    }
    val heldSetId = if (fresh != null) completing?.id else held
    val hold = holdFor(exercises.firstOrNull { e -> e.sets.any { it.id == heldSetId } }?.row?.id, selectedId, completions)
    val nextUp = exercises.firstOrNull { it.row.id == hold?.nextId }
    val allDone = exercise == null || hold != null && hold.nextId == null

    var drafts by rememberSaveable(stateSaver = draftsSaver) { mutableStateOf(emptyMap<String, Draft>()) }
    var edit by rememberSaveable(stateSaver = editSaver) { mutableStateOf<SetEdit?>(null) }
    var sheet by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val listOpen = rememberSaveable { mutableStateOf(false) }
    val list = remember(scope) { PullDownState(scope, listOpen) }
    val slide = remember(scope) { SlideState(scope) }
    var gesture by remember { mutableStateOf(false) }
    BackHandler(list.open) { list.settle(false) }
    var dialog by rememberSaveable { mutableStateOf<LoggerDialog?>(null) }
    var swap by rememberSaveable { mutableStateOf<String?>(null) }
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

    // Any move by hand ends a hold for good.
    fun move(id: String) { held = null; selected = id }
    fun neighbour(delta: Int) =
        exercises.getOrNull(exercises.indexOfFirst { it.row.id == shown?.row?.id } + delta)
    fun step(delta: Int) { neighbour(delta)?.let { move(it.row.id) } }
    fun startEdit(set: SetRow) {
        edit = SetEdit(set.id, origin(set), setValues(set))
        sheet = false
        if (set.sessionExerciseId != selectedId) move(set.sessionExerciseId)
    }
    fun restore(target: ExerciseUi, sets: Int, setUnit: LoadUnit, old: LoggerValues) {
        drafts = drafts + (draftKey(target) to Draft(sets, setUnit, old))
    }
    fun undo(last: LoggedSet) {
        val target = exercises.firstOrNull { it.row.id == last.sessionExerciseId } ?: return
        restore(target, last.setsBefore, last.unit, last.values)
        move(target.row.id)
        edit = null
        vm.undoLogged(last)
    }
    fun undoLastSet(target: ExerciseUi) {
        val set = target.sets.lastOrNull() ?: return
        restore(target, target.sets.size - 1, unitOf(set.unit) ?: target.suggestion.unit, setValues(set))
        vm.deleteSet(set.id)
        sheet = false
        move(target.row.id)
    }
    fun log() {
        val target = exercise ?: return
        val set = editing
        // Nothing to write; a save that changes nothing would never end the edit.
        if (set != null && set.rir != null && values == setValues(set)) { edit = null; return }
        vm.logSet(target.row.id, set?.id, values.load, unit, values.reps, values.rir.toString())
    }

    // The hold opens the next exercise by itself at the rest target, once nothing is open over it.
    val blocked = sheet || list.open || gesture || dialog != null || swap != null || confirmFinish || typing != null || edit != null
    LaunchedEffect(hold, blocked, overrides, exercises) {
        val next = hold?.nextId ?: return@LaunchedEffect
        if (blocked) return@LaunchedEffect
        snapshotFlow {
            val rest = restState(now(), session.row.status, exercises.flatMap { it.sets })
            shouldSwitch(hold, rest?.elapsedS, targetOf(session, rest, overrides), blocked = false)
        }.first { it }
        move(next)
    }

    val goingOn = nextUp?.takeIf { editing == null }
    val finishing = allDone && editing == null
    val action = when {
        editing != null -> "update:${editing.id}"
        goingOn != null -> "go:${goingOn.row.id}"
        finishing -> "finish"
        else -> "log:${exercise?.row?.id}:${exercise?.sets?.size}"
    }
    val guard = remember { ActionGuard(action) }
    SideEffect { guard.show(action, SystemClock.uptimeMillis()) }
    fun primary() {
        if (!guard.tap(SystemClock.uptimeMillis())) return
        when {
            goingOn != null -> move(goingOn.row.id)
            finishing -> confirmFinish = true
            else -> log()
        }
    }

    val error by vm.error.collectAsState()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Too short for everything at once (landscape, split screen): the whole column scrolls.
        val short = maxHeight < 600.dp
        val pageScroll = rememberScrollState()
        Column(Modifier.fillMaxSize()
            .then(if (list.open) Modifier.clearAndSetSemantics {} else Modifier)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            // Room for the progress line, which is drawn above the list so it stays put while that slides out.
            .padding(start = 18.dp, top = 44.dp, end = 18.dp)
            .then(if (short) Modifier.verticalScroll(pageScroll) else Modifier)) {
            val tableScroll = key(shown?.row?.id) { rememberScrollState() }
            Column((if (short) Modifier.height(280.dp) else Modifier.weight(1f)).fillMaxWidth()
                .loggerGestures(slide, list, canPull = { tableScroll.value == 0 && pageScroll.value == 0 }, has = { neighbour(it) != null },
                    step = { step(it) }) { gesture = it }) {
            Column(Modifier.fillMaxSize().graphicsLayer {
                translationX = slide.offset
                alpha = 1f - minOf(0.6f, abs(slide.offset) / 400.dp.toPx())
            }) {
            if (shown != null) {
                val count = shown.sets.size
                val planned = shown.row.plannedSets ?: 0
                val end = when {
                    editing != null -> HeaderEnd.Editing(shown.sets.indexOfFirst { it.id == editing.id } + 1) { edit = null }
                    undoable != null -> HeaderEnd.Undo { undo(undoable) }
                    else -> HeaderEnd.Counter(when {
                        planned in 1..count || allDone -> stringResource(R.string.sets_done)
                        planned <= 0 -> stringResource(R.string.set_number, count + 1)
                        else -> stringResource(R.string.set_of, count + 1, planned)
                    })
                }
                LoggerHeader(shown.row.exerciseName, session.row.light, end, next = { step(1) }, previous = { step(-1) }) {
                    sheet = true
                }
                notes.activeItemsFor(shown.row.exerciseId).firstOrNull()?.let { note -> CoachLine(note.text.trim()) { sheet = true } }
            }
            error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            if (shown != null) key(shown.row.id) {
                val row = when {
                    editing != null -> shown.sets.indexOfFirst { it.id == editing.id }
                    goingOn != null || finishing -> null
                    else -> shown.sets.size
                }
                LoggerTableView(remember(shown) { loggerTable(shown) }, lastAge(shown.previousOn, LocalDate.now()), row,
                    tableScroll, Modifier.weight(1f))
            } else Spacer(Modifier.weight(1f))
            }
            }
            Box(Modifier.padding(vertical = 8.dp)) {
                when {
                    goingOn != null -> UpNext(goingOn, upcoming(hold!!.exerciseId, completions).drop(1)
                        .mapNotNull { id -> exercises.firstOrNull { it.row.id == id }?.row?.exerciseName })
                    finishing || exercise == null -> AllSetsDone()
                    else -> ValueControls(exercise, values, unit, draft != null || editing != null, prefill, editing,
                        change = { change(it) }) { typing = it }
                }
            }
            RestButton(when {
                editing != null -> stringResource(R.string.update_set)
                goingOn != null -> stringResource(R.string.go_to, goingOn.row.exerciseName)
                finishing || exercise == null -> stringResource(R.string.finish_workout)
                else -> stringResource(R.string.log_set_number, exercise.sets.size + 1)
            }, timed = !finishing, session, now, overrides, onClick = { primary() })
            Spacer(Modifier.height(bottomStrip()))
        }
        ExerciseList(list, remember(exercises, selectedId) { exerciseListRows(exercises, selectedId) }, session, vm,
            choose = { move(it); list.settle(false) },
            editWorkout = { list.settle(false); editWorkout() },
            finish = { list.settle(false); confirmFinish = true },
            discard = { list.settle(false); dialog = LoggerDialog.DISCARD })
        ProgressLine(session, selectedId, now, open = { list.settle(!list.open) }, modifier = Modifier
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = 18.dp))
    }

    typing?.let { field ->
        if (exercise != null) TypeField(field, exercise, values, unit, editing, dismiss = { typing = null }, change = { change(it) })
    }
    LoggerSheets(sheet, session, shown, vm, notes, now, close = { sheet = false },
        editSet = { startEdit(it) }, undoLastSet = { undoLastSet(it) },
        // Closed on the way, so Back returns to the logger itself.
        openPast = { sheet = false; openPast(it) },
        dialog = dialog, show = { dialog = it }, swap = swap, swapping = { swap = it })
    if (confirmFinish) FinishDialog(session, vm) { confirmFinish = false }
}

/** Free room under the button, so nothing there is swiped by accident when switching apps. */
@Composable
private fun bottomStrip(): Dp = maxOf(24.dp,
    WindowInsets.mandatorySystemGestures.asPaddingValues().calculateBottomPadding(),
    WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding())
