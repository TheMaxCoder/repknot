package com.repknot.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.repknot.app.ui.theme.RestOvertime
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** The values' range, the [goal] included, with air above and below, and never so narrow that noise
 *  would fill it. */
internal fun chartRange(values: List<Double>, goal: Double?): ClosedFloatingPointRange<Double> {
    val all = values + listOfNotNull(goal)
    val span = maxOf(all.max() - all.min(), 1.0)
    val middle = (all.max() + all.min()) / 2
    return (middle - span * 0.6)..(middle + span * 0.6)
}

/** The first of each month after [first], up to [last]. */
internal fun monthStarts(first: LocalDate, last: LocalDate): List<LocalDate> =
    generateSequence(first.withDayOfMonth(1).plusMonths(1)) { it.plusMonths(1) }.takeWhile { it <= last }.toList()

/**
 * Weekly values, oldest first, as a line with a dot at each: an optional dashed goal line, the
 * stretch from [highlightFrom] shaded and in the warning tone, and month names underneath.
 * [description] is what a screen reader says.
 */
@Composable
internal fun TrendChart(points: List<Pair<LocalDate, Double>>, description: String, modifier: Modifier = Modifier,
                        goal: Double? = null, goalLabel: String? = null, highlightFrom: LocalDate? = null) {
    val line = MaterialTheme.colorScheme.primary
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.typography.labelSmall.copy(color = quiet, letterSpacing = 0.sp)
    Canvas(modifier.semantics { contentDescription = description }) {
        if (points.isEmpty()) return@Canvas
        val first = points.first().first
        val last = points.last().first
        val days = ChronoUnit.DAYS.between(first, last).coerceAtLeast(1)
        val inset = 4.dp.toPx()
        val top = 4.dp.toPx()
        val bottom = size.height - measurer.measure("Jan", label).size.height - 2.dp.toPx()
        val range = chartRange(points.map { it.second }, goal)
        fun x(date: LocalDate) = if (points.size == 1) size.width - inset
            else inset + (size.width - 2 * inset) * ChronoUnit.DAYS.between(first, date) / days
        fun y(value: Double) =
            (bottom - (bottom - top) * (value - range.start) / (range.endInclusive - range.start)).toFloat()
        val at = points.map { Offset(x(it.first), y(it.second)) }
        // A point stands for its week, so the stretch starts at the point of the week it began in.
        val from = highlightFrom?.let { since ->
            val week = since.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            points.indexOfFirst { it.first >= week }.takeIf { it >= 0 }
        }
        if (from != null) drawRoundRect(RestOvertime.copy(alpha = 0.10f), Offset(at[from].x, top),
            Size(size.width - inset - at[from].x, bottom - top), CornerRadius(6.dp.toPx()))
        if (goal != null) {
            val level = y(goal)
            drawLine(quiet, Offset(inset, level), Offset(size.width - inset, level), 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
            if (goalLabel != null) {
                val text = measurer.measure(goalLabel, label)
                drawText(text, topLeft = Offset(inset, level - text.size.height))
            }
        }
        for (i in 1..at.lastIndex) drawLine(if (from != null && i > from) RestOvertime else line, at[i - 1], at[i],
            2.5.dp.toPx(), StrokeCap.Round)
        at.forEachIndexed { i, point ->
            drawCircle(if (from != null && i >= from) RestOvertime else line,
                if (i == at.lastIndex) 4.dp.toPx() else 2.2.dp.toPx(), point)
        }
        // Month names sit under their first day; the opening month only where there is room for it.
        fun month(date: LocalDate) = measurer.measure(date.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), label)
        val gap = 6.dp.toPx()
        var leftmost = size.width + gap
        monthStarts(first, last).map { it to month(it) }.asReversed().forEach { (date, text) ->
            val left = (x(date) - text.size.width / 2f).coerceIn(0f, (size.width - text.size.width).coerceAtLeast(0f))
            if (left + text.size.width + gap <= leftmost) {
                drawText(text, topLeft = Offset(left, bottom + 2.dp.toPx()))
                leftmost = left
            }
        }
        val opening = month(first)
        if (opening.size.width + gap <= leftmost) drawText(opening, topLeft = Offset(0f, bottom + 2.dp.toPx()))
    }
}
