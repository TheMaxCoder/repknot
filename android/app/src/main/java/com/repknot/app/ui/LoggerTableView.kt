package com.repknot.app

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.repknot.app.ui.theme.DeltaDown
import com.repknot.app.ui.theme.DeltaUp
import com.repknot.domain.SetDelta
import kotlin.math.roundToInt

private val SetColumn = 36.dp

/**
 * The plan line, column heads and one large row per set. Rows share the height left, between 48 and
 * 100 dp each, and scroll only when 48 dp rows do not fit. [next] is the row the next set lands in; it is kept in view.
 */
@Composable
internal fun LoggerTableView(table: LoggerTable, age: String?, next: Int?, scroll: ScrollState, modifier: Modifier = Modifier) {
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val line = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.Center) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp)
            .clearAndSetSemantics { contentDescription = table.plan.spoken },
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.preview_plan), color = dim, fontSize = 15.sp)
            Text(table.plan.reps, fontSize = 15.sp)
            Text(table.plan.rir, fontSize = 15.sp)
            Text(table.plan.load, fontSize = 15.sp)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp).clearAndSetSemantics {}) {
            Text(stringResource(R.string.sheet_set), Modifier.width(SetColumn), color = dim, fontSize = 13.sp, maxLines = 1)
            Text(when {
                !table.hasLast -> stringResource(R.string.no_previous_session)
                age == null -> stringResource(R.string.preview_last)
                else -> stringResource(R.string.table_last_age, age)
            }, Modifier.weight(1f), color = dim, fontSize = 13.sp)
            Text(stringResource(R.string.table_today), Modifier.weight(1f), color = dim, fontSize = 13.sp)
        }
        HorizontalDivider(color = line)
        BoxWithConstraints(Modifier.weight(1f, fill = false).fillMaxWidth()) {
            val height = (maxHeight / table.rows.size).coerceIn(48.dp, 100.dp)
            // Keeps the next set, or else the newest row, in view. Only the table moves, never the page.
            val focus = (next ?: table.rows.lastIndex).coerceAtMost(table.rows.lastIndex)
            var focused by remember { mutableStateOf(0 to 0) }
            LaunchedEffect(focus, table.rows.size, focused, scroll.maxValue) {
                val (top, bottom) = focused
                if (top < scroll.value) scroll.animateScrollTo(top)
                else if (bottom > scroll.value + scroll.viewportSize) scroll.animateScrollTo(bottom - scroll.viewportSize)
            }
            Column(Modifier.fillMaxWidth().verticalScroll(scroll)) {
                table.rows.forEachIndexed { index, row ->
                    if (index > 0) HorizontalDivider(color = line)
                    val tint = if (index == next) Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                        RoundedCornerShape(12.dp)) else Modifier
                    val place = if (index == focus) Modifier.onPlaced {
                        val top = it.positionInParent().y.roundToInt()
                        focused = top to top + it.size.height
                    } else Modifier
                    Row(place.fillMaxWidth().heightIn(min = height - 1.dp).then(tint).padding(horizontal = 4.dp)
                        .clearAndSetSemantics { contentDescription = row.spoken }, verticalAlignment = Alignment.CenterVertically) {
                        Text("${index + 1}", Modifier.width(SetColumn), color = dim, fontSize = 15.sp)
                        SetCell(row.last, dim, FontWeight.Light, Modifier.weight(1f))
                        SetCell(row.today, MaterialTheme.colorScheme.onSurface, FontWeight.SemiBold, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** A large value with its RIR beside it, and under that a load the plan line does not say. */
@Composable
private fun SetCell(set: LoggerSet?, color: Color, weight: FontWeight, modifier: Modifier) {
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (set == null) {
            Text("–", fontSize = displaySize(34), lineHeight = displaySize(40), color = dim.copy(alpha = 0.7f))
            return@Row
        }
        val tone = when (set.delta) { SetDelta.UP -> DeltaUp; SetDelta.DOWN -> DeltaDown; else -> color }
        val mark = when (set.delta) { SetDelta.UP -> "↑"; SetDelta.DOWN -> "↓"; else -> "" }
        Text(set.value + mark, Modifier.alignByBaseline(), fontSize = displaySize(38), lineHeight = displaySize(44),
            fontWeight = weight, color = tone, maxLines = 1, softWrap = false)
        Column(Modifier.alignByBaseline().weight(1f)) {
            set.rir?.let { Text(stringResource(R.string.table_rir, it), color = dim, fontSize = 14.sp, maxLines = 1, softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 14.sp, stepSize = 0.5.sp)) }
            // Two lines rather than a cut: a differing load or unit is never hidden.
            set.load?.let { Text(it, fontSize = 13.sp, lineHeight = 15.sp, maxLines = 2) }
        }
    }
}
