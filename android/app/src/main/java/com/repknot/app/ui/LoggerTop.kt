package com.repknot.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Every exercise as a group of its sets, the current one taller and brighter, then the elapsed time. A tap opens the list. */
@Composable
internal fun ProgressLine(session: WorkoutUiState.Session, currentId: String?, now: () -> Long, open: () -> Unit,
                          modifier: Modifier = Modifier) {
    val description = stringResource(R.string.show_all_exercises)
    val index = session.exercises.indexOfFirst { it.row.id == currentId }
    val position = if (index < 0) "" else stringResource(R.string.workout_position, index + 1, session.exercises.size)
    // Reads the clock, but changes only once a minute.
    val elapsed by remember(now, session.row.startedAt, session.row.status) {
        derivedStateOf { elapsedWorkoutText(session.row.startedAt, now(), session.row.status).orEmpty() }
    }
    Row(modifier.fillMaxWidth().height(44.dp)
        .semantics {
            contentDescription = description
            stateDescription = position
        }
        .clickable(role = Role.Button, onClick = open),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        session.exercises.forEach { exercise ->
            SetSegments(exercise.sets.size, exercise.row.plannedSets, exercise.row.id == currentId, Modifier.weight(1f))
        }
        Text(elapsed, Modifier.padding(start = 4.dp).widthIn(min = 48.dp), fontSize = 15.sp, maxLines = 1)
    }
}

/** What the header shows at its end. */
internal sealed interface HeaderEnd {
    data class Counter(val text: String) : HeaderEnd
    data class Editing(val number: Int, val cancel: () -> Unit) : HeaderEnd
    data class Undo(val undo: () -> Unit) : HeaderEnd
}

/** The exercise name, which opens its sheet, and where its sets stand. */
@Composable
internal fun LoggerHeader(name: String, light: Boolean, end: HeaderEnd, next: () -> Unit, previous: () -> Unit, open: () -> Unit) {
    val description = stringResource(R.string.exercise_details, name)
    val nextLabel = stringResource(R.string.next_exercise_action)
    val previousLabel = stringResource(R.string.previous_exercise_action)
    val latestNext by rememberUpdatedState(next)
    val latestPrevious by rememberUpdatedState(previous)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).heightIn(min = 50.dp).clickable(role = Role.Button, onClick = open)
            .clearAndSetSemantics {
                contentDescription = description
                customActions = listOf(CustomAccessibilityAction(nextLabel) { latestNext(); true },
                    CustomAccessibilityAction(previousLabel) { latestPrevious(); true })
            }, verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f, fill = false), fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Icon(painterResource(R.drawable.ic_expand_more), contentDescription = null, Modifier.padding(start = 4.dp).size(22.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(Modifier.heightIn(min = 50.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            val dim = MaterialTheme.colorScheme.onSurfaceVariant
            if (light) Text(stringResource(R.string.light_day), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary)
            val link: @Composable (String, () -> Unit) -> Unit = { text, action ->
                Text(text, Modifier.clickable(role = Role.Button, onClick = action).heightIn(min = 44.dp)
                    .wrapContentHeight().padding(start = 12.dp), fontSize = 16.sp, textDecoration = TextDecoration.Underline)
            }
            when (end) {
                is HeaderEnd.Counter -> Text(end.text, fontSize = 15.sp, color = dim)
                is HeaderEnd.Editing -> {
                    Text(stringResource(R.string.editing_set, end.number), fontSize = 15.sp, color = dim)
                    link(stringResource(R.string.cancel), end.cancel)
                }
                is HeaderEnd.Undo -> link(stringResource(R.string.undo), end.undo)
            }
        }
    }
}

/** One segment per planned or logged set, rounded as a group; the open exercise's group is taller. */
@Composable
private fun SetSegments(done: Int, planned: Int?, current: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val waiting = colors.onSurface.copy(alpha = if (current) 0.34f else 0.16f)
    Row(modifier.height(if (current) 10.dp else 6.dp).clip(RoundedCornerShape(5.dp)),
        horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(maxOf(planned ?: 0, done, 1)) {
            Box(Modifier.weight(1f).fillMaxHeight().background(if (it < done) colors.primary else waiting))
        }
    }
}

/** The coach's note for this exercise, cut to two lines; the sheet it opens has every note in full. */
@Composable
internal fun CoachLine(text: String, open: () -> Unit) {
    Text(stringResource(R.string.coach_line, text), Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = open)
        .padding(top = 2.dp, bottom = 8.dp), style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary, maxLines = 2, overflow = TextOverflow.Ellipsis)
}
