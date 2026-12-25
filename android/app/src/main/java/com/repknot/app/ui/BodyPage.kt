package com.repknot.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.repknot.app.*
import com.repknot.app.R
import com.repknot.app.ui.theme.GlassSurface
import com.repknot.app.ui.theme.RestOvertime
import com.repknot.data.CheckInRow
import com.repknot.domain.BodySummary
import com.repknot.domain.BodyVerdict
import java.time.LocalDate
import kotlinx.coroutines.launch

/**
 * The body page (task 109): where the waist stands, its chart with the goal, the weight chart, the
 * existing rate and verdict lines, the check-ins (swipe to delete) and Check in.
 */
@Composable
internal fun BodyPage(progress: ProgressUiState, showDialog: Boolean, setShowDialog: (Boolean) -> Unit,
                      addCheckIn: (String, String, String, String) -> Boolean, delete: (String) -> Unit) {
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    if (showDialog) CheckInDialog(progress, addCheckIn) { setShowDialog(false) }
    progress.checkIns.firstOrNull { it.id == selectedId }?.let { row ->
        val dismiss = { selectedId = null }
        AlertDialog(
            onDismissRequest = dismiss,
            title = { Text(stringResource(R.string.delete_check_in_title)) },
            text = { Text(checkInLine(row)) },
            confirmButton = {
                TextButton(onClick = { dismiss(); delete(row.id) }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.cancel)) } },
        )
    }
    val card = waistCard(progress.waistStatus, progress.body)
    val foot: (@Composable () -> Unit)? = if (progress.loading) null else ({
        MainButton(stringResource(R.string.home_check_in)) { setShowDialog(true) }
    })
    Page(foot) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PageTitle(stringResource(R.string.body))
            card.tag?.let { WaistTagChip(it, card.weeks) }
        }
        if (progress.loading) CircularProgressIndicator() else {
            progress.body?.let {
                WaistChart(progress, it, card)
                WeightChart(progress, it)
            }
            CheckIns(progress, Modifier.layoutId(GROWS)) { selectedId = it }
        }
    }
}

@Composable
private fun WaistTagChip(tag: WaistTag, weeks: Int?) {
    val text = when (tag) {
        WaistTag.UP -> stringResource(R.string.body_waist_up)
        WaistTag.FLAT -> pluralStringResource(R.plurals.body_waist_flat, weeks ?: 0, weeks ?: 0)
        WaistTag.DOWN -> stringResource(R.string.body_waist_down)
        WaistTag.GOAL_REACHED -> stringResource(R.string.body_waist_goal)
        WaistTag.TOO_FAST -> stringResource(R.string.home_tag_too_fast)
    }
    WaistFlag(tag, text)
}

/** The latest reading and the goal, the 12 weeks, then the long and recent rates and the verdict. */
@Composable
private fun WaistChart(progress: ProgressUiState, body: BodySummary, card: WaistCard) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    GlassSurface(HomeCardShape, Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 15.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val waist = body.waist
            if (waist == null) Text(stringResource(R.string.home_no_waist), color = muted)
            else {
                FittingRow(Modifier.fillMaxWidth(), byBaseline = true) {
                    Row {
                        Text(measure(waist.latest), Modifier.alignByBaseline(),
                            style = homeText(36f, FontWeight.Light).copy(lineHeight = 1.1.em))
                        Text(" " + stringResource(R.string.home_cm), Modifier.alignByBaseline(), color = muted,
                            style = homeText(15f))
                    }
                    Text(stringResource(R.string.home_waist_chart_goal, measure(body.goalCm)), color = muted, style = homeText(13f))
                }
                if (progress.waistPoints.isNotEmpty()) {
                    val description = stringResource(R.string.home_waist_chart,
                        measure(tenth(progress.waistPoints.first().second)), measure(tenth(progress.waistPoints.last().second))) +
                        ", " + stringResource(R.string.home_waist_chart_goal, measure(body.goalCm))
                    TrendChart(progress.waistPoints, description, Modifier.fillMaxWidth().height(170.dp), body.goalCm,
                        stringResource(R.string.home_chart_goal, measure(body.goalCm)), card.highlightFrom)
                }
            }
            val stalled = card.tag == WaistTag.FLAT || card.tag == WaistTag.UP
            longRateLine(body, stalled).takeIf { it.isNotEmpty() }?.let { Text(it, style = homeText(13.5f)) }
            recentRateLine(body).takeIf { it.isNotEmpty() }?.let { Text(it, color = muted, style = homeText(13f)) }
            // A flat month under an "On track" verdict would say both at once: the flag speaks then.
            if (stalled) card.advice?.let { Text(adviceText(it, progress.today), color = RestOvertime, style = homeText(13.5f)) }
            else pageVerdict(body, card.tag, progress.declines, progress.recentDip).takeIf { it.isNotEmpty() }?.let {
                Text(it, style = homeText(13.5f), color = when (body.verdict) {
                    BodyVerdict.TOO_FAST, BodyVerdict.STALLED -> MaterialTheme.colorScheme.error
                    BodyVerdict.ON_TRACK, BodyVerdict.GOAL_REACHED -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                })
            }
        }
    }
}

@Composable
private fun WeightChart(progress: ProgressUiState, body: BodySummary) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    GlassSurface(HomeCardShape, Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 15.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val weight = body.weight
            if (weight == null) Text(stringResource(R.string.body_no_weight), color = muted)
            else {
                FittingRow(Modifier.fillMaxWidth(), byBaseline = true) {
                    CardTitle(stringResource(R.string.body_weight, bodyMeasurement(weight.latest, stringResource(R.string.unit_kg))))
                    weightTrendLine(body).takeIf { it.isNotEmpty() }?.let { Text(it, color = muted, style = homeText(13f)) }
                }
                if (progress.weightPoints.isNotEmpty()) TrendChart(progress.weightPoints,
                    stringResource(R.string.body_weight_chart, measure(tenth(progress.weightPoints.first().second)),
                        measure(tenth(progress.weightPoints.last().second))),
                    Modifier.fillMaxWidth().height(96.dp))
            }
        }
    }
}

/** Weekly means carry long fractions; a screen reader gets one decimal. */
private fun tenth(value: Double) = Math.round(value * 10) / 10.0

@Composable
private fun CheckIns(progress: ProgressUiState, modifier: Modifier, askDelete: (String) -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    GlassSurface(HomeCardShape, modifier.fillMaxWidth()) {
        Column(Modifier.padding(top = 11.dp, bottom = 6.dp)) {
            FittingRow(Modifier.fillMaxWidth().padding(horizontal = 15.dp).padding(bottom = 4.dp), byBaseline = true) {
                CardTitle(stringResource(R.string.body_check_ins))
                if (progress.checkIns.isNotEmpty()) Text(stringResource(R.string.body_swipe_to_delete), color = muted,
                    style = homeText(13f))
            }
            if (progress.pendingCheckInDeletion) Text(stringResource(R.string.check_in_delete_pending),
                Modifier.padding(horizontal = 15.dp, vertical = 4.dp), color = muted, style = homeText(13f))
            if (progress.checkIns.isEmpty()) Text(stringResource(R.string.no_check_ins),
                Modifier.padding(horizontal = 15.dp, vertical = 8.dp), color = muted)
            progress.checkIns.forEach { row ->
                // The swipe belongs to the check-in, not to the place in the list it happens to be.
                key(row.id) {
                    HorizontalDivider(Modifier.padding(horizontal = 15.dp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f))
                    CheckInItem(row, progress.today) { askDelete(row.id) }
                }
            }
        }
    }
}

/** One check-in: swiping left, or TalkBack's action, asks to delete it; the row stays until confirmed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CheckInItem(row: CheckInRow, today: LocalDate, askDelete: () -> Unit) {
    val swipe = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    val swiping = swipe.dismissDirection != SwipeToDismissBoxValue.Settled
    val delete = stringResource(R.string.delete)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    SwipeToDismissBox(swipe, enableDismissFromStartToEnd = false, onDismiss = {
        askDelete()
        scope.launch { swipe.reset() }
    }, backgroundContent = {
        if (swiping) Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 24.dp),
            contentAlignment = Alignment.CenterEnd) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
        }
    }) {
        Column(Modifier.fillMaxWidth()
            .background(if (swiping) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent)
            .heightIn(min = 48.dp)
            .semantics(mergeDescendants = true) {
                customActions = listOf(CustomAccessibilityAction(delete) { askDelete(); true })
            }
            .padding(horizontal = 15.dp, vertical = 6.dp), verticalArrangement = Arrangement.Center) {
            val date = runCatching { dayDate(LocalDate.parse(row.checkedOn), today) }.getOrDefault(row.checkedOn)
            FittingRow(Modifier.fillMaxWidth(), byBaseline = true) {
                Text(date, style = homeText(14.5f))
                Text(row.weightKg?.let { bodyMeasurement(it, stringResource(R.string.unit_kg)) }
                    ?: stringResource(R.string.home_no_load), Modifier.widthIn(min = 72.dp), style = homeText(14f))
                Text(row.waistCm?.let { bodyMeasurement(it, stringResource(R.string.home_cm)) }
                    ?: stringResource(R.string.home_no_load), Modifier.widthIn(min = 84.dp), textAlign = TextAlign.End,
                    style = homeText(14f, FontWeight.SemiBold))
            }
            val others = listOfNotNull(row.chestCm?.let { stringResource(R.string.body_chest, measure(it)) },
                row.armsCm?.let { stringResource(R.string.body_arms, measure(it)) },
                row.armsFlexedCm?.let { stringResource(R.string.body_arms_flexed, measure(it)) },
                row.legsCm?.let { stringResource(R.string.body_legs, measure(it)) })
            if (others.isNotEmpty()) Text(others.joinToString(" · "), color = muted, style = homeText(12.5f))
            if (row.pending) Text(stringResource(R.string.body_waiting), color = muted, style = homeText(12.5f))
        }
    }
}
