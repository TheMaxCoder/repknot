package com.repknot.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.repknot.app.ui.theme.DeltaDown
import com.repknot.app.ui.theme.DeltaUp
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

/** What one swipeable control shows and how it changes. */
internal class ControlSpec(
    val value: String,
    val unit: String,
    /** Value and unit as announced. */
    val spoken: String,
    val more: String,
    val less: String,
    val typeLabel: String,
    /** The value [Int] steps from [String]; null when there is nothing to step from, so it is typed. */
    val step: (String, Int) -> String?,
    val set: (String) -> Unit,
    val type: () -> Unit,
)

/**
 * One control: swipe sideways or tap a chevron to step, tap the number to type it.
 * [big] is the full-width reps control; the others stack the unit under the number.
 */
@Composable
internal fun LoggerControl(spec: ControlSpec, big: Boolean, modifier: Modifier = Modifier, delta: SetDelta = SetDelta.NONE) {
    val haptic = LocalHapticFeedback.current
    val current by rememberUpdatedState(spec)
    fun apply(next: String) {
        if (next == current.value) return
        current.set(next)
        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }
    fun step(steps: Int) { current.step(current.value, steps)?.let(::apply) ?: current.type() }
    Row(modifier.systemGestureExclusion().stepSwipe(if (big) 30.dp else 23.dp, { current.value }) { start, steps ->
        val next = current.step(start, steps)
        if (next == null) current.type() else apply(next)
        next != null
    }, verticalAlignment = Alignment.CenterVertically) {
        Chevron(R.drawable.ic_chevron_left, spec.less) { step(-1) }
        val adjustable = stringResource(R.string.adjustable)
        val comparison = when (delta) {
            SetDelta.UP -> stringResource(R.string.delta_better)
            SetDelta.SAME -> stringResource(R.string.delta_same)
            SetDelta.DOWN -> stringResource(R.string.delta_below)
            SetDelta.NONE -> null
        }
        val number = typedNumber(spec.value)?.toFloat() ?: 0f
        Box(Modifier.weight(1f).fillMaxHeight().semantics(mergeDescendants = true) {
            contentDescription = spec.spoken
            stateDescription = comparison ?: adjustable
            // TalkBack's volume keys and swipes arrive as a new position; only its direction is used.
            progressBarRangeInfo = ProgressBarRangeInfo(number, 0f..maxOf(100f, number * 2))
            setProgress { target -> if (target != number) step(if (target > number) 1 else -1); true }
        }.clickable(onClickLabel = spec.typeLabel, role = Role.Button) { current.type() }, contentAlignment = Alignment.Center) {
            val shown = spec.value.ifEmpty { "–" }
            val color = when (delta) { SetDelta.UP -> DeltaUp; SetDelta.DOWN -> DeltaDown; else -> MaterialTheme.colorScheme.onSurface }
            if (big) Row(Modifier.clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(shown, fontSize = displaySize(68), lineHeight = displaySize(72), fontWeight = FontWeight.Medium,
                    color = color, maxLines = 1)
                Column {
                    Text(spec.unit, fontSize = displaySize(21), maxLines = 1)
                    val mark = when (delta) { SetDelta.UP -> "↑"; SetDelta.DOWN -> "↓"; else -> null }
                    if (mark != null) Text(mark, fontSize = displaySize(18), fontWeight = FontWeight.Medium, color = color)
                }
            } else Column(Modifier.clearAndSetSemantics {}, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(shown, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                    autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = displaySize(30), stepSize = 1.sp),
                    lineHeight = 1.15.em())
                Text(spec.unit, fontSize = displaySize(15), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
        Chevron(R.drawable.ic_chevron_right, spec.more) { step(1) }
    }
}

private fun Double.em() = androidx.compose.ui.unit.TextUnit(toFloat(), androidx.compose.ui.unit.TextUnitType.Em)

@Composable
private fun Chevron(icon: Int, label: String, onClick: () -> Unit) {
    Box(Modifier.width(44.dp).fillMaxHeight().clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), label, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * A sideways swipe: starts after 9 dp, one step per [perStep], gives up when the finger moves mostly
 * vertically and restores the start value when cancelled. [move] returns false to end the gesture.
 */
@Composable
private fun Modifier.stepSwipe(perStep: Dp, value: () -> String, move: (String, Int) -> Boolean): Modifier {
    val latestValue by rememberUpdatedState(value)
    val latestMove by rememberUpdatedState(move)
    return pointerInput(perStep) {
        val slop = 9.dp.toPx()
        val stepPx = perStep.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val start = latestValue()
            var swiping = false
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
                if (!latestMove(start, sign(drag.x).toInt() * (abs(drag.x) / stepPx).roundToInt())) break
            }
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
