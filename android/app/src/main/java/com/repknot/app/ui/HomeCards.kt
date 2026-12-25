package com.repknot.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.repknot.app.*
import com.repknot.app.R
import com.repknot.app.ui.theme.DeltaDown
import com.repknot.app.ui.theme.DeltaUp
import com.repknot.app.ui.theme.GlassSurface
import com.repknot.app.ui.theme.RestOvertime
import com.repknot.app.ui.theme.RestOvertimeFill
import com.repknot.data.SessionRow
import com.repknot.domain.DipAlertKind
import com.repknot.domain.Moved
import com.repknot.domain.WeekPlan
import java.time.LocalDate
import java.time.format.TextStyle as DateStyle
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.delay

// Home's cards (task 109): waist, strength and the one about today.

internal val HomeCardShape = RoundedCornerShape(20.dp)

/** Home's text sizes, as drawn, in the app's type. */
@Composable
internal fun homeText(size: Float, weight: FontWeight = FontWeight.Normal): TextStyle =
    MaterialTheme.typography.bodyMedium.copy(fontSize = size.sp, lineHeight = (size * 1.35f).sp, fontWeight = weight,
        letterSpacing = 0.sp)

private val dim: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
private val hairline: Color @Composable get() = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)

@Composable
private fun CardTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = homeText(15f, FontWeight.SemiBold))

@Composable
private fun Tag(text: String, content: Color, background: Color = content.copy(alpha = 0.15f)) {
    Text(text, Modifier.background(background, CircleShape).padding(horizontal = 10.dp, vertical = 3.dp),
        color = content, style = homeText(12f, FontWeight.SemiBold))
}

/** The waist's trend and what to do about it; [loggedToday] replaces the way to check in. */
@Composable
internal fun WaistSummary(progress: ProgressUiState, loggedToday: Boolean, open: () -> Unit, checkIn: () -> Unit) {
    val body = progress.body
    val card = waistCard(progress.waistStatus, body)
    GlassSurface(HomeCardShape, Modifier.fillMaxWidth(), open) {
        Column {
            Column(Modifier.fillMaxWidth().padding(start = 15.dp, end = 15.dp, top = 11.dp, bottom = 3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CardTitle(stringResource(R.string.home_waist), Modifier.weight(1f))
                    card.tag?.let { tag ->
                        val text = waistTagText(tag, card.weeks)
                        when (tag) {
                            WaistTag.DOWN, WaistTag.GOAL_REACHED -> Tag(text, DeltaUp)
                            else -> Tag(text, RestOvertime, RestOvertimeFill)
                        }
                    }
                }
                val latest = body?.waist?.latest
                if (latest == null) Text(stringResource(if (body == null) R.string.no_check_ins else R.string.home_no_waist),
                    Modifier.padding(vertical = 4.dp), color = dim, style = homeText(13f))
                else Row(Modifier.fillMaxWidth()) {
                    Text(measure(latest), Modifier.alignByBaseline(),
                        style = homeText(36f, FontWeight.Light).copy(lineHeight = 1.1.em))
                    Text(" " + stringResource(R.string.home_cm), Modifier.alignByBaseline(), color = dim, style = homeText(15f))
                    card.aboveGoalCm?.let {
                        Text(stringResource(R.string.home_above_goal, measure(it)), Modifier.weight(1f).alignByBaseline(),
                            color = dim, textAlign = TextAlign.End, style = homeText(13f))
                    }
                }
                val points = progress.waistPoints
                if (points.isNotEmpty()) {
                    val goal = body?.goalCm
                    val description = listOfNotNull(
                        stringResource(R.string.home_waist_chart, measure(rounded(points.first().second)),
                            measure(rounded(points.last().second))),
                        goal?.let { stringResource(R.string.home_waist_chart_goal, measure(it)) },
                        card.tag?.let { waistTagText(it, card.weeks) },
                    ).joinToString(", ")
                    TrendChart(points, description, Modifier.fillMaxWidth().height(84.dp), goal,
                        goal?.let { stringResource(R.string.home_chart_goal, measure(it)) }, card.highlightFrom)
                }
                card.advice?.let {
                    val warn = it is WaistAdvice.Flat || it is WaistAdvice.Up || it == WaistAdvice.TooFast
                    Text(adviceText(it, progress.today), Modifier.padding(top = 4.dp),
                        color = if (warn) RestOvertime else dim, style = homeText(13.5f))
                }
            }
            HorizontalDivider(Modifier.padding(horizontal = 15.dp), color = hairline)
            Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(start = 15.dp, end = if (loggedToday) 15.dp else 3.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(weightLine(progress), Modifier.weight(1f).padding(vertical = 4.dp), style = homeText(13.5f))
                if (loggedToday) Text(stringResource(R.string.home_logged_today), color = dim, style = homeText(13f))
                else TextButton(onClick = checkIn) { Text(stringResource(R.string.home_check_in)) }
            }
        }
    }
}

/** Weekly means carry long fractions; a screen reader gets one decimal. */
private fun rounded(value: Double) = Math.round(value * 10) / 10.0

@Composable
private fun weightLine(progress: ProgressUiState): AnnotatedString {
    val weight = progress.body?.weight ?: return AnnotatedString("")
    val label = stringResource(R.string.home_weight)
    val latest = bodyMeasurement(weight.latest, stringResource(R.string.unit_kg))
    val rate = weight.perWeek?.let { stringResource(R.string.home_weight_rate, weeklyChange(it)) }
    val quiet = SpanStyle(color = dim)
    return buildAnnotatedString {
        append("$label ")
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(latest) }
        if (rate != null) withStyle(quiet) { append(" $rate") }
    }
}

@Composable
private fun waistTagText(tag: WaistTag, weeks: Int?): String = when (tag) {
    WaistTag.UP -> stringResource(R.string.home_tag_up)
    WaistTag.FLAT -> pluralStringResource(R.plurals.home_tag_flat, weeks ?: 0, weeks ?: 0)
    WaistTag.DOWN -> stringResource(R.string.home_tag_down)
    WaistTag.GOAL_REACHED -> stringResource(R.string.home_tag_goal)
    WaistTag.TOO_FAST -> stringResource(R.string.home_tag_too_fast)
}

@Composable
private fun adviceText(advice: WaistAdvice, today: LocalDate): String = when (advice) {
    is WaistAdvice.Flat -> advice.since?.let { stringResource(R.string.home_advice_flat_since, sinceText(it)) }
        ?: pluralStringResource(R.plurals.home_advice_flat_weeks, advice.weeks ?: 0, advice.weeks ?: 0)
    is WaistAdvice.Up -> advice.since?.let { stringResource(R.string.home_advice_up_since, sinceText(it)) }
        ?: stringResource(R.string.home_advice_up)
    is WaistAdvice.OnCourse -> stringResource(R.string.home_advice_on_course, measure(advice.goalCm), coachDate(advice.on, today))
    WaistAdvice.TooFast -> stringResource(R.string.home_advice_too_fast)
    WaistAdvice.GoalReached -> stringResource(R.string.home_advice_goal)
    WaistAdvice.NoTrend -> stringResource(R.string.home_advice_no_trend)
}

@Composable
private fun sinceText(since: Since): String = stringResource(when (since.part) {
    MonthPart.EARLY -> R.string.home_since_early
    MonthPart.MID -> R.string.home_since_mid
    MonthPart.LATE -> R.string.home_since_late
}, since.month.getDisplayName(DateStyle.FULL, Locale.ENGLISH))

/** "Holding" or "Slipping", and what is worth doing about it; [hasToday] when the day has lifts. */
@Composable
internal fun StrengthSummary(strength: Strength, names: Map<String, String>, hasToday: Boolean, open: () -> Unit) {
    GlassSurface(HomeCardShape, Modifier.fillMaxWidth(), open) {
        Column(Modifier.padding(horizontal = 15.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CardTitle(stringResource(R.string.strength), Modifier.weight(1f))
                strength.slipping?.let {
                    if (it) Tag(stringResource(R.string.home_slipping), DeltaDown)
                    else Tag(stringResource(R.string.home_holding), DeltaUp)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(strengthLine(strength, names, hasToday), Modifier.weight(1f), style = homeText(13.5f))
                Icon(painterResource(R.drawable.ic_expand_more), null, Modifier.size(18.dp).rotate(-90f), tint = dim)
            }
        }
    }
}

@Composable
private fun strengthLine(strength: Strength, names: Map<String, String>, hasToday: Boolean): AnnotatedString {
    strength.alert?.let {
        val color = if (it.kind == DipAlertKind.NOTICE) MaterialTheme.colorScheme.onSurface else DeltaDown
        return buildAnnotatedString { withStyle(SpanStyle(color = color)) { append(dipAlertText(it, names)) } }
    }
    if (strength.slipping == null) return AnnotatedString(stringResource(R.string.no_finished_workouts))
    val ready = strength.ready.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.home_ready, it, it) }
    val today = if (hasToday) stringResource(R.string.home_today) else null
    // A name keeps its capital when it opens the line.
    val down = strength.down.map { if (ready == null && it == strength.down.first()) it else midSentence(it) }
    val slipping = when (down.size) {
        0 -> null
        1 -> stringResource(R.string.home_slipping_one, down[0])
        2 -> stringResource(R.string.home_slipping_two, down[0], down[1])
        else -> stringResource(R.string.home_slipping_more, down[0], down.size - 1)
    }
    if (ready == null && slipping == null) return AnnotatedString(stringResource(R.string.home_nothing_to_change))
    return buildAnnotatedString {
        if (ready != null) {
            withStyle(SpanStyle(color = DeltaUp)) { append(ready) }
            if (today != null) append(" $today")
            if (slipping != null) append(", ")
        }
        if (slipping != null) withStyle(SpanStyle(color = DeltaDown)) { append(slipping) }
    }
}

/** The card about today, tinted. */
@Composable
private fun TodayCard(modifier: Modifier = Modifier, spacing: Dp = 0.dp, content: @Composable ColumnScope.() -> Unit) {
    GlassSurface(HomeCardShape, modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
            .padding(start = 15.dp, end = 15.dp, top = 10.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(spacing), content = content)
    }
}

/** The card's name, with a short fact at the far end. */
@Composable
private fun TodayTitle(title: String, note: String? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, Modifier.weight(1f).alignByBaseline(), style = homeText(22f, FontWeight.SemiBold))
        if (note != null) Text(note, Modifier.alignByBaseline(), color = dim, style = homeText(13f))
    }
}

/** A name and its value on a line of their own, under a hairline; tappable with [open]. */
@Composable
private fun FactRow(label: String, value: String, color: Color, open: (() -> Unit)? = null) {
    HorizontalDivider(color = hairline)
    Row(Modifier.fillMaxWidth().heightIn(min = if (open == null) 40.dp else 48.dp)
        .then(if (open == null) Modifier.semantics(mergeDescendants = true) {} else Modifier.clickable(role = Role.Button, onClick = open)),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = homeText(15f))
        Text(value, color = color, style = homeText(14f, FontWeight.SemiBold))
    }
}

@Composable
private fun TomorrowLine(name: String?) {
    if (name != null) Text(stringResource(R.string.home_tomorrow, name), Modifier.fillMaxWidth().padding(top = 6.dp),
        color = dim, textAlign = TextAlign.Center, style = homeText(13f))
}

@Composable
private fun MainButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 56.dp), enabled) {
        Text(text, style = homeText(17f, FontWeight.SemiBold), textAlign = TextAlign.Center)
    }
}

/** The day's workout before Start: its rows with last time's loads, and Start at the foot. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WorkoutToday(workout: HomeWorkout, marks: (String) -> List<Mark>, modifier: Modifier, reset: () -> Unit,
                          reorder: () -> Unit, openExercise: (String) -> Unit, start: () -> Unit) {
    TodayCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.Bottom) {
                Text(workout.name, style = homeText(22f, FontWeight.SemiBold))
                workout.usualMinutes?.let {
                    Text(stringResource(R.string.home_usual_minutes, it), Modifier.padding(bottom = 2.dp), color = dim,
                        style = homeText(13f))
                }
            }
            // Set out by the button's own padding, so the words end where the loads do.
            Row(Modifier.offset(x = 12.dp)) {
                if (workout.edited) TextButton(onClick = reset) { Text(stringResource(R.string.home_reset)) }
                TextButton(onClick = reorder) { Text(stringResource(R.string.home_reorder)) }
            }
        }
        workout.exercises.forEach { exercise -> ExerciseLine(exercise, marks(exercise.row.exerciseId), openExercise) }
        Spacer(Modifier.weight(1f))
        MainButton(stringResource(R.string.home_start, workout.name), Modifier.padding(top = 6.dp),
            enabled = workout.exercises.isNotEmpty(), onClick = start)
    }
}

@Composable
private fun ExerciseLine(exercise: HomeExercise, marks: List<Mark>, open: (String) -> Unit) {
    val labels = marks.map {
        when (it) {
            Mark.GO_UP -> stringResource(R.string.home_mark_go_up) to DeltaUp
            Mark.SLIPPING -> stringResource(R.string.home_mark_slipping) to DeltaDown
            Mark.COACH -> stringResource(R.string.home_mark_coach) to MaterialTheme.colorScheme.primary
        }
    }
    val name = buildAnnotatedString {
        append(exercise.row.exerciseName)
        labels.forEach { (label, color) ->
            append("  ")
            withStyle(SpanStyle(color = color, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)) { append(label) }
        }
    }
    HorizontalDivider(color = hairline)
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { open(exercise.row.exerciseId) },
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), style = homeText(15f))
        Text(if (exercise.row.plannedSets == null) stringResource(R.string.home_added) else editorPlan(exercise.row),
            color = dim, style = homeText(12f))
        Text(sessionPlanLoad(exercise.lastLoad, exercise.unit.name.lowercase(), substituted = false)
            ?: stringResource(R.string.home_no_load),
            Modifier.widthIn(min = 64.dp), textAlign = TextAlign.End, style = homeText(14f, FontWeight.SemiBold))
    }
}

/** A running workout: how far it is, and the set the logger would offer next. */
@Composable
internal fun RunningToday(session: WorkoutUiState.Session, resume: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(session.row.id) {
        while (true) { now = System.currentTimeMillis(); delay(1000) }
    }
    val sets = session.exercises.flatMap { it.sets }
    val next = nextSet(session.exercises.map { ExerciseCompletion(it.row.id, it.row.plannedSets, it.sets.size) },
        newestTimedSet(sets)?.sessionExerciseId)
    val name = next?.let { set -> session.exercises.first { it.row.id == set.exerciseId }.row.exerciseName }
    val line = when {
        next == null || name == null -> stringResource(R.string.all_sets_done)
        next.of == null -> stringResource(R.string.home_next_set_extra, name, next.number)
        else -> stringResource(R.string.home_next_set, name, next.number, next.of)
    }
    TodayCard(spacing = 8.dp) {
        TodayTitle(session.row.title, elapsedWorkoutText(session.row.startedAt, now, session.row.status))
        SetProgress(session.exercises)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(line, Modifier.weight(1f).alignByBaseline(), style = homeText(15f))
            restState(now, session.row.status, sets)?.let {
                Text(stringResource(R.string.home_rest, restText(it.elapsedS)), Modifier.alignByBaseline(), color = dim,
                    style = homeText(13f))
            }
        }
        MainButton(stringResource(R.string.home_resume), onClick = resume)
    }
}

/** One segment per planned or logged set, grouped by exercise. */
@Composable
private fun SetProgress(exercises: List<ExerciseUi>) {
    val logged = exercises.sumOf { it.sets.size }
    val planned = exercises.sumOf { maxOf(it.row.plannedSets ?: 0, it.sets.size) }
    val description = stringResource(R.string.home_sets_progress, logged, planned)
    val done = MaterialTheme.colorScheme.primary
    val waiting = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    Row(Modifier.fillMaxWidth().semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        exercises.forEach { exercise ->
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(maxOf(exercise.row.plannedSets ?: 0, exercise.sets.size, 1)) {
                    Box(Modifier.weight(1f).height(7.dp)
                        .background(if (it < exercise.sets.size) done else waiting, RoundedCornerShape(4.dp)))
                }
            }
        }
    }
}

/** A finished workout that waits for Done; its own screen has Upload and the review. */
@Composable
internal fun FinishedToday(row: SessionRow, open: () -> Unit) {
    val status = when (row.status) {
        "finished" -> if (row.uploadRequested) R.string.upload_pending else R.string.saved_not_uploaded
        "pushed" -> null
        else -> R.string.home_needs_decision
    }
    TodayCard(spacing = 8.dp) {
        TodayTitle(row.title)
        status?.let { Text(stringResource(it), color = dim, style = homeText(13f)) }
        MainButton(stringResource(R.string.home_see_workout), onClick = open)
    }
}

/** After training: what moved since last time, and what comes tomorrow. No second Start. */
@Composable
internal fun DoneCard(done: DoneToday, tomorrow: String?, open: () -> Unit) {
    val count = done.exercises.sumOf { it.sets.size }
    val sets = pluralStringResource(R.plurals.home_sets, count, count)
    TodayCard {
        TodayTitle(stringResource(R.string.home_done_title, done.title),
            done.minutes?.takeIf { it > 0 }?.let { stringResource(R.string.home_minutes_and_sets, it, sets) } ?: sets)
        Spacer(Modifier.height(6.dp))
        if (done.light) FactRow(stringResource(R.string.home_light_day), stringResource(R.string.home_not_compared), dim)
        else doneRows(done.exercises).forEach { row ->
            when (row) {
                is DoneRow.One -> FactRow(row.name, movedText(row.moved), movedColor(row.moved))
                is DoneRow.Unchanged -> FactRow(
                    pluralStringResource(if (row.all) R.plurals.home_all_exercises else R.plurals.home_others, row.count, row.count),
                    stringResource(R.string.home_same_as_last), dim)
            }
        }
        OutlinedButton(open, Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp)) {
            Text(stringResource(R.string.home_see_workout), style = homeText(17f, FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface)
        }
        TomorrowLine(tomorrow)
    }
}

@Composable
private fun movedText(moved: Moved): String {
    fun sign(change: Double) = if (change > 0) "+" else "−"
    return when (moved) {
        is Moved.Load -> stringResource(R.string.home_change, sign(moved.change),
            sessionPlanLoad(abs(moved.change), moved.unit.name.lowercase(), substituted = false).orEmpty())
        is Moved.Reps -> pluralStringResource(R.plurals.home_change_reps, if (abs(moved.change) == 1.0) 1 else 2,
            sign(moved.change), measure(abs(moved.change)))
        is Moved.Seconds -> stringResource(R.string.home_change_seconds, sign(moved.change.toDouble()), abs(moved.change))
        Moved.Same -> stringResource(R.string.home_same)
        Moved.First -> stringResource(R.string.home_first_time)
    }
}

@Composable
private fun movedColor(moved: Moved): Color {
    val change = when (moved) {
        is Moved.Load -> moved.change
        is Moved.Reps -> moved.change
        is Moved.Seconds -> moved.change.toDouble()
        Moved.Same, Moved.First -> return dim
    }
    return if (change > 0) DeltaUp else DeltaDown
}

/** Sunday: the week in four lines. [openNote] is null without a coach brief. */
@Composable
internal fun RestDayCard(week: WeekPlan, waist: WaistCard, strength: Strength, tomorrow: String?, openNote: (() -> Unit)?) {
    TodayCard {
        TodayTitle(stringResource(R.string.home_rest_day),
            if (week.done == week.slots.size) stringResource(R.string.home_week_complete) else null)
        Spacer(Modifier.height(6.dp))
        FactRow(stringResource(R.string.home_rest_workouts),
            stringResource(R.string.home_rest_count, week.done, week.slots.size), MaterialTheme.colorScheme.onSurface)
        waist.tag?.let { tag ->
            val weeks = waist.weeks ?: 0
            val text = when (tag) {
                WaistTag.UP -> stringResource(R.string.home_rest_up)
                WaistTag.FLAT -> pluralStringResource(R.plurals.home_rest_flat, weeks, weeks)
                WaistTag.DOWN -> stringResource(R.string.home_rest_down)
                WaistTag.GOAL_REACHED -> stringResource(R.string.home_rest_goal)
                WaistTag.TOO_FAST -> stringResource(R.string.home_rest_too_fast)
            }
            FactRow(stringResource(R.string.home_waist), text,
                if (tag == WaistTag.DOWN || tag == WaistTag.GOAL_REACHED) DeltaUp else RestOvertime)
        }
        strength.slipping?.let { slipping ->
            val word = stringResource(if (slipping) R.string.home_rest_slipping else R.string.home_rest_holding)
            FactRow(stringResource(R.string.strength),
                if (strength.ready > 0) stringResource(R.string.home_rest_ready, word, strength.ready) else word,
                if (slipping) DeltaDown else DeltaUp)
        }
        openNote?.let {
            FactRow(stringResource(R.string.home_rest_coach), stringResource(R.string.home_read),
                MaterialTheme.colorScheme.onSurface, it)
        }
        TomorrowLine(tomorrow)
    }
}
