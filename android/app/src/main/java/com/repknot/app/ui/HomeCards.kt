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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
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
import androidx.compose.ui.unit.Constraints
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
import com.repknot.domain.DipAlertKind
import com.repknot.domain.Moved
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

/**
 * A name and its values on one line, the values at the far end, while they all fit. Else the name
 * takes its own line and the values go under it, the last one still at the end (large text).
 */
@Composable
internal fun FittingRow(modifier: Modifier = Modifier, byBaseline: Boolean = false, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val width = constraints.maxWidth
        val space = 10.dp.roundToPx()
        // Widths are asked first, so a height asked in advance comes out as measured.
        val widths = measurables.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val oneLine = widths.sum() + space * (widths.size - 1) <= width
        val values = measurables.drop(1).mapIndexed { i, value ->
            value.measure(Constraints(maxWidth = minOf(widths[i + 1], width)))
        }
        val taken = values.sumOf { it.width + space }
        val name = measurables.first().measure(Constraints(maxWidth = if (oneLine) (width - taken).coerceAtLeast(0) else width))
        // How far down each item of a line goes: onto a shared baseline, or to the middle.
        fun drops(items: List<Placeable>, shared: Boolean): Pair<List<Int>, Int> {
            val baselines = items.map { it[FirstBaseline] }
            if (shared && AlignmentLine.Unspecified !in baselines) {
                val drops = baselines.map { baselines.max() - it }
                return drops to (items.indices.maxOfOrNull { drops[it] + items[it].height } ?: 0)
            }
            val tallest = items.maxOfOrNull { it.height } ?: 0
            return items.map { (tallest - it.height) / 2 } to tallest
        }
        val upper = if (oneLine) listOf(name) + values else listOf(name)
        val (upperDrops, upperHeight) = drops(upper, oneLine && byBaseline)
        // A second line holds texts of different sizes, which read as one only on one baseline.
        val (lowerDrops, lowerHeight) = drops(if (oneLine) emptyList() else values, true)
        val height = maxOf(upperHeight + lowerHeight, constraints.minHeight)
        layout(width, height) {
            val top = (height - upperHeight - lowerHeight) / 2
            name.placeRelative(0, top + upperDrops.first())
            if (oneLine) {
                var end = width
                for (i in values.indices.reversed()) {
                    end -= values[i].width
                    values[i].placeRelative(end, top + upperDrops[i + 1])
                    end -= space
                }
            } else {
                var start = 0
                values.forEachIndexed { i, value ->
                    value.placeRelative(if (i == values.lastIndex) width - value.width else start,
                        top + upperHeight + lowerDrops[i])
                    start += value.width + space
                }
            }
        }
    }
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
                else FittingRow(Modifier.fillMaxWidth(), byBaseline = true) {
                    Row {
                        Text(measure(latest), Modifier.alignByBaseline(),
                            style = homeText(36f, FontWeight.Light).copy(lineHeight = 1.1.em))
                        Text(" " + stringResource(R.string.home_cm), Modifier.alignByBaseline(), color = dim, style = homeText(15f))
                    }
                    card.aboveGoalCm?.let {
                        Text(stringResource(R.string.home_above_goal, measure(it)), color = dim, style = homeText(13f))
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
            FittingRow(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(start = 15.dp, end = if (loggedToday) 15.dp else 3.dp)) {
                Text(weightLine(progress), Modifier.padding(vertical = 4.dp), style = homeText(13.5f))
                if (loggedToday) Text(stringResource(R.string.home_logged_today), Modifier.padding(vertical = 4.dp),
                    color = dim, style = homeText(13f))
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

// The card about today takes the height the screen leaves it (task 109).

private const val ROW = "row"
private const val FOOT = "foot"
/** The most a row grows to share a tall card's spare height. */
private val ROW_GROWTH = 16.dp

/** The card about today, tinted: its [ROW] children share the height it has to spare, and the
 *  [FOOT] child, the last one, sits at the bottom. */
@Composable
private fun TodayCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
    GlassSurface(HomeCardShape, modifier.fillMaxWidth()) {
        Layout(content, Modifier.fillMaxWidth().background(tint)
            .padding(start = 15.dp, end = 15.dp, top = 10.dp, bottom = 12.dp)) { measurables, constraints ->
            val width = constraints.maxWidth
            val natural = Constraints(minWidth = width, maxWidth = width)
            val rows = measurables.map { if (it.layoutId == ROW) it.minIntrinsicHeight(width) else 0 }
            val others = measurables.map { if (it.layoutId == ROW) null else it.measure(natural) }
            val count = measurables.count { it.layoutId == ROW }
            val spare = constraints.minHeight - rows.sum() - others.sumOf { it?.height ?: 0 }
            val growth = if (count == 0) 0 else (spare / count).coerceIn(0, ROW_GROWTH.roundToPx())
            val placed = measurables.mapIndexed { i, child ->
                others[i] ?: child.measure(natural.copy(minHeight = rows[i] + growth))
            }
            val height = maxOf(constraints.minHeight, placed.sumOf { it.height })
            layout(width, height) {
                var y = 0
                placed.forEachIndexed { i, child ->
                    if (measurables[i].layoutId == FOOT) y = height - child.height
                    child.placeRelative(0, y)
                    y += child.height
                }
            }
        }
    }
}

/** What stays at the bottom of the day's card. */
@Composable
private fun TodayFoot(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.layoutId(FOOT).fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content)
}

/** The card's name, with a short fact at the far end. */
@Composable
private fun TodayTitle(title: String, note: String? = null) {
    FittingRow(Modifier.fillMaxWidth(), byBaseline = true) {
        Text(title, style = homeText(22f, FontWeight.SemiBold))
        if (note != null) Text(note, color = dim, style = homeText(13f))
    }
}

/** A line across the top of a row. */
private fun Modifier.ruled(color: Color) = drawBehind {
    val width = 1.dp.toPx()
    drawLine(color, Offset(0f, width / 2), Offset(size.width, width / 2), width)
}

/** A name and its value on a ruled line of the day's card; tappable with [open]. */
@Composable
private fun FactRow(label: String, value: String, modifier: Modifier = Modifier,
                    color: Color = MaterialTheme.colorScheme.onSurface, labelStyle: TextStyle = homeText(15f),
                    labelColor: Color = Color.Unspecified, minHeight: Dp = 36.dp, open: (() -> Unit)? = null) {
    val tap = if (open == null) Modifier.semantics(mergeDescendants = true) {}
        else Modifier.clickable(role = Role.Button, onClick = open)
    FittingRow(modifier.layoutId(ROW).ruled(hairline).fillMaxWidth().heightIn(min = if (open == null) minHeight else 48.dp)
        .then(tap)) {
        Text(label, color = labelColor, style = labelStyle)
        Text(value, color = color, style = homeText(14f, FontWeight.SemiBold))
    }
}

@Composable
private fun TomorrowLine(name: String?) {
    if (name != null) Text(stringResource(R.string.home_tomorrow, name), Modifier.fillMaxWidth(),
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
        TodayFoot {
            MainButton(stringResource(R.string.home_start, workout.name), enabled = workout.exercises.isNotEmpty(),
                onClick = start)
        }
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
    FittingRow(Modifier.ruled(hairline).fillMaxWidth().heightIn(min = 48.dp)
        .clickable(role = Role.Button) { open(exercise.row.exerciseId) }) {
        Text(name, style = homeText(15f))
        Text(if (exercise.row.plannedSets == null) stringResource(R.string.home_added) else editorPlan(exercise.row),
            color = dim, style = homeText(12f))
        Text(sessionPlanLoad(exercise.lastLoad, exercise.unit.name.lowercase(), substituted = false)
            ?: stringResource(R.string.home_no_load),
            Modifier.widthIn(min = 64.dp), textAlign = TextAlign.End, style = homeText(14f, FontWeight.SemiBold))
    }
}

/** A running workout: each exercise's sets so far, and the set the logger would offer next. */
@Composable
internal fun RunningToday(session: WorkoutUiState.Session, modifier: Modifier, resume: () -> Unit) {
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
    TodayCard(modifier) {
        TodayTitle(session.row.title, elapsedWorkoutText(session.row.startedAt, now, session.row.status))
        SetProgress(session.exercises)
        FittingRow(Modifier.fillMaxWidth().padding(bottom = 8.dp), byBaseline = true) {
            Text(line, style = homeText(15f))
            restState(now, session.row.status, sets)?.let {
                Text(stringResource(R.string.home_rest, restText(it.elapsedS)), color = dim, style = homeText(13f))
            }
        }
        session.exercises.forEach { exercise ->
            val progress = setsDone(exercise.sets.size, exercise.row.plannedSets)
            val count = progress.of?.let { stringResource(R.string.home_sets_of, progress.done, it) }
                ?: pluralStringResource(R.plurals.home_sets, progress.done, progress.done)
            val current = exercise.row.id == next?.exerciseId
            FactRow(exercise.row.exerciseName,
                if (progress.complete) stringResource(R.string.home_complete, count) else count,
                color = if (progress.complete) DeltaUp else dim,
                labelStyle = homeText(15f, if (current) FontWeight.SemiBold else FontWeight.Normal),
                labelColor = if (current) MaterialTheme.colorScheme.primary else Color.Unspecified)
        }
        TodayFoot { MainButton(stringResource(R.string.home_resume), onClick = resume) }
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
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics { contentDescription = description },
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

/** "52 min, 15 sets", the minutes only when the workout was timed. */
@Composable
private fun sessionFacts(minutes: Int?, exercises: List<DoneExercise>): String {
    val count = exercises.sumOf { it.sets.size }
    val sets = pluralStringResource(R.plurals.home_sets, count, count)
    return minutes?.takeIf { it > 0 }?.let { stringResource(R.string.home_minutes_and_sets, it, sets) } ?: sets
}

/** Every exercise and what it did against last time; a light day compares nothing. */
@Composable
private fun MovedRows(exercises: List<DoneExercise>, light: Boolean) {
    if (light) {
        FactRow(stringResource(R.string.home_light_day), stringResource(R.string.home_not_compared), color = dim)
        exercises.forEach {
            FactRow(it.name, pluralStringResource(R.plurals.home_sets, it.sets.size, it.sets.size), color = dim)
        }
    } else movedRows(exercises).forEach { row ->
        FactRow(row.name, row.moved?.let { movedText(it) } ?: stringResource(R.string.home_no_sets),
            color = row.moved?.let { movedColor(it) } ?: dim)
    }
}

/** A finished workout that waits for Done; its own screen has Upload and the review. */
@Composable
internal fun FinishedToday(session: WorkoutUiState.Session, modifier: Modifier, open: () -> Unit) {
    val row = session.row
    val status = when (row.status) {
        "finished" -> if (row.uploadRequested) R.string.upload_pending else R.string.saved_not_uploaded
        "pushed" -> null
        else -> R.string.home_needs_decision
    }
    val exercises = doneExercises(session.exercises)
    TodayCard(modifier) {
        TodayTitle(row.title, sessionFacts(timedMinutes(row), exercises))
        status?.let { Text(stringResource(it), Modifier.padding(bottom = 6.dp), color = dim, style = homeText(13f)) }
        MovedRows(exercises, row.light)
        TodayFoot { MainButton(stringResource(R.string.home_see_workout), onClick = open) }
    }
}

/** After training: what moved since last time, and what comes tomorrow. No second Start. */
@Composable
internal fun DoneCard(done: DoneToday, tomorrow: String?, modifier: Modifier, open: () -> Unit) {
    TodayCard(modifier) {
        TodayTitle(stringResource(R.string.home_done_title, done.title), sessionFacts(done.minutes, done.exercises))
        Spacer(Modifier.height(6.dp))
        MovedRows(done.exercises, done.light)
        TodayFoot {
            OutlinedButton(open, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.home_see_workout), style = homeText(17f, FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface)
            }
            TomorrowLine(tomorrow)
        }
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

/** Sunday: the week's workouts, then waist, strength and the coach. [openNote] is null without a
 *  coach brief. */
@Composable
internal fun RestDayCard(week: HomeWeek, waist: WaistCard, strength: Strength, tomorrow: String?, modifier: Modifier,
                         openNote: (() -> Unit)?) {
    val slots = week.plan.slots
    TodayCard(modifier) {
        TodayTitle(stringResource(R.string.home_rest_day),
            if (week.plan.done == slots.size) stringResource(R.string.home_week_complete) else null)
        Spacer(Modifier.height(6.dp))
        slots.forEach { slot ->
            val day = slot.doneOn?.dayOfWeek?.getDisplayName(DateStyle.SHORT, Locale.ENGLISH)
            val minutes = week.doneMinutes[slot.key]?.takeIf { it > 0 }
            val value = when {
                day == null -> stringResource(R.string.home_not_done)
                minutes == null -> day
                else -> stringResource(R.string.home_day_minutes, day, minutes)
            }
            FactRow(slot.name, value, color = if (day == null) dim else MaterialTheme.colorScheme.onSurface,
                labelStyle = homeText(14f), minHeight = 28.dp)
        }
        Spacer(Modifier.height(8.dp))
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
                color = if (tag == WaistTag.DOWN || tag == WaistTag.GOAL_REACHED) DeltaUp else RestOvertime)
        }
        strength.slipping?.let { slipping ->
            val word = stringResource(if (slipping) R.string.home_rest_slipping else R.string.home_rest_holding)
            FactRow(stringResource(R.string.strength),
                if (strength.ready > 0) stringResource(R.string.home_rest_ready, word, strength.ready) else word,
                color = if (slipping) DeltaDown else DeltaUp)
        }
        openNote?.let {
            FactRow(stringResource(R.string.home_rest_coach), stringResource(R.string.home_read), open = it)
        }
        TodayFoot { TomorrowLine(tomorrow) }
    }
}
