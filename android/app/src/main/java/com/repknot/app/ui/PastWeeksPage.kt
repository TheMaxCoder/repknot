package com.repknot.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.repknot.app.*
import com.repknot.app.R
import com.repknot.app.ui.theme.GlassSurface
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Every recorded workout by week (task 109); a row says why only when it is not uploaded. */
@Composable
internal fun PastWeeksPage(history: HistoryUiState, today: LocalDate, openWorkout: (String) -> Unit) {
    val weeks = remember(history.sessions, history.dipSessionIds) { pastWeeks(history.sessions, history.dipSessionIds) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(key = "title") { PageTitle(stringResource(R.string.past_weeks)) }
        when {
            history.loading -> item(key = "loading") { CircularProgressIndicator() }
            history.error -> item(key = "error") { Text(stringResource(R.string.history_error), color = muted) }
            weeks.isEmpty() -> item(key = "none") { Text(stringResource(R.string.past_weeks_empty), color = muted) }
        }
        items(weeks, key = { it.monday.toString() }) { Week(it, today, openWorkout) }
    }
}

@Composable
private fun Week(week: PastWeek, today: LocalDate, openWorkout: (String) -> Unit) {
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val title = when (week.monday) {
        monday -> stringResource(R.string.past_weeks_this_week)
        monday.minusWeeks(1) -> stringResource(R.string.past_weeks_last_week)
        else -> stringResource(R.string.past_weeks_range, coachDate(week.monday, today), coachDate(week.monday.plusDays(6), today))
    }
    GlassSurface(HomeCardShape, Modifier.fillMaxWidth()) {
        Column(Modifier.padding(top = 11.dp, bottom = 4.dp)) {
            CardTitle(title, Modifier.padding(horizontal = 15.dp).padding(bottom = 2.dp))
            week.workouts.forEach { workout ->
                HorizontalDivider(Modifier.padding(horizontal = 15.dp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f))
                PastRow(workout, today) { openWorkout(workout.id) }
            }
        }
    }
}

@Composable
private fun PastRow(workout: PastWorkout, today: LocalDate, open: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val sets = pluralStringResource(R.plurals.home_sets, workout.sets, workout.sets)
    val facts = listOfNotNull(
        workout.minutes?.let { stringResource(R.string.home_minutes_and_sets, it, sets) } ?: sets,
        stringResource(R.string.light_day).takeIf { workout.light },
        stringResource(R.string.workout_broad_dip).takeIf { workout.dip },
    ).joinToString(" · ")
    Column(Modifier.fillMaxWidth().heightIn(min = 56.dp)
        .clickable(onClickLabel = stringResource(R.string.open_workout), role = Role.Button, onClick = open)
        .padding(horizontal = 15.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        FittingRow(Modifier.fillMaxWidth(), byBaseline = true) {
            Text(workout.title, style = homeText(15.5f, FontWeight.SemiBold))
            Text(dayDate(workout.date, today), color = muted, style = homeText(13f))
        }
        Text(facts, color = muted, style = homeText(13f))
        workout.state?.let {
            Text(uploadStateText(it), color = MaterialTheme.colorScheme.tertiary, style = homeText(13f))
        }
    }
}
