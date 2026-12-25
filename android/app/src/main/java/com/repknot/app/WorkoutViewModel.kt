package com.repknot.app

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.repknot.data.*
import com.repknot.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneOffset
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

sealed interface WorkoutUiState {
    data object Loading : WorkoutUiState
    data object NoProgram : WorkoutUiState
    data class Today(val programId: String, val programName: String, val suggested: ProgramWorkout, val workouts: List<ProgramWorkout>) : WorkoutUiState
    data class Session(val row: SessionRow, val exercises: List<ExerciseUi>, val choices: List<ExerciseRow>) : WorkoutUiState
    /** A workout looked at before starting it; nothing is stored until `start`. */
    data class Preview(val programName: String, val workout: ProgramWorkout, val suggested: Boolean,
                       val exercises: List<PreviewExerciseUi>, val rows: List<SessionExerciseRow> = emptyList(),
                       val choices: List<ExerciseRow> = emptyList(),
                       val limits: List<Int> = emptyList(), val selected: Int? = null,
                       val estimate: TimePlan? = null) : WorkoutUiState
}
data class ExerciseUi(val row: SessionExerciseRow, val sets: List<SetRow>, val previous: Prefill, val suggestion: SetSuggestion, val previousOn: LocalDate?, val target: TodayTarget?, val deltas: List<SetDelta>, val programRestS: Int?,
    val cue: ExerciseCue? = null,
    /** Per unit: every load recorded for this exercise, and last time's sets to compare with. */
    val knownLoads: Map<LoadUnit, List<Double>> = emptyMap(),
    val comparison: Map<LoadUnit, List<PastSet>> = emptyMap())
/** A new set once it is stored and on screen, with what the controls held: for advance and Undo. */
data class LoggedSet(val setId: String, val sessionExerciseId: String, val setsBefore: Int, val unit: LoadUnit,
    val values: LoggerValues)
/** Log taps are ignored this long after a set appears, so a double tap cannot log into the next exercise. */
internal const val LOG_SETTLE_MS = 400L
private const val UNDO_MS = 7_000L
data class SetSuggestion(val load: Double?, val unit: LoadUnit, val reps: Double?)
data class PreviewExerciseUi(val prescription: Prescription, val previous: Prefill, val previousOn: LocalDate?, val target: TodayTarget?)

private fun previousDate(previous: Prefill, history: List<PastSession>): LocalDate? =
    (previous as? Prefill.Previous)?.let { p -> history.firstOrNull { it.id == p.sessionId }?.finishedAtMillis }
        ?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }

/** Preview of one program workout with previous values; null if the key is not in the program. */
fun previewState(program: Program, programName: String?, workoutKey: String, history: List<PastSession>,
                 draft: List<SessionExerciseRow>? = null, choices: List<ExerciseRow> = emptyList()): WorkoutUiState.Preview? {
    val workout = program.workouts.firstOrNull { it.key == workoutKey } ?: return null
    return WorkoutUiState.Preview(programName ?: "Program", workout, todaysWorkout(program, history).key == workoutKey,
        if (draft == null) workout.exercises.sortedBy { it.position }.map {
            val previous = prefill(it, history)
            PreviewExerciseUi(it, previous, previousDate(previous, history), todayTarget(it, history))
        } else draft.map { row ->
            val prescription = inputPrescription(row, choices.associateBy { it.id })
            val previous = prefill(prescription, history)
            PreviewExerciseUi(prescription, previous, previousDate(previous, history),
                if (row.substitutedFor != null) null else todayTarget(prescription, history))
        }, draft.orEmpty(), choices)
}

fun todayState(program: Program?, programName: String?, history: List<PastSession>): WorkoutUiState =
    if (program == null) WorkoutUiState.NoProgram else WorkoutUiState.Today(
        program.id, programName ?: "Program", todaysWorkout(program, history), program.workouts.sortedBy { it.sequencePosition })

fun prescriptionFor(row: SessionExerciseRow, defaultUnit: LoadUnit): Prescription = Prescription(
    row.position, row.exerciseId, row.exerciseName, row.plannedSets ?: 0, row.plannedRepMin, row.plannedRepMax,
    row.plannedRirMin, row.plannedRirMax, row.plannedLoad, row.plannedUnit?.let(::parseUnit) ?: defaultUnit)

private fun inputPrescription(row: SessionExerciseRow, byId: Map<String, ExerciseRow>): Prescription {
    val configuredUnit = byId[row.exerciseId]?.defaultUnit?.let(::parseUnit)
    val unit = if (row.substitutedFor != null) configuredUnit ?: LoadUnit.KG
        else row.plannedUnit?.let(::parseUnit) ?: configuredUnit ?: LoadUnit.KG
    val input = if (row.substitutedFor != null) row.copy(plannedUnit = unit.name.lowercase(), plannedLoad = null) else row
    return prescriptionFor(input, unit)
}

fun suggestionFor(prefill: Prefill, setIndex: Int, row: SessionExerciseRow, defaultUnit: LoadUnit): SetSuggestion {
    val suggestion = when (prefill) {
        is Prefill.Previous -> {
            val set = prefill.sets.getOrNull(setIndex) ?: prefill.sets.lastOrNull()
            if (set == null) SetSuggestion(row.plannedLoad, defaultUnit, row.plannedRepMax?.toDouble())
            else SetSuggestion(set.load, set.unit, set.reps)
        }
        is Prefill.StartLoad -> SetSuggestion(prefill.load, prefill.unit, row.plannedRepMax?.toDouble())
    }
    return if (suggestion.unit == LoadUnit.BODYWEIGHT) suggestion.copy(load = null) else suggestion
}

/**
 * What the next set is offered: last time's values for its position, except that a weight changed
 * today carries on. A logged set counts as changed when it differs from what was offered for it, so
 * sets left as offered keep last time's lighter or heavier pattern.
 */
fun nextSuggestion(prefill: Prefill, logged: List<SetRow>, row: SessionExerciseRow, defaultUnit: LoadUnit): SetSuggestion {
    var carried: Pair<Double, LoadUnit>? = null
    logged.forEachIndexed { index, set ->
        val usual = suggestionFor(prefill, index, row, defaultUnit)
        val offered = carried ?: usual.load?.let { it to usual.unit }
        val load = set.load ?: return@forEachIndexed
        val unit = set.unit?.let(::parseUnit)?.takeIf { it != LoadUnit.BODYWEIGHT } ?: return@forEachIndexed
        if (load to unit != offered) carried = load to unit
    }
    val usual = suggestionFor(prefill, logged.size, row, defaultUnit)
    return carried?.let { (load, unit) -> usual.copy(load = load, unit = unit) } ?: usual
}

fun sessionState(snapshot: SessionSnapshot, history: List<PastSession>, exercises: List<ExerciseRow>,
                 workouts: List<ProgramWorkoutRow>, prescriptions: List<ProgramExerciseRow>): WorkoutUiState.Session {
    val byId = exercises.associateBy { it.id }
    val sets = snapshot.sets.groupBy { it.sessionExerciseId }
    val previousHistory = history.filterNot { it.id == snapshot.row.id }
    // History uses performedOn at UTC midnight, not the actual finish time.
    val cueAnchor = snapshot.row.startedAt?.let {
        runCatching {
            LocalDate.parse(snapshot.row.performedOn).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        }.getOrNull()
    }
    return WorkoutUiState.Session(snapshot.row, snapshot.exercises.sortedBy { it.position }.map { row ->
        val prescription = inputPrescription(row, byId)
        val inputRow = row.copy(plannedLoad = prescription.load)
        val logged = sets[row.id].orEmpty().sortedBy { it.position }
        val previous = prefill(prescription, previousHistory)
        val target = if (row.substitutedFor != null) null else todayTarget(prescription, previousHistory)
        val cue = if (snapshot.row.status == "in_progress" && !snapshot.row.light && logged.isEmpty() &&
            row.substitutedFor == null && target !is TodayTarget.MoveUp
        ) exerciseCue(prescription, cueAnchor, previousHistory) else null
        val deltas = logged.mapIndexed { index, set ->
            set.unit?.let { setDelta(PastSet(set.position, set.load, parseUnit(it), set.reps, set.durationS, set.rir), index, row.exerciseId, previousHistory) }
                ?: SetDelta.NONE
        }
        val suggestion = nextSuggestion(previous, logged, inputRow, prescription.unit)
        val units = (logged.mapNotNull { it.unit?.let(::parseUnit) } + suggestion.unit).toSet()
        val loggedLoads = logged.mapNotNull { set -> set.load?.let { load -> set.unit?.let { parseUnit(it) to load } } }
        ExerciseUi(row, logged, previous, suggestion, previousDate(previous, previousHistory), target, deltas,
            programRestS(snapshot.row.programWorkoutKey, snapshot.row.programId, workouts, prescriptions, row.substitutedFor ?: row.exerciseId), cue,
            units.associateWith { unit ->
                (knownLoads(row.exerciseId, unit, previousHistory) + loggedLoads.filter { it.first == unit }.map { it.second })
                    .distinct().sorted()
            },
            units.associateWith { comparisonSets(row.exerciseId, it, previousHistory) })
    }, exercises)
}

internal fun remainingExercises(exercises: List<ExerciseCompletion>): List<ExerciseCompletion> =
    exercises.filter { it.completed < (it.target ?: 1) }

/** Finishes and requests upload; [push] must only start the upload, never wait for it (task 097). */
internal suspend fun finishAndPush(id: String?, now: () -> Long, finish: suspend (String, Long) -> Int, push: () -> Unit) {
    if (id != null && finish(id, now()) > 0) push()
}

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutViewModel(
    private val sessions: SessionDao, private val reference: ReferenceDao, private val sync: SessionSync,
    private val current: CurrentSession,
    private val settings: AppSettings,
    private val today: () -> LocalDate = LocalDate::now,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    val restOverrides = settings.restOverrides
    private val restStore = settings.currentRestStore()
    internal val currentRest = restStore.state
    private val currentId = MutableStateFlow(current.get())
    private val previewDraft = MutableStateFlow<PreviewDraft?>(null)
    private var undoToken: Pair<SessionExerciseRow, Int>? = null
    private var logging = false
    private val mutableLogged = MutableStateFlow<LoggedSet?>(null)
    /** The set just logged, while it can still be undone. */
    val logged: StateFlow<LoggedSet?> = mutableLogged.asStateFlow()
    private val mutableState = MutableStateFlow<WorkoutUiState>(WorkoutUiState.Loading)
    val state: StateFlow<WorkoutUiState> = mutableState.asStateFlow()
    private val mutableError = MutableStateFlow<Int?>(null)
    val error: StateFlow<Int?> = mutableError.asStateFlow()
    private val actionMutex = Mutex()
    private val uploads = UploadRunner(viewModelScope, sync::refreshAndPush) { Log.w("RepknotWorkout", "Upload failed; queued for retry", it) }
    /** Non-null while an upload this screen started runs: the sync step, or [SyncStep.ACCOUNT] while waiting to start. */
    val uploadStep: StateFlow<SyncStep?> = combine(uploads.running, sync.step) { running, step -> if (running) step ?: SyncStep.ACCOUNT else null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    /** Why workouts did not upload on the last sync, whether this screen started it or not. */
    val uploadFailure: StateFlow<UploadFailure?> = sync.failure
    val pendingUploads: StateFlow<PendingUploads> = combine(sessions.observeAllSessions(), currentId, sync.failure, uploads.running, sync.refused, ::pendingUploads).stateIn(viewModelScope, SharingStarted.Eagerly, PendingUploads())

    init {
        viewModelScope.launch {
            currentId.flatMapLatest { id ->
                val snapshot = if (id == null) flowOf(null) else sessions.observeSession(id)
                // Session history (e.g. a refresh bringing in another client's session) also
                // changes today's suggestion, so any session change reloads the state.
                val activeProgram = reference.observeActiveProgramRow().onEach { program ->
                    if (program != null && restOverrides.value.isNotEmpty()) {
                        val workouts = reference.getWorkouts(program.id).map { it.id }.toSet()
                        val targets = reference.getPrescriptions().filter { it.workoutId in workouts }
                            .groupBy({ it.exerciseId }, { it.restSMax }).mapValues { it.value.toSet() }
                        settings.retireChangedTargets(targets)
                    }
                }
                combine(snapshot, activeProgram, sessions.observeAllSessions(), previewDraft) { session, program, _, draft ->
                    Triple(id, session, program) to draft
                }
            }.collect { (loaded, draft) ->
                val (id, snapshot, programRow) = loaded
                if (id != null && snapshot == null) {
                    current.set(null)
                    currentId.value = null
                }
                val history = sessions.history()
                val program = if (snapshot == null) reference.activeProgram() else null
                if (snapshot == null && draft != null && draft.programId != program?.id && previewDraft.value === draft) {
                    retirePreview()
                }
                val next = when {
                    snapshot != null -> sessionState(snapshot, history, reference.activeExercises(),
                        snapshot.row.programId?.let { reference.getWorkouts(it) }.orEmpty(), reference.getPrescriptions())
                    program != null && draft != null && draft.programId == program.id ->
                        previewState(program, programRow?.name, draft.workoutKey, history, draft.rows, reference.activeExercises())
                        ?.copy(limits = draft.plans.keys.toList(), selected = draft.selected, estimate = draft.plan)
                        ?: todayState(program, programRow?.name, history)
                    else -> todayState(program, programRow?.name, history)
                }
                restStore.refresh(next, restOverrides.value)
                mutableState.value = next
            }
        }
    }

    /** Collected only while the finish screen is visible. Review errors never stop the logger. */
    internal fun review(row: SessionRow): Flow<WorkoutReview?> = sessions.observeAllSessions()
        .mapLatest {
            completionReview(sessions.allSnapshots(), row)?.let { workoutReview(it, row.id) }
        }
        .catch { error ->
            if (error is CancellationException || error !is Exception) throw error
            Log.w("WorkoutReview", "Local comparison unavailable")
            emit(null)
        }
        .flowOn(Dispatchers.Default)

    fun toggleRestTarget(exerciseId: String, programRestS: Int?) {
        settings.tapRestTarget(exerciseId, programRestS)
        restStore.refresh(state.value, restOverrides.value)
        currentRest.value.key?.takeIf { it.exerciseId == exerciseId }?.let(::recordTimer)
    }

    private fun recordTimer(key: CurrentRestKey) {
        val extra = if (currentRest.value.extension == key) EXTRA_REST_S else 0
        action { sessions.recordRest(key.sessionId, key.setId, key.loggedAt, key.baseTargetS + extra, extra) }
    }

    internal fun changeCurrentRest(captured: CurrentRestKey, selected: String, expected: CurrentRestAction): Boolean {
        if (current.get() != captured.sessionId) return false
        restStore.refresh(state.value, restOverrides.value)
        if (!restStore.apply(captured, selected, expected, now())) return false
        recordTimer(captured)
        return true
    }
    fun preview(workoutKey: String) = action {
        if (current.get() != null || previewDraft.value?.workoutKey == workoutKey) return@action
        val program = reference.activeProgram() ?: return@action
        val workout = program.workouts.firstOrNull { it.key == workoutKey } ?: return@action
        val date = today()
        val draft = PreviewDraft(program.id, workoutKey, startRows(uuid(), date, program, workout, ::uuid).second)
        previewDraft.value = draft
        undoToken = null
        // Optional preparation never blocks Start. Discard results after edits, closure or Start.
        viewModelScope.launch {
            try {
                val plans = withContext(Dispatchers.Default) {
                    val history = budgetHistory(sessions.allSnapshots(), date)
                    val workouts = reference.getWorkouts(program.id)
                    val prescriptions = reference.getPrescriptions()
                    val overrides = restOverrides.value
                    val rests = workout.exercises.associate { exercise ->
                        val id = exercise.exerciseId
                        val target = programRestS(workoutKey, program.id, workouts, prescriptions, id)
                        id to restTargetS(id, target, overrides)
                    }
                    listOf(20, 30, 45).mapNotNull { limit ->
                        timePlan(workout, program, limit, rests, history.recentSets, history.intervalsS)
                            ?.let { limit to it }
                    }.toMap()
                }
                previewDraft.update { it.withEstimates(draft, plans) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.w("WorkoutPreview", "Timing unavailable")
            }
        }
    }

    fun selectBudget(preview: WorkoutUiState.Preview, limit: Int?) = action {
        val draft = previewDraft.value ?: return@action
        if (current.get() == null && draft.workoutKey == preview.workout.key && draft.rows == preview.rows) {
            previewDraft.value = draft.select(limit)
        }
    }
    fun closePreview() { previewDraft.value = null; undoToken = null }

    private fun retirePreview() {
        closePreview()
        mutableError.value = R.string.preview_program_changed
    }
    /** Abandons the current workout if it never left the phone (see SessionDao.discard); back to today's workout. */
    fun discard() = action {
        val id = current.get() ?: return@action
        if (sessions.discard(id)) { current.set(null); currentId.value = null }
    }
    fun start(workoutKey: String) = start(workoutKey, null)
    fun startPreview(preview: WorkoutUiState.Preview) = start(preview.workout.key, preview)

    private fun start(workoutKey: String, preview: WorkoutUiState.Preview?) = action {
        if (current.get() != null) return@action
        val program = reference.activeProgram() ?: return@action
        val workout = program.workouts.firstOrNull { it.key == workoutKey } ?: return@action
        val id = uuid()
        val (row, exercises) = startRows(id, today(), program, workout, ::uuid)
        // A queued tap from a retired preview must never start the new full workout.
        val rows = if (preview == null) exercises else {
            val draft = previewDraft.value ?: return@action
            if (draft.rows != preview.rows) return@action
            if (!draft.matches(program.id, workoutKey)) {
                retirePreview()
                return@action
            }
            draft.rows.map { it.copy(sessionId = id) }
        }
        if (sessions.start(row.copy(startedAt = now()), rows)) { current.set(id); currentId.value = id; closePreview() }
    }
    fun logSet(exerciseId: String, setId: String?, load: String, unit: LoadUnit, reps: String, rir: String) {
        if (setId == null && logging) return
        val input = parseSetInput(load, unit, reps, rir)
        if (input == null) { mutableError.value = R.string.error_invalid_input; return }
        if (setId == null) logging = true
        var stored: LoggedSet? = null
        action(onEnd = { if (setId == null) stored?.let(::report) ?: run { logging = false } }) {
            val id = current.get() ?: return@action
            val exercise = sessions.getExercise(exerciseId)?.takeIf { it.sessionId == id } ?: return@action
            val existing = setId?.let { sessions.getSet(it)?.takeIf { set -> set.sessionExerciseId == exercise.id && set.sessionId == id } ?: return@action }
            val earlier = sessions.sets(id).filter { it.sessionExerciseId == exerciseId }
            // max + 1, not count: after deleting a middle set, count could repeat a position.
            val position = existing?.position ?: ((earlier.maxOfOrNull { it.position } ?: -1) + 1)
            // The previous set's one-off extension never becomes the next set's default.
            val target = (state.value as? WorkoutUiState.Session)?.takeIf { it.row.id == id }
                ?.exercises?.singleOrNull { it.row.id == exerciseId }
                ?.let { restTargetS(exercise.exerciseId, it.programRestS, restOverrides.value) }
                ?.takeIf { it in 1..900 }
            val set = existing?.copy(load = input.load, reps = input.reps, rir = input.rir)
                ?: SetRow(uuid(), id, exerciseId, position, input.load, input.unit.name.lowercase(), input.reps, rir = input.rir,
                    loggedAt = now(), restTargetS = target, restExtraS = target?.let { 0 })
            sessions.saveSet(set)
            if (existing == null) stored = LoggedSet(set.id, exerciseId, earlier.size, unit,
                LoggerValues(load, reps, input.rir ?: 1))
        }
    }
    private fun report(set: LoggedSet) {
        viewModelScope.launch {
            state.first { shown -> shown !is WorkoutUiState.Session || shown.exercises.any { e -> e.sets.any { it.id == set.setId } } }
            mutableLogged.value = set
            delay(LOG_SETTLE_MS)
            logging = false
            delay(UNDO_MS - LOG_SETTLE_MS)
            mutableLogged.compareAndSet(set, null)
        }
    }
    fun undoLogged(set: LoggedSet) { if (mutableLogged.compareAndSet(set, null)) deleteSet(set.setId) }
    fun deleteSet(setId: String) = action {
        if (sessions.getSet(setId)?.sessionId == current.get()) sessions.deleteSet(setId)
    }
    fun addExercise(exerciseId: String) = action {
        val id = current.get() ?: return@action
        val exercise = reference.activeExercises().firstOrNull { it.id == exerciseId } ?: return@action
        sessions.addExercise(SessionExerciseRow(uuid(), id, 0, exercise.id, exercise.name))
    }
    fun insertExercise(exerciseId: String, afterIndex: Int) = action {
        val exercise = reference.activeExercises().firstOrNull { it.id == exerciseId } ?: return@action
        val draft = previewDraft.value
        if (draft != null) {
            val sessionId = draft.rows.firstOrNull()?.sessionId ?: uuid()
            previewDraft.value = draft.edited(insertAt(draft.rows, SessionExerciseRow(uuid(), sessionId, 0, exercise.id, exercise.name), afterIndex + 1))
        } else {
            val id = current.get() ?: return@action
            sessions.insertExercise(SessionExerciseRow(uuid(), id, 0, exercise.id, exercise.name), afterIndex + 1)
        }
    }
    fun removeExercise(id: String) = action {
        val draft = previewDraft.value
        if (draft != null) {
            val index = draft.rows.indexOfFirst { it.id == id }
            if (index >= 0) { undoToken = draft.rows[index] to index; previewDraft.value = draft.edited(remove(draft.rows, id)) }
        } else {
            val sessionId = current.get() ?: return@action
            val row = sessions.getExercise(id)?.takeIf { it.sessionId == sessionId } ?: return@action
            if (sessions.get(sessionId)?.status != "in_progress") return@action
            val index = sessions.exercises(sessionId).indexOfFirst { it.id == id }
            undoToken = if (sessions.sets(sessionId).none { it.sessionExerciseId == id }) row to index else null
            sessions.removeExercise(id)
        }
    }
    fun undoRemove() = action {
        val (row, index) = undoToken ?: return@action
        undoToken = null
        val draft = previewDraft.value
        if (draft != null) previewDraft.value = draft.edited(insertAt(draft.rows, row, index))
        else if (current.get() == row.sessionId) sessions.insertExercise(row, index)
    }
    fun moveExerciseTo(id: String, index: Int) = action {
        val draft = previewDraft.value
        if (draft != null) previewDraft.value = draft.edited(moveTo(draft.rows, id, index))
        else if (sessions.getExercise(id)?.sessionId == current.get()) sessions.moveExerciseTo(id, index)
    }
    fun replace(id: String, exerciseId: String) = action {
        val exercise = reference.activeExercises().firstOrNull { it.id == exerciseId } ?: return@action
        val draft = previewDraft.value
        if (draft != null) previewDraft.value = draft.edited(replace(draft.rows, id, exercise.id, exercise.name))
        else if (sessions.getExercise(id)?.sessionId == current.get()) sessions.substituteExercise(id, exercise.id, exercise.name)
    }
    fun moveExercise(id: String, delta: Int) = exerciseAction(id) { sessions.moveExercise(id, delta) }
    fun substitute(id: String, exerciseId: String) = exerciseAction(id) {
        val exercise = reference.activeExercises().firstOrNull { it.id == exerciseId } ?: return@exerciseAction
        sessions.substituteExercise(id, exercise.id, exercise.name)
    }
    fun saveExerciseNotes(id: String, notes: String) = exerciseAction(id) {
        sessions.saveExerciseNotes(id, notes.trim().ifEmpty { null })
    }
    /** Marks the current workout as a light / modified day; progress statuses ignore it. */
    fun setLight(light: Boolean) = action { current.get()?.let { sessions.setLight(it, light) } }
    fun saveSessionNotes(notes: String) = action {
        current.get()?.let { sessions.saveSessionNotes(it, notes.trim().ifEmpty { null }) }
    }
    /**
     * Atomically finish and request upload (task 095), then start the push outside the action lock
     * so Done is never held up (task 097). The finish is always saved; if another upload is already
     * running, that one or a later retry pushes this workout. The status line explains a failure.
     */
    fun finish() = action { finishAndPush(current.get(), now, sessions::finishAndRequestUpload) { uploads.start() } }
    /** Marks the finished workout for upload and pushes it; later syncs retry if this fails. */
    fun upload() = action {
        current.get()?.let { if (sessions.requestUpload(it) > 0) uploads.start(::explainTappedFailure) }
    }
    /** Workouts the server refused; their history screen offers a discard (task 100). */
    val refusedUploads: StateFlow<Set<String>> = sync.refused
    /** Server refused this workout: delete the phone's copy; the server's, if any, stays (task 100). */
    fun discardRefused(id: String, onDone: () -> Unit) = action { if (sync.discardRefused(id)) onDone() }
    /** Pushes every workout waiting to upload (Home's row). */
    fun retryUploads() = uploads.start(::explainTappedFailure)
    /** A tapped upload that fails offline gets the banner; other failures are on the status line. */
    private fun explainTappedFailure(failure: UploadFailure) {
        if (failure == UploadFailure.OFFLINE) mutableError.value = R.string.error_sync_action
    }
    /** Back to in progress if the workout was never uploaded. */
    fun resume() = action { current.get()?.let { sessions.resume(it) } }
    /** Saves the choice under the action lock; the upload runs outside it, so logging another workout is not held up. */
    fun keepMine(id: String) = action { if (sync.keepMine(id)) uploads.start(::explainTappedFailure) }
    /** [onRemoved] runs if the choice deleted the workout. */
    fun takeTheirs(id: String, onRemoved: () -> Unit = {}) = action { if (sync.takeTheirs(id) && sessions.get(id) == null) onRemoved() }
    fun share(deliver: (String) -> Unit) = action {
        current.get()?.let { sessions.shareSnapshot(it) }?.let { deliver(formatSession(it)) }
    }
    fun done() = action {
        val id = current.get() ?: return@action
        val row = sessions.get(id) ?: return@action
        // A finished workout must be uploaded or discarded first, so test runs never linger unseen.
        if (row.status == "pushed" || (row.status == "finished" && row.uploadRequested)) { current.set(null); currentId.value = null }
    }
    private fun exerciseAction(id: String, block: suspend () -> Unit) = action {
        if (sessions.getExercise(id)?.sessionId == current.get()) block()
    }
    private fun action(onEnd: () -> Unit = {}, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                actionMutex.withLock {
                    mutableError.value = null
                    try { block() } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { Log.w("RepknotWorkout", "Action failed; local data retained", e); mutableError.value = R.string.error_sync_action }
                }
            } finally { onEnd() }
        }
    }
    class Factory(private val sessions: SessionDao, private val reference: ReferenceDao, private val sync: SessionSync,
                  private val current: CurrentSession,
                  private val settings: AppSettings) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(WorkoutViewModel::class.java))
            @Suppress("UNCHECKED_CAST") return WorkoutViewModel(sessions, reference, sync, current, settings) as T
        }
    }
}

private fun uuid(): String = UUID.randomUUID().toString()

private fun number(value: Double): String = if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

/** One set as shared text: `25 kg × 10`, `9p × 12`, `bodyweight × 5.5`, `60 s`. */
internal fun formatSet(set: SetRow): String {
    val unit = set.unit?.takeIf { it.isNotBlank() }
    val recordedLoad = set.load
    val load = when {
        recordedLoad != null && unit == "plates" -> "${number(recordedLoad)}p"
        recordedLoad != null -> "${number(recordedLoad)} ${unit ?: "(unit unknown)"}"
        unit == "bodyweight" -> "bodyweight"
        unit != null -> "Load — $unit"
        else -> null
    }
    val amount = listOfNotNull(set.reps?.let(::number), set.durationS?.let { "$it s" }).joinToString(" · ")
    return listOfNotNull(load, amount.ifEmpty { null }).joinToString(" × ").ifEmpty { "Missing values" }
}

internal fun formatSession(snapshot: SessionSnapshot): String {
    val row = snapshot.row
    val date = runCatching { LocalDate.parse(row.performedOn).format(DateTimeFormatter.ofPattern("EEE yyyy-MM-dd", Locale.ENGLISH)) }
        .getOrDefault(row.performedOn)
    val setsByExercise = snapshot.sets.groupBy { it.sessionExerciseId }
    return buildString {
        append("Workout"); row.number?.let { append(" #$it") }; append(" · $date · ${row.title}")
        if (row.light) append(" · Light day")
        duration(snapshot)?.let { append(" · $it") }
        append("\nref: ${row.id}")
        snapshot.exercises.sortedBy { it.position }.forEach { exercise ->
            append("\n${exercise.exerciseName}")
            exercise.notes?.let { append(" — $it") }
            setsByExercise[exercise.id].orEmpty().sortedBy { it.position }.forEachIndexed { index, set ->
                append("\n  ${index + 1}. ${formatSet(set)}")
                set.rir?.let { append(" · RIR $it") }; set.notes?.let { append(" — $it") }
            }
        }
        row.notes?.let { append("\nSession notes: $it") }
    }
}
