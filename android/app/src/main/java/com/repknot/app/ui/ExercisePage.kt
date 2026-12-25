package com.repknot.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.repknot.app.*
import com.repknot.app.R
import com.repknot.app.ui.theme.DeltaDown
import com.repknot.app.ui.theme.DeltaUp
import com.repknot.app.ui.theme.GlassSurface
import com.repknot.domain.CoachNoteItem
import com.repknot.domain.ExerciseProgress
import com.repknot.domain.ExerciseTrend
import com.repknot.domain.LoadUnit
import com.repknot.domain.TopSet
import com.repknot.domain.exerciseTrend
import java.time.LocalDate
import java.time.format.TextStyle as DateStyle
import java.util.Locale

/** How many sessions show before "All sessions". */
private const val RECENT_SESSIONS = 3

/**
 * One exercise (task 109): where it stands, its best and last top sets, how long it has been at the
 * load, the chart, the coach's note and every recorded session. [fallbackName] names one that was
 * never recorded.
 */
@Composable
internal fun ExercisePage(id: String, fallbackName: String?, history: HistoryUiState, progress: ProgressUiState,
                          notes: CoachNotesUiState, openWorkout: (String) -> Unit, openBrief: () -> Unit) {
    if (history.loading || progress.loading) {
        Page { CircularProgressIndicator() }
        return
    }
    val sessions = remember(history.sessions) { exerciseSessions(history.sessions, id) }
    val trend = remember(history.past) { exerciseTrend(history.past, id) }
    val item = progress.items.firstOrNull { it.exerciseId == id }
    val name = item?.name ?: history.sessions.firstNotNullOfOrNull { session ->
        session.exercises.firstOrNull { it.exerciseId == id }?.exerciseName?.takeIf { it.isNotBlank() }
    } ?: fallbackName
    if (name == null) {
        Page { Text(stringResource(if (history.error) R.string.history_error else R.string.exercise_gone)) }
        return
    }
    var all by rememberSaveable { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Page {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PageTitle(name, Modifier.weight(1f))
                item?.let { StatusTag(it) }
            }
            item?.let {
                // The chip already says "Holding steady", which its reason opens with too.
                Text(reasonText(it.reason).removePrefix("${groupLabel(it)} — ").replaceFirstChar(Char::uppercase),
                    color = muted, style = homeText(13.5f))
                flagText(it).forEach { flag ->
                    Text(flag, color = MaterialTheme.colorScheme.tertiary, style = homeText(13f))
                }
            }
        }
        trend?.let {
            BestAndLast(it, progress.today)
            ChartCard(it, progress.today)
        }
        CoachNoteCard(notes.activeItemsFor(id), openBrief)
        Sessions(sessions, all, progress.today, Modifier.layoutId(GROWS), { all = true }, openWorkout)
    }
}

@Composable
private fun StatusTag(item: ExerciseProgress) = Tag(groupLabel(item), when (progressGroup(item)) {
    ProgressGroup.NEEDS_A_LOOK -> DeltaDown
    ProgressGroup.READY, ProgressGroup.IMPROVING, ProgressGroup.HOLDING -> DeltaUp
    ProgressGroup.NOT_ENOUGH, ProgressGroup.NOT_RECENT -> MaterialTheme.colorScheme.onSurfaceVariant
})

/** The strongest and the newest top sets, side by side. */
@Composable
private fun BestAndLast(trend: ExerciseTrend, today: LocalDate) {
    val days = java.time.temporal.ChronoUnit.DAYS.between(trend.last.date, today)
    val on = when {
        days == 0L -> stringResource(R.string.checkin_last_today)
        days in 1..6 -> trend.last.date.dayOfWeek.getDisplayName(DateStyle.SHORT, Locale.ENGLISH)
        else -> coachDate(trend.last.date, today)
    }
    val label = stringResource(R.string.exercise_last, on)
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TopCard(stringResource(R.string.exercise_best), trend.best, trend.unit, Modifier.weight(1f).fillMaxHeight())
        TopCard(if (trend.last.light) stringResource(R.string.exercise_light, label) else label, trend.last, trend.unit,
            Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun TopCard(label: String, set: TopSet, unit: LoadUnit, modifier: Modifier) {
    val parts = topSetParts(set, unit)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val big = parts.load ?: parts.reps ?: parts.seconds ?: stringResource(R.string.home_no_load)
    val small = when {
        parts.load != null -> listOfNotNull(parts.unit,
            parts.reps?.let { "× $it" } ?: parts.seconds?.let { "× " + stringResource(R.string.exercise_seconds, it) })
            .joinToString(" ")
        parts.reps != null -> pluralStringResource(R.plurals.exercise_reps_word, if (parts.reps == "1") 1 else 2)
        parts.seconds != null -> stringResource(R.string.exercise_seconds_word)
        else -> ""
    }
    GlassSurface(RoundedCornerShape(16.dp), modifier) {
        Column(Modifier.padding(horizontal = 15.dp, vertical = 10.dp)) {
            Text(label, color = muted, style = homeText(13f))
            Text(buildAnnotatedString {
                withStyle(SpanStyle(fontSize = 34.sp, fontWeight = FontWeight.Light)) { append(big) }
                if (small.isNotEmpty()) withStyle(SpanStyle(fontSize = 15.sp, color = muted)) { append(" $small") }
            }, style = homeText(15f).copy(lineHeight = 40.sp))
        }
    }
}

/** How long it has been at the load, then the last sessions' top sets. */
@Composable
private fun ChartCard(trend: ExerciseTrend, today: LocalDate) {
    val chart = remember(trend) { exerciseChart(trend) } ?: return
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val unit = when (chart.line) {
        ChartValue.LOAD -> trend.unit.name.lowercase()
        ChartValue.REPS -> pluralStringResource(R.plurals.exercise_reps_word, 2)
        ChartValue.SECONDS -> stringResource(R.string.exercise_seconds_word)
    }
    val description = pluralStringResource(R.plurals.exercise_chart_description, chart.points.size, chart.points.size,
        measure(chart.points.first().value), measure(chart.points.last().value), unit)
    val caption = stringResource(when {
        chart.line == ChartValue.LOAD && chart.marks == ChartValue.REPS -> R.string.exercise_chart_weight_reps
        chart.line == ChartValue.LOAD -> R.string.exercise_chart_weight_seconds
        chart.marks == ChartValue.REPS -> R.string.exercise_chart_reps
        else -> R.string.exercise_chart_seconds
    })
    GlassSurface(HomeCardShape, Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 15.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            atLoad(trend)?.let {
                Text(pluralStringResource(R.plurals.exercise_at_load, it.sessions, it.load, it.sessions,
                    coachDate(it.since, today)), style = homeText(15f, FontWeight.SemiBold))
            }
            LoadChart(chart, description, Modifier.fillMaxWidth().height(160.dp))
            Text(caption, Modifier.fillMaxWidth(), color = muted, textAlign = TextAlign.Center, style = homeText(12.5f))
        }
    }
}

/** The open coach notes for this exercise, and the way to the whole brief. */
@Composable
private fun CoachNoteCard(items: List<CoachNoteItem>, openBrief: () -> Unit) {
    if (items.isEmpty()) return
    GlassSurface(HomeCardShape, Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 15.dp, end = 15.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { item ->
                val style = coachNoteStyle(item.kind)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(painterResource(style.icon), stringResource(style.label), Modifier.size(20.dp), tint = style.tint)
                    Text(item.text, style = homeText(14f))
                }
            }
            // The words line up with the note; the touch target runs to the card's edge.
            TextButton(onClick = openBrief, modifier = Modifier.offset(x = (-12).dp).heightIn(min = 48.dp)) {
                Text(stringResource(R.string.exercise_read_brief))
            }
        }
    }
}

/** Every recorded session, newest first, a row for each set; a session opens its workout. */
@Composable
private fun Sessions(sessions: List<ExerciseSession>, all: Boolean, today: LocalDate, modifier: Modifier,
                     showAll: () -> Unit, openWorkout: (String) -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    GlassSurface(HomeCardShape, modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Column {
                if (sessions.isEmpty()) Text(stringResource(R.string.exercise_no_sessions),
                    Modifier.padding(horizontal = 15.dp, vertical = 10.dp), color = muted)
                (if (all) sessions else sessions.take(RECENT_SESSIONS)).forEach { session ->
                    SessionSets(session, today) { openWorkout(session.id) }
                }
            }
            if (!all && sessions.size > RECENT_SESSIONS) TextButton(showAll, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(pluralStringResource(R.plurals.exercise_all_sessions, sessions.size, sessions.size))
            }
        }
    }
}

@Composable
private fun SessionSets(session: ExerciseSession, today: LocalDate, open: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val title = listOfNotNull(session.date?.let { dayDate(it, today) }, session.title).joinToString(", ")
    Column(Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .clickable(onClickLabel = stringResource(R.string.open_workout), role = Role.Button, onClick = open)
        .padding(horizontal = 15.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(if (session.light) stringResource(R.string.exercise_light, title) else title,
            style = homeText(13.5f, FontWeight.SemiBold))
        session.notes.forEach { Text(it, color = muted, style = homeText(12.5f)) }
        session.sets.forEach { set ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(set.number.toString(), Modifier.widthIn(min = 20.dp), color = muted, style = homeText(13.5f))
                Text(set.load ?: stringResource(R.string.home_no_load), Modifier.weight(1f),
                    style = homeText(14.5f, FontWeight.SemiBold))
                Text(amountText(set), Modifier.weight(1f), style = homeText(14f))
                Text(set.rir?.let { stringResource(R.string.prescription_rir, it.toString()) }.orEmpty(),
                    Modifier.widthIn(min = 44.dp), color = muted, textAlign = TextAlign.End, style = homeText(13f))
            }
            set.note?.let { Text(it, Modifier.padding(start = 28.dp), color = muted, style = homeText(12.5f)) }
        }
    }
}

/** "6 reps", "30 s", or both. */
@Composable
private fun amountText(set: SetLine): String {
    val reps = set.reps?.let {
        pluralStringResource(R.plurals.exercise_reps, if (it == 1.0) 1 else 2, plainNumber(it))
    }
    val seconds = set.durationS?.let { stringResource(R.string.exercise_seconds, it.toString()) }
    return listOfNotNull(reps, seconds).joinToString(" · ").ifEmpty { stringResource(R.string.home_no_load) }
}
