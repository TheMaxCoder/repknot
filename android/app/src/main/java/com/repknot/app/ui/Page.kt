package com.repknot.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// The layout Home and the pages behind it share (task 109).

/** The layout id of the child that fills what the screen leaves. */
internal const val GROWS = "grows"

/** A column at least [minHeight] tall, whose [GROWS] child takes what the others leave; anything
 *  taller simply runs on, into the scroll around it. */
@Composable
internal fun FillColumn(minHeight: Dp, spacing: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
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

/**
 * A page behind Home. It scrolls when it must, else its [GROWS] child fills the screen; [foot], the
 * page's main action, stays at the bottom under what scrolls.
 */
@Composable
internal fun Page(foot: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().imePadding()) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val viewport = maxHeight
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                FillColumn(viewport - 16.dp, 10.dp, Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)) {
                    content()
                }
            }
        }
        if (foot != null) Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)) {
            foot()
        }
    }
}

@Composable
internal fun PageTitle(text: String, modifier: Modifier = Modifier) = Text(text, modifier.semantics { heading() },
    style = homeText(26f, FontWeight.SemiBold).copy(lineHeight = 1.2.em))

/** "Wed 30 Dec", with the year when it is not this one. */
internal fun dayDate(date: LocalDate, today: LocalDate): String = date.format(
    DateTimeFormatter.ofPattern(if (date.year == today.year) "EEE d MMM" else "EEE d MMM yyyy", Locale.ENGLISH))
