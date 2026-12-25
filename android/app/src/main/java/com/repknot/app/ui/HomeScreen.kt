package com.repknot.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.repknot.app.*
import com.repknot.app.R
import com.repknot.app.ui.theme.GlassSurface
import com.repknot.data.CloudState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as DateStyle
import java.util.Locale
import kotlinx.coroutines.delay

private const val SAVED_SHOWN_MS = 1500L
/** The layout id of the child that fills what the screen leaves. */
private const val GROWS = "grows"

/**
 * Home (task 109): the header, what needs attention, the week, the check-in or the waist, strength,
 * and one card about today; Reorder shows the editor in its place. [open] pushes a route, [resume]
 * returns to the logger.
 */
@Composable
fun HomeScreen(vm: WorkoutViewModel, state: WorkoutUiState, progress: ProgressUiState,
               addCheckIn: (String, String, String, String) -> Boolean, coachNotes: CoachNotesUiState,
               account: CloudState, uploads: PendingUploads, checkInAsked: Boolean, askCheckIn: (Boolean) -> Unit,
               open: (String) -> Unit, resume: () -> Unit, openUploads: () -> Unit) {
    val home = state as? WorkoutUiState.Home
    val session = state as? WorkoutUiState.Session
    // With no current workout, no rest alert or countdown may stay scheduled.
    if (home != null || state == WorkoutUiState.NoProgram) RestAlertEffect(null)
    // Held above the editor, so a visit to it keeps what the dials hold.
    var heldCheckIn by rememberSaveable { mutableStateOf<CheckInDraft?>(null) }
    var fullCheckInOn by rememberSaveable { mutableStateOf<String?>(null) }
    if (home?.editing == true) {
        WorkoutEditor(null, home, vm) { vm.closeEditor() }
        return
    }
    val error by vm.error.collectAsState()
    val unsent by vm.unsentWorkout.collectAsState()
    val week = home?.week ?: session?.week
    val card = state.homeCard()

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) { now = LocalDateTime.now(); delay(60_000) }
        }
    }
    val checkedDates = remember(progress.checkIns) {
        progress.checkIns.mapNotNull { runCatching { LocalDate.parse(it.checkedOn) }.getOrNull() }.toSet()
    }
    val today = progress.today
    val loggedToday = today in checkedDates
    val due = checkInCardDue(now, checkedDates)
    // A card with values on it stays until they are saved or it is closed, past noon too.
    val holding = heldCheckIn?.let {
        it.openedOn == today && (it.saved || !loggedToday && (it.weight.set || it.waist.set))
    } == true
    val checkInOpen = !progress.loading && (due || checkInAsked || holding)
    val draft = draftFor(heldCheckIn, today, progress.checkIns)
    // A closed card starts fresh the next time it opens.
    LaunchedEffect(checkInOpen) { if (!checkInOpen && !progress.loading) heldCheckIn = null }
    // "Saved" shows briefly, once the entry is there to count today as logged.
    LaunchedEffect(heldCheckIn?.saved, loggedToday) {
        if (heldCheckIn?.saved == true && loggedToday) {
            delay(SAVED_SHOWN_MS)
            askCheckIn(false)
            heldCheckIn = null
        }
    }
    val closeCheckIn = { askCheckIn(false); heldCheckIn = null }

    val picked = home?.picked
    val unpickable = home != null && canUnpick(picked, home.doneToday != null, home.week.plan.suggestedKey)
    BackHandler(enabled = unpickable) { picked?.let(vm::unpick) }
    BackHandler(enabled = checkInOpen && !due) { closeCheckIn() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val viewport = maxHeight
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())) {
            FillColumn(viewport - 8.dp, 8.dp, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                Header(week, coachNotes, cloudDone(account, unsent, progress), account is CloudState.SignedOut, open)
                error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                if (home != null || state == WorkoutUiState.NoProgram) CoachLabPanel()
                AttentionRows(uploads, openUploads) { open("workout:$it") }
                week?.let { shown ->
                    // Today's box: the running workout, else what Home offers; a finished one is a done box.
                    val boxToday = if (session != null) session.row.programWorkoutKey.takeIf { session.row.status == "in_progress" }
                        else todayKey(picked, home?.doneToday != null, shown.plan.suggestedKey)
                    // While a workout is current the boxes offer no Start: a done one opens its workout.
                    WeekStrip(weekBoxes(shown.plan, boxToday), { session == null || it in shown.doneSessions }) { key ->
                        when {
                            session != null -> shown.doneSessions[key]?.let { open("workout:$it") }
                            key == picked && unpickable -> vm.unpick(key)
                            else -> vm.select(key)
                        }
                    }
                }
                val todaysIds = when (card) {
                    HomeCard.WORKOUT -> home?.workout?.rows?.map { it.exerciseId }
                    HomeCard.DONE_TODAY -> home?.doneToday?.exercises?.map { it.exerciseId }
                    HomeCard.RUNNING, HomeCard.FINISHED -> session?.exercises?.map { it.row.exerciseId }
                    HomeCard.REST, null -> null
                }?.toSet()
                val lifts = strength(progress, todaysIds)
                if (!progress.loading) {
                    if (checkInOpen) CheckInCard(draft, checkedDates.filter { it <= today }.maxOrNull(), now.hour < 12,
                        change = { heldCheckIn = it },
                        save = { heldCheckIn = draft.save(LocalDate.now(), addCheckIn) },
                        other = { fullCheckInOn = today.toString() },
                        close = if (due) null else closeCheckIn)
                    else WaistSummary(progress, loggedToday, { open("body") }) { heldCheckIn = null; askCheckIn(true) }
                    StrengthSummary(lifts, progress.names, !todaysIds.isNullOrEmpty()) { open("strength") }
                }
                // Each of the day's cards takes what the screen has left.
                val fill = Modifier.layoutId(GROWS)
                when (card) {
                    HomeCard.RUNNING -> session?.let { RunningToday(it, fill, resume) }
                    HomeCard.FINISHED -> session?.let { FinishedToday(it, fill, resume) }
                    HomeCard.DONE_TODAY -> home?.doneToday?.let { done ->
                        DoneCard(done, home.tomorrow, fill) { open("workout:${done.sessionId}") }
                    }
                    HomeCard.REST -> home?.let {
                        RestDayCard(it.week, waistCard(progress.waistStatus, progress.body), lifts, it.tomorrow, fill,
                            if (coachNotes.note == null) null else ({ open("coach-notes") }))
                    }
                    HomeCard.WORKOUT -> home?.workout?.let { workout ->
                        WorkoutToday(workout, { marks(it, progress.items, coachNotes.activeItemsFor(it).isNotEmpty()) },
                            fill, vm::resetDraft, { vm.edit(workout) }, { open("exercise:$it") }) {
                            vm.start(workout)
                        }
                    }
                    null -> Unit
                }
                if (state == WorkoutUiState.Loading) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                if (state == WorkoutUiState.NoProgram) Text(stringResource(R.string.no_program))
                LocalWorkoutReviewButton()
            }
        }
    }
    // The full dialog for another date or a note; it belongs to the day it opened on.
    if (checkInOpen && fullCheckInOn == today.toString()) CheckInDialog(progress, { date, weight, waist, notes ->
        addCheckIn(date, weight, waist, notes).also { stored -> if (stored) heldCheckIn = draft.savedInDialog(date) }
    }, draft.entered(CheckInField.WEIGHT), draft.entered(CheckInField.WAIST)) { fullCheckInOn = null }
}

/** A column at least [minHeight] tall, whose [GROWS] child takes what the others leave; anything
 *  taller simply runs on, into the scroll around it. */
@Composable
private fun FillColumn(minHeight: Dp, spacing: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val gap = spacing.roundToPx()
        val gaps = gap * (measurables.size - 1).coerceAtLeast(0)
        val natural = Constraints(minWidth = constraints.maxWidth, maxWidth = constraints.maxWidth)
        val others = measurables.map { if (it.layoutId == GROWS) null else it.measure(natural) }
        val left = (minHeight.roundToPx() - gaps - others.sumOf { it?.height ?: 0 }).coerceAtLeast(0)
        val placed = measurables.mapIndexed { i, child -> others[i] ?: child.measure(natural.copy(minHeight = left)) }
        layout(constraints.maxWidth, maxOf(minHeight.roundToPx(), gaps + placed.sumOf { it.height })) {
            var y = 0
            placed.forEach { it.placeRelative(0, y); y += it.height + gap }
        }
    }
}

/** The weekday, the date with the week's count and the way to past weeks; then coach, cloud, gear. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Header(week: HomeWeek?, coach: CoachNotesUiState, allUploaded: Boolean, signedOut: Boolean,
                   open: (String) -> Unit) {
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val date = week?.plan?.today ?: LocalDate.now()
    FlowRow(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically) {
        // The whole date block is the past weeks link, so the small words get a full touch target.
        Column(Modifier.heightIn(min = 48.dp)
            .clickable(onClickLabel = stringResource(R.string.past_weeks), role = Role.Button) { open("weeks") },
            verticalArrangement = Arrangement.Center) {
            Text(date.dayOfWeek.getDisplayName(DateStyle.FULL, Locale.ENGLISH),
                style = homeText(25f, FontWeight.SemiBold).copy(lineHeight = 1.2.em))
            val day = date.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Text(if (week == null) day else stringResource(R.string.home_header_done, day, week.plan.done, week.plan.slots.size),
                    color = dim, style = homeText(13f))
                Text(stringResource(R.string.home_past_weeks_link), color = MaterialTheme.colorScheme.primary,
                    style = homeText(13.5f, FontWeight.Medium))
            }
        }
        // The gear's own padding would set it in from the cards' edge.
        Row(Modifier.offset(x = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (coach.note != null) CoachChip(coach.unseen) { open("coach-notes") }
            if (allUploaded) Icon(painterResource(R.drawable.ic_cloud_done), stringResource(R.string.home_cloud_done),
                Modifier.padding(start = 10.dp).size(20.dp), tint = dim.copy(alpha = 0.75f))
            SettingsButton(signedOut) { open("settings") }
        }
    }
}

/** Opens the coach's brief; accented while it is unseen. */
@Composable
private fun CoachChip(unseen: Boolean, open: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val description = stringResource(if (unseen) R.string.home_coach_new else R.string.home_coach)
    Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = open)
        .semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.home_coach),
            Modifier.background(if (unseen) colors.primary.copy(alpha = 0.22f) else colors.onSurface.copy(alpha = 0.09f), CircleShape)
                .padding(horizontal = 10.dp, vertical = 4.dp).clearAndSetSemantics {},
            color = if (unseen) colors.onPrimaryContainer else colors.onSurfaceVariant, style = homeText(12f, FontWeight.SemiBold))
    }
}

/** Workouts that wait for the owner or for the network; only when there are some. */
@Composable
private fun AttentionRows(uploads: PendingUploads, openUploads: () -> Unit, openWorkout: (String) -> Unit) {
    // A conflict waits for the owner wherever the workout is, so it has its own row (task 102).
    uploads.conflictId?.let { id ->
        AttentionRow(pluralStringResource(R.plurals.home_conflicts, uploads.conflicts, uploads.conflicts)) { openWorkout(id) }
    }
    if (uploads.count > 0) {
        // Stays until every finished workout has uploaded (task 097); tapping retries the upload.
        val reason = uploads.failure?.let { uploadFailureReason(it) }
        val title = when {
            uploads.running -> pluralStringResource(R.plurals.home_uploads_running, uploads.count, uploads.count)
            reason != null -> pluralStringResource(R.plurals.home_uploads_failed, uploads.count, uploads.count, reason)
            else -> pluralStringResource(R.plurals.home_uploads_waiting, uploads.count, uploads.count)
        }
        AttentionRow(title, openUploads)
    }
}

@Composable
private fun AttentionRow(title: String, onClick: () -> Unit) {
    GlassSurface(RoundedCornerShape(16.dp), Modifier.fillMaxWidth().heightIn(min = 48.dp), onClick) {
        Row(Modifier.padding(horizontal = 15.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_nav_history), null)
            Text(title, Modifier.weight(1f), style = homeText(14f, FontWeight.Medium))
            Icon(painterResource(R.drawable.ic_expand_more), null, Modifier.rotate(-90f))
        }
    }
}

/** One box per program workout: its weekday once done, "Today", or the day it falls on. */
@Composable
private fun WeekStrip(boxes: List<WeekBox>, enabled: (String) -> Boolean, tap: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    fun short(day: DayOfWeek) = day.getDisplayName(DateStyle.SHORT, Locale.ENGLISH)
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        boxes.forEach { box ->
            val done = box.doneOn != null
            val shape = RoundedCornerShape(12.dp)
            val fill = when {
                box.today -> colors.primary.copy(alpha = 0.12f)
                done -> colors.primaryContainer
                else -> colors.onSurface.copy(alpha = 0.06f)
            }
            val day = when {
                box.today -> stringResource(R.string.home_box_today)
                box.doneOn != null -> stringResource(R.string.home_box_done, short(box.doneOn.dayOfWeek))
                else -> box.plannedOn?.let(::short).orEmpty()
            }
            Column(Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).clip(shape).background(fill)
                .border(1.5.dp, if (box.today) colors.primary else Color.Transparent, shape)
                .clickable(enabled = enabled(box.key), role = Role.Button) { tap(box.key) }
                .semantics { selected = box.today }
                .padding(horizontal = 2.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(box.name, textAlign = TextAlign.Center, maxLines = 2, style = homeText(12.5f, FontWeight.SemiBold))
                Text(day, textAlign = TextAlign.Center,
                    color = when {
                        box.today -> colors.primary
                        done -> colors.onPrimaryContainer
                        else -> colors.onSurfaceVariant
                    },
                    style = homeText(11f, if (box.today) FontWeight.SemiBold else FontWeight.Normal))
            }
        }
    }
}
