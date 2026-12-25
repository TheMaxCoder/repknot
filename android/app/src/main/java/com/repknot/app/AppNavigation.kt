package com.repknot.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.repknot.app.ui.*
import com.repknot.data.CloudState
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay

@Composable
fun AppNavigation(workout: WorkoutViewModel, progress: ProgressViewModel,
                  history: HistoryViewModel, coachNotes: CoachNotesViewModel,
                  checkInRequested: Boolean, checkInOpened: () -> Unit, account: CloudState, settings: @Composable () -> Unit) {
    val coachNotesState by coachNotes.state.collectAsState()
    val progressState by progress.state.collectAsState()
    val historyState by history.state.collectAsState()
    val pendingUploads by workout.pendingUploads.collectAsState()
    val refusedUploads by workout.refusedUploads.collectAsState()
    val workoutState by workout.state.collectAsState()
    val holder = rememberSaveableStateHolder()
    val saver = remember { listSaver<NavigationState, String>(save = { it.stack }, restore = { NavigationState(it) }) }
    var nav by rememberSaveable(stateSaver = saver) { mutableStateOf(NavigationState()) }
    val focusSaver = remember { mapSaver(
        save = { f: LoggerFocus -> mapOf("focused" to f.focused, "previousId" to f.previousId, "hold" to f.holdForReminder) },
        restore = { LoggerFocus(it["focused"] as Boolean, it["previousId"] as String?, it["hold"] as Boolean) },
    ) }
    var focus by rememberSaveable(stateSaver = focusSaver) { mutableStateOf(LoggerFocus()) }
    val session = workoutState as? WorkoutUiState.Session
    LaunchedEffect(session?.row?.id, workoutState is WorkoutUiState.Loading) {
        // Start can finish after another page was opened over Home.
        if (focus.takesOver(session?.row?.id)) nav = NavigationState()
        focus = focus.sessionLoaded(session?.row?.id, workoutState is WorkoutUiState.Loading)
    }
    // Home shows the check-in until it is closed: asked for by the reminder, or on Home itself.
    var checkInAsked by rememberSaveable { mutableStateOf(false) }
    var bodyDialog by rememberSaveable { mutableStateOf(false) }
    // Reminder tap: Home with the check-in asked for; a running workout is kept (like Back).
    LaunchedEffect(checkInRequested) {
        if (checkInRequested) {
            focus = focus.reminderOpened(workoutState is WorkoutUiState.Loading)
            nav = NavigationState()
            checkInAsked = true
            // A check-in form left open on Body would save its old values later.
            bodyDialog = false
            holder.removeState("body")
            workout.closeEditor()
            checkInOpened()
        }
    }
    // Home and the trends read the date again on resume and at midnight.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                workout.refreshDate()
                progress.refreshDate()
                delay(millisToMidnight(Instant.now(), ZoneId.systemDefault()) + 1)
            }
        }
    }
    val route = nav.route
    // A page opened from the logger lies over it and pops back to it.
    val showingLogger = route == null && session != null && focus.focused
    val push = { next: String -> nav = nav.push(next) }
    val back = { nav = nav.back() ?: nav }
    // A workout the server refused opens, so the owner can discard it; otherwise the row retries (task 100).
    val openUploads = { pendingUploads.refusedId?.let { push("workout:$it") } ?: workout.retryUploads() }
    val home = workoutState as? WorkoutUiState.Home
    val coachWorkoutName = session?.row?.title ?: home?.workout?.name
    val coachExerciseIds = session?.exercises?.map { it.row.exerciseId }?.toSet()
        ?: home?.workout?.rows?.map { it.exerciseId }?.toSet().orEmpty()
    // Names an exercise that was never recorded, opened from a workout's list.
    val choices = session?.choices ?: home?.choices.orEmpty()
    val openExercise = { id: String -> push("exercise:$id") }
    // Done leads Home; a workout deleted by a choice or a discard leaves its page.
    val workoutPage: @Composable (String) -> Unit = { id ->
        WorkoutPage(id, workout, historyState, session, id in refusedUploads, openExercise,
            closed = { nav = NavigationState() }, removed = { back() })
    }
    BackHandler(enabled = route != null || showingLogger) {
        if (route != null) { back() } else { focus = focus.copy(focused = false) }
    }
    // The in-progress logger draws behind the system bars and insets its own content.
    val fullScreen = showingLogger && session.row.status == "in_progress"
    Scaffold(containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface,
        contentWindowInsets = if (fullScreen) WindowInsets(0) else ScaffoldDefaults.contentWindowInsets) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            // Each exercise or workout page keeps its own scroll, by its place in the stack.
            val page = "${nav.stack.lastIndex}-$route"
            when {
                route == "settings" -> holder.SaveableStateProvider("settings") { settings() }
                route == "coach-notes" -> holder.SaveableStateProvider("coach-notes") {
                    CoachNotesScreen(coachNotesState, coachWorkoutName, coachExerciseIds, coachNotes::markSeen, coachNotes::toggleDone)
                }
                route == "body" -> holder.SaveableStateProvider("body") {
                    BodyPage(progressState, bodyDialog, { bodyDialog = it }, progress::addCheckIn, progress::deleteCheckIn)
                }
                route == "strength" -> holder.SaveableStateProvider("strength") {
                    StrengthPage(progressState, historyState, openExercise)
                }
                route == "weeks" -> holder.SaveableStateProvider("weeks") {
                    PastWeeksPage(historyState, progressState.today) { push("workout:$it") }
                }
                route?.startsWith("exercise:") == true -> holder.SaveableStateProvider(page) {
                    val id = route.removePrefix("exercise:")
                    ExercisePage(id, choices.firstOrNull { it.id == id }?.name, historyState, progressState, coachNotesState,
                        { push("workout:$it") }) { push("coach-notes") }
                }
                route?.startsWith("workout:") == true -> holder.SaveableStateProvider(page) {
                    workoutPage(route.removePrefix("workout:"))
                }
                showingLogger -> holder.SaveableStateProvider("workout") {
                    WorkoutScreen(session, workout, coachNotesState, openExercise) {
                        key(session.row.id) { workoutPage(session.row.id) }
                    }
                }
                else -> holder.SaveableStateProvider("home") {
                    HomeScreen(workout, workoutState, progressState, progress::addCheckIn, coachNotesState, account,
                        pendingUploads, checkInAsked, { checkInAsked = it }, push,
                        { focus = focus.copy(focused = true) }, openUploads)
                }
            }
        }
    }
}
