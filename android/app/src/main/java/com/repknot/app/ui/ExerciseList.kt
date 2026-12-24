package com.repknot.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** How far the exercise list is out: 0 hidden, 1 open. [open] is where it is going. */
internal class PullDownState(private val scope: CoroutineScope, private val opened: MutableState<Boolean>) {
    private val shown = Animatable(if (opened.value) 1f else 0f)
    val open get() = opened.value
    val fraction get() = shown.value

    fun settle(open: Boolean) {
        opened.value = open
        scope.launch { shown.animateTo(if (open) 1f else 0f, tween(260)) }
    }

    /** Follows the finger. */
    fun drag(to: Float) {
        scope.launch { shown.snapTo(to.coerceIn(0f, 1f)) }
    }
}

/** The list that slides out over a scrim, from behind the progress line drawn after it. */
@Composable
internal fun ExerciseList(
    state: PullDownState, rows: List<ExerciseListRow>, session: WorkoutUiState.Session, vm: WorkoutViewModel,
    choose: (String) -> Unit, editWorkout: () -> Unit, finish: () -> Unit, discard: () -> Unit,
) {
    val visible by remember(state) { derivedStateOf { state.fraction > 0f } }
    if (!visible && !state.open) return
    var height by remember { mutableIntStateOf(0) }
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = state.fraction }.background(Color.Black.copy(alpha = 0.6f))
            .clickable(remember { MutableInteractionSource() }, indication = null) { state.settle(false) }
            .clearAndSetSemantics {})
        Column(Modifier.fillMaxWidth()
            .graphicsLayer {
                translationY = -(1f - state.fraction) * height
                alpha = if (height == 0) 0f else 1f
            }
            .pointerInput(state) {
                // A swipe up closes, once the list cannot scroll further down.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var closing = false
                    var up = 0f
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                        val drag = change.position - down.position
                        if (!change.pressed) {
                            if (closing) {
                                // A cancelled pointer arrives as an already consumed release.
                                state.settle(change.isConsumed || up > -40.dp.toPx())
                                change.consume()
                            }
                            break
                        }
                        if (!closing) {
                            if (drag.getDistance() < 9.dp.toPx()) continue
                            if (drag.y >= 0f || abs(drag.x) > abs(drag.y) || scroll.canScrollForward) break
                            closing = true
                        }
                        change.consume()
                        // The list moves with the pointer, so its own position is added back.
                        up = minOf(0f, drag.y - (1f - state.fraction) * height)
                        state.drag(1f + up / height.coerceAtLeast(1))
                    }
                }
            }
            .onSizeChanged { height = it.height }
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(top = 44.dp, bottom = 16.dp)) {
            Text(session.row.title, Modifier.padding(horizontal = 20.dp, vertical = 6.dp).semantics { heading() },
                style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f, fill = false).verticalScroll(scroll)) {
                rows.forEach { row ->
                    ExerciseRow(row) { choose(row.id) }
                    if (row.dividerAfter) HorizontalDivider(Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(R.string.edit_workout to editWorkout, R.string.finish_workout to finish).forEach { (label, action) ->
                        FilledTonalButton(action, Modifier.weight(1f).heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)) {
                            Text(stringResource(label), textAlign = TextAlign.Center)
                        }
                    }
                }
                LightDayItem(session.row, vm)
                if (session.row.discardable()) MenuItem(R.drawable.ic_delete, stringResource(R.string.discard_workout), discard,
                    color = MaterialTheme.colorScheme.error)
            }
        }
    }
}



@Composable
private fun ExerciseRow(row: ExerciseListRow, choose: () -> Unit) {
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val color = when {
        // Done reads as done, also while the logger still holds that exercise.
        row.finished -> dim.copy(alpha = 0.7f)
        row.current -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = choose)
        .clearAndSetSemantics { contentDescription = row.spoken }
        .heightIn(min = 52.dp).padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(22.dp), contentAlignment = Alignment.Center) {
            if (row.finished) Icon(painterResource(R.drawable.ic_note_done), contentDescription = null, Modifier.size(18.dp), tint = color)
            else Text("${row.number}", fontSize = 15.sp, color = if (row.current) color else dim)
        }
        Text(row.name, Modifier.weight(1f), fontSize = 18.sp, color = color,
            fontWeight = if (row.current) FontWeight.SemiBold else FontWeight.Normal, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(row.summary, Modifier.widthIn(max = 160.dp), fontSize = 14.sp, textAlign = TextAlign.End,
            color = if (row.current || row.finished) color else dim)
    }
}
