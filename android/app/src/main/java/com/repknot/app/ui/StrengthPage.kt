package com.repknot.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.repknot.app.*
import com.repknot.app.R
import com.repknot.app.ui.theme.DeltaDown
import com.repknot.app.ui.theme.DeltaUp
import com.repknot.app.ui.theme.GlassSurface
import com.repknot.app.ui.theme.GlassTint
import com.repknot.domain.DipAlert
import com.repknot.domain.DipAlertKind

/**
 * Every lift (task 109): the dip alert, a search, then Progress's groups with a small trend and the
 * last top set. Those not trained lately stay folded until asked for or searched.
 */
@Composable
internal fun StrengthPage(progress: ProgressUiState, history: HistoryUiState, openExercise: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var unfolded by rememberSaveable { mutableStateOf(false) }
    val recorded = remember(history.sessions) { historyExercises(history.sessions) }
    val groups = remember(progress.items, recorded, history.past, progress.today, query) {
        strengthGroups(progress.items, recorded, history.past, progress.today, query)
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val loading = progress.loading || history.loading
    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
        item(key = "title") { PageTitle(stringResource(R.string.strength), Modifier.padding(bottom = 10.dp)) }
        progress.dipAlert?.let { alert -> item(key = "dip") { DipCard(alert, progress.names) } }
        item(key = "search") { Search(query) { query = it } }
        if (loading) item(key = "loading") { CircularProgressIndicator(Modifier.padding(top = 12.dp)) }
        else if (groups.isEmpty()) item(key = "none") {
            Text(stringResource(if (query.isBlank()) R.string.no_finished_workouts else R.string.strength_not_found),
                Modifier.padding(top = 14.dp), color = muted)
        }
        if (!loading) groups.forEach { (group, rows) ->
            val folded = group == ProgressGroup.NOT_RECENT && !unfolded && query.isBlank()
            item(key = "group-${group.name}") {
                GroupHeader(group, rows.size, folded,
                    if (group == ProgressGroup.NOT_RECENT && query.isBlank()) ({ unfolded = !unfolded }) else null)
            }
            if (!folded) items(rows, key = { it.id }) { row ->
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f))
                    Lift(row, groupColor(group)) { openExercise(row.id) }
                }
            }
        }
    }
}

@Composable
private fun groupColor(group: ProgressGroup): Color = when (group) {
    ProgressGroup.NEEDS_A_LOOK -> DeltaDown
    ProgressGroup.READY, ProgressGroup.IMPROVING -> DeltaUp
    else -> MaterialTheme.colorScheme.primary
}

@Composable
private fun DipCard(alert: DipAlert, names: Map<String, String>) {
    val modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
    val content: @Composable () -> Unit = { Text(dipAlertText(alert, names), Modifier.padding(15.dp), style = homeText(14f)) }
    if (alert.kind == DipAlertKind.NOTICE) GlassSurface(HomeCardShape, modifier, content = content)
    else Card(modifier, HomeCardShape, CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer)) { content() }
}

@Composable
private fun Search(query: String, change: (String) -> Unit) {
    TextField(query, change, Modifier.fillMaxWidth().padding(bottom = 4.dp), singleLine = true,
        placeholder = { Text(stringResource(R.string.strength_find)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        shape = RoundedCornerShape(16.dp),
        colors = TextFieldDefaults.colors(focusedContainerColor = GlassTint, unfocusedContainerColor = GlassTint,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
}

/** A group's name; "Not trained recently" also counts and unfolds its lifts. */
@Composable
private fun GroupHeader(group: ProgressGroup, count: Int, folded: Boolean, toggle: (() -> Unit)?) {
    val color = when (group) {
        ProgressGroup.NEEDS_A_LOOK -> DeltaDown
        ProgressGroup.READY, ProgressGroup.IMPROVING -> DeltaUp
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(Modifier.fillMaxWidth()
        .then(if (toggle == null) Modifier else Modifier.heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = toggle)
            // A screen reader says whether it is folded.
            .semantics { if (folded) expand { toggle(); true } else collapse { toggle(); true } })
        .padding(top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (toggle == null) group.label else stringResource(R.string.strength_group_count, group.label, count),
            style = homeText(13.5f, FontWeight.SemiBold), color = color)
        if (toggle != null) Icon(painterResource(R.drawable.ic_expand_more), null,
            Modifier.padding(start = 2.dp).size(18.dp).rotate(if (folded) -90f else 0f), tint = color)
    }
}

/** A lift: its name, the top loads of its last sessions and the last top set. */
@Composable
private fun Lift(row: StrengthRow, color: Color, open: () -> Unit) {
    FittingRow(Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .clickable(onClickLabel = stringResource(R.string.open_exercise), role = Role.Button, onClick = open)) {
        Text(row.name, Modifier.padding(vertical = 8.dp), style = homeText(15f))
        Spark(row.spark, color)
        Text(row.last?.let { topSetLine(it) } ?: stringResource(R.string.home_no_load), Modifier.widthIn(min = 92.dp),
            textAlign = TextAlign.End, style = homeText(14f, FontWeight.SemiBold))
    }
}

/** "80 kg × 10", "14p × 15", "12 reps" or "30 s". */
@Composable
private fun topSetLine(set: TopSetParts): String {
    val amount = set.reps ?: set.seconds?.let { stringResource(R.string.exercise_seconds, it) }
    if (set.load != null) return listOfNotNull(set.load, set.unit).joinToString(" ") + amount?.let { " × $it" }.orEmpty()
    return set.reps?.let { pluralStringResource(R.plurals.exercise_reps, if (it == "1") 1 else 2, it) }
        ?: amount ?: stringResource(R.string.home_no_load)
}

@Composable
private fun Spark(values: List<Double>, color: Color) {
    Canvas(Modifier.size(64.dp, 24.dp)) {
        if (values.isEmpty()) return@Canvas
        val low = values.min()
        val high = values.max()
        val inset = 3.dp.toPx()
        fun point(i: Int) = Offset(
            if (values.size == 1) size.width - inset else inset + (size.width - 2 * inset) * i / (values.size - 1),
            if (high == low) size.height / 2
            else size.height - inset - ((size.height - 2 * inset) * (values[i] - low) / (high - low)).toFloat())
        for (i in 1..values.lastIndex) drawLine(color, point(i - 1), point(i), 1.5.dp.toPx(), StrokeCap.Round)
        drawCircle(color, 2.5.dp.toPx(), point(values.lastIndex))
    }
}
