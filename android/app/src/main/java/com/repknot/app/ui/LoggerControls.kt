package com.repknot.app

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.em
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.repknot.app.ui.theme.DeltaDown
import com.repknot.app.ui.theme.DeltaUp
import com.repknot.data.SetRow
import com.repknot.domain.LoadUnit
import com.repknot.domain.SetDelta
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Very large numbers grow with the font setting only up to 1.2, or they push the controls off screen.
 * Converted through dp because Android 14+ scales large sp sizes non-linearly.
 */
@Composable
internal fun displaySize(size: Int): TextUnit = with(LocalDensity.current) { (size * minOf(fontScale, 1.2f)).dp.toSp() }

internal enum class Field { REPS, LOAD, RIR }

/** What one swipeable control shows and how it changes. */
internal class ControlSpec(
    val value: String,
    val unit: String,
    /** Value and unit as announced. */
    val spoken: String,
    val typeLabel: String,
    /** The value [Int] steps from [String]; null when there is nothing to step from, so it is typed. */
    val step: (String, Int) -> String?,
    val set: (String) -> Unit,
    val type: () -> Unit,
)

/**
 * The controls in one row: weight (none for bodyweight), reps and RIR. Only this row excludes the
 * system back gesture, since its swipes start near the edges.
 */
@Composable
internal fun LoggerControlRow(weight: ControlSpec?, reps: ControlSpec, rir: ControlSpec, repsDelta: SetDelta) {
    Row(Modifier.fillMaxWidth().heightIn(min = 112.dp).height(IntrinsicSize.Min).systemGestureExclusion(),
        verticalAlignment = Alignment.CenterVertically) {
        if (weight != null) LoggerControl(weight, big = false, Modifier.weight(1f).fillMaxHeight())
        LoggerControl(reps, big = true, Modifier.weight(1.3f).fillMaxHeight(), repsDelta)
        LoggerControl(rir, big = false, Modifier.weight(1f).fillMaxHeight())
    }
}

/**
 * One control: swipe sideways to step, tap to type. The ticks under it move with the finger.
 * [big] is the reps control.
 */
@Composable
private fun LoggerControl(spec: ControlSpec, big: Boolean, modifier: Modifier, delta: SetDelta = SetDelta.NONE) {
    val haptic = LocalHapticFeedback.current
    val current by rememberUpdatedState(spec)
    var travel by remember { mutableFloatStateOf(0f) }
    var swiping by remember { mutableStateOf(false) }
    fun apply(next: String) {
        if (next == current.value) return
        current.set(next)
        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }
    fun step(steps: Int) { current.step(current.value, steps)?.let(::apply) ?: current.type() }
    val adjustable = stringResource(R.string.adjustable)
    val comparison = when (delta) {
        SetDelta.UP -> stringResource(R.string.delta_better)
        SetDelta.SAME -> stringResource(R.string.delta_same)
        SetDelta.DOWN -> stringResource(R.string.delta_below)
        SetDelta.NONE -> null
    }
    val number = typedNumber(spec.value)?.toFloat() ?: 0f
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val color = when (delta) { SetDelta.UP -> DeltaUp; SetDelta.DOWN -> DeltaDown; else -> MaterialTheme.colorScheme.onSurface }
    Column(modifier.stepSwipe(24.dp, { current.value }, drag = { moved, active -> travel += moved * 0.62f; swiping = active }) { start, steps ->
        val next = current.step(start, steps)
        if (next == null) current.type() else apply(next)
        next != null
    }.semantics(mergeDescendants = true) {
        contentDescription = spec.spoken
        stateDescription = comparison ?: adjustable
        // TalkBack's volume keys and swipes arrive as a new position; only its direction is used.
        progressBarRangeInfo = ProgressBarRangeInfo(number, 0f..maxOf(100f, number * 2))
        setProgress { target -> if (target != number) step(if (target > number) 1 else -1); true }
    }.clickable(onClickLabel = spec.typeLabel, role = Role.Button) { current.type() }.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        val size = displaySize(if (big) 50 else 28)
        Column(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalAlignment = Alignment.CenterHorizontally) {
            // Both sizes sit in a box of the large height, so the unit labels line up.
            Box(Modifier.fillMaxWidth().height(with(LocalDensity.current) { displaySize(58).toDp() }), contentAlignment = Alignment.Center) {
                Text(spec.value.ifEmpty { "–" }, color = color, fontWeight = if (big) FontWeight.Medium else FontWeight.Normal,
                    maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                    autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = size, stepSize = 1.sp),
                    lineHeight = 1.1.em)
            }
            val mark = when (delta) { SetDelta.UP -> " ↑"; SetDelta.DOWN -> " ↓"; else -> "" }
            Text(spec.unit + mark, fontSize = displaySize(14), color = if (mark.isEmpty()) dim else color, maxLines = 1)
            Ticks({ travel }, swiping)
        }
    }
}

/** A faint ruler that shows the value can be swiped. */
@Composable
internal fun Ticks(travel: () -> Float, bright: Boolean) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val alpha by animateFloatAsState(if (bright) 1f else 0.32f, label = "ticks")
    Canvas(Modifier.padding(top = 9.dp).size(90.dp, 8.dp)) {
        val gap = 15.dp.toPx()
        var x = travel().mod(gap)
        while (x <= size.width) {
            // Fades out towards both ends.
            val fade = 1f - abs(x / size.width - 0.5f) * 2f
            drawRect(color.copy(alpha = alpha * fade), Offset(x, 0f), Size(1.5.dp.toPx(), size.height))
            x += gap
        }
    }
}

@Composable
internal fun ValueControls(exercise: ExerciseUi, values: LoggerValues, unit: LoadUnit, changed: Boolean, prefill: LoggerValues,
                     editing: SetRow?, change: (LoggerValues) -> Unit, type: (Field) -> Unit) {
    val index = editing?.let { set -> exercise.sets.indexOfFirst { it.id == set.id } } ?: exercise.sets.size
    // An untouched prefill previews nothing.
    val delta = if (changed && (editing != null || values != prefill))
        draftDelta(values, unit, index, exercise.comparison) else SetDelta.NONE
    val reps = stringResource(if (values.reps == "1") R.string.unit_rep else R.string.unit_reps)
    val rirMax = maxOf(10, editing?.rir ?: 0)
    fun spoken(value: String, name: String) = "$value $name"
    val repsField = stringResource(R.string.field_reps)
    val repsSpec = ControlSpec(values.reps, reps,
        if (values.reps.isEmpty()) stringResource(R.string.no_value, repsField) else spoken(values.reps, reps),
        stringResource(R.string.type_value, repsField),
        step = ::stepReps, set = { change(values.copy(reps = it)) }, type = { type(Field.REPS) })
    val weightSpec = if (unit == LoadUnit.BODYWEIGHT) null else {
        val name = editing?.takeIf { it.unit == null }?.let { stringResource(R.string.table_load) } ?: unitLabel(unit)
        val field = stringResource(R.string.field_weight)
        ControlSpec(values.load, name,
            if (values.load.isEmpty()) stringResource(R.string.no_value, field) else spoken(values.load, name),
            stringResource(R.string.type_value, field),
            step = { from, steps -> stepLoadText(from, steps, exercise.knownLoads[unit].orEmpty(), unit) },
            set = { change(values.copy(load = it)) }, type = { type(Field.LOAD) })
    }
    val rir = stringResource(R.string.field_rir)
    val rirSpec = ControlSpec(values.rir.toString(), rir, "$rir ${values.rir}", stringResource(R.string.type_value, rir),
        step = { from, steps -> stepRir(from.toInt(), steps, rirMax).toString() },
        set = { change(values.copy(rir = it.toInt())) }, type = { type(Field.RIR) })
    LoggerControlRow(weightSpec, repsSpec, rirSpec, delta)
}

@Composable
internal fun TypeField(field: Field, exercise: ExerciseUi, values: LoggerValues, unit: LoadUnit, editing: SetRow?,
                      dismiss: () -> Unit, change: (LoggerValues) -> Unit) {
    val rirMax = maxOf(10, editing?.rir ?: 0)
    when (field) {
        Field.REPS -> TypeValueDialog(stringResource(R.string.title_reps), values.reps, decimal = true,
            accept = { parseSetInput("", LoadUnit.BODYWEIGHT, it, "")?.let { input -> loggerNumber(input.reps) } },
            dismiss) { change(values.copy(reps = it)) }
        Field.LOAD -> TypeValueDialog(stringResource(R.string.title_weight, unitLabel(unit)), values.load, decimal = true,
            accept = { parseSetInput(it, unit, "1", "")?.load?.let(::loggerNumber) }, dismiss) { change(values.copy(load = it)) }
        Field.RIR -> TypeValueDialog(stringResource(R.string.title_rir, rirMax), values.rir.toString(), decimal = false,
            accept = { text -> text.trim().toIntOrNull()?.takeIf { it in 0..rirMax }?.toString() },
            dismiss) { change(values.copy(rir = it.toInt())) }
    }
}

/**
 * A sideways swipe: starts after 9 dp, one step per [perStep], gives up when the finger moves mostly
 * vertically and restores the start value when cancelled. [move] returns false to end the gesture.
 */
@Composable
internal fun Modifier.stepSwipe(perStep: Dp, value: () -> String, drag: (Float, Boolean) -> Unit,
                               move: (String, Int) -> Boolean): Modifier {
    val latestValue by rememberUpdatedState(value)
    val latestDrag by rememberUpdatedState(drag)
    val latestMove by rememberUpdatedState(move)
    return pointerInput(perStep) {
        val slop = 9.dp.toPx()
        val stepPx = perStep.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val start = latestValue()
            var swiping = false
            var last = 0f
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                val drag = change.position - down.position
                if (!change.pressed) {
                    // A cancelled pointer arrives as an already consumed release.
                    if (swiping && change.isConsumed) latestMove(start, 0)
                    if (swiping) change.consume()
                    break
                }
                if (!swiping) {
                    if (change.isConsumed || abs(drag.y) > slop && abs(drag.y) > abs(drag.x)) break
                    if (abs(drag.x) < slop) continue
                    swiping = true
                }
                change.consume()
                latestDrag(drag.x - last, true)
                last = drag.x
                if (!latestMove(start, sign(drag.x).toInt() * (abs(drag.x) / stepPx).roundToInt())) break
            }
            if (swiping) latestDrag(0f, false)
        }
    }
}

/** A typed value; [accept] returns the normalized text, or null while it is not valid. */
@Composable
internal fun TypeValueDialog(title: String, initial: String, decimal: Boolean, accept: (String) -> String?,
                             dismiss: () -> Unit, done: (String) -> Unit) {
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length)))
    }
    val focus = remember { FocusRequester() }
    val accepted = accept(field.text)
    fun confirm() { if (accepted != null) { done(accepted); dismiss() } }
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) },
        text = {
            OutlinedTextField(field, { field = it }, singleLine = true, modifier = Modifier.focusRequester(focus),
                keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
                    imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { confirm() }))
            LaunchedEffect(Unit) { focus.requestFocus() }
        },
        confirmButton = { TextButton(enabled = accepted != null, onClick = ::confirm) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.cancel)) } })
}

/** In place of the controls while a finished exercise is held: what opens next. */
@Composable
internal fun UpNext(next: ExerciseUi, then: List<String>) {
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().heightIn(min = 112.dp).semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(stringResource(R.string.up_next), color = dim, fontSize = 14.sp)
        Text(next.row.exerciseName, fontSize = 21.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        val detail = upNextText(next.row)
        if (detail.isNotEmpty()) Text(detail, fontSize = 15.sp, textAlign = TextAlign.Center)
        if (then.isNotEmpty()) Text(stringResource(R.string.up_next_then, then.joinToString(", ")), color = dim,
            fontSize = 14.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun AllSetsDone() {
    Box(Modifier.fillMaxWidth().heightIn(min = 112.dp), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.all_sets_done), fontSize = 21.sp, fontWeight = FontWeight.Medium)
    }
}
