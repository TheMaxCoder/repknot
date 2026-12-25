package com.repknot.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.repknot.app.*
import com.repknot.app.R
import com.repknot.app.ui.theme.GlassSurface
import java.time.LocalDate
import java.time.format.TextStyle as DateStyle
import java.util.Locale

/**
 * The check-in card (task 109): two dials that start at the last readings, dimmed, and count once
 * swiped or typed. [change] takes the draft after each of those, [save] stores it, [other] opens the
 * full dialog; [close] is null while the card is due, which only saving ends.
 */
@Composable
internal fun CheckInCard(draft: CheckInDraft, lastOn: LocalDate?, morning: Boolean, change: (CheckInDraft) -> Unit,
                         save: () -> Unit, other: () -> Unit, close: (() -> Unit)?) {
    var typing by rememberSaveable { mutableStateOf<CheckInField?>(null) }
    typing?.let { field ->
        TypeValueDialog(
            stringResource(if (field == CheckInField.WEIGHT) R.string.check_in_weight else R.string.check_in_waist),
            draft.shown(field), decimal = true,
            accept = { text -> parseMeasurement(text)?.let(::measure) },
            dismiss = { typing = null }) { typed -> draft.confirmed(field, typed)?.let(change) }
    }
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    GlassSurface(HomeCardShape, Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(start = 15.dp, end = 15.dp, top = 11.dp, bottom = 2.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(if (morning) R.string.checkin_card_morning else R.string.checkin_card_later),
                    Modifier.weight(1f).alignByBaseline(), style = homeText(15f, FontWeight.SemiBold))
                lastOn?.let {
                    Text(stringResource(R.string.checkin_last, lastDay(it, draft.openedOn)), Modifier.alignByBaseline(),
                        color = dim, style = homeText(13f))
                }
            }
            // As on the logger, only this row keeps the back gesture off its swipes.
            Row(Modifier.fillMaxWidth().systemGestureExclusion()) {
                for (field in CheckInField.entries)
                    CheckInDial(field, draft, Modifier.weight(1f), change) { typing = field }
            }
            Button(save, Modifier.fillMaxWidth().padding(top = 2.dp).heightIn(min = 56.dp), enabled = draft.canSave) {
                Text(stringResource(if (draft.saved) R.string.checkin_saved else R.string.save),
                    style = homeText(17f, FontWeight.SemiBold))
            }
            Text(stringResource(R.string.checkin_hint), Modifier.fillMaxWidth().padding(top = 2.dp), color = dim,
                textAlign = TextAlign.Center, style = homeText(13f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = other, enabled = !draft.saved) { Text(stringResource(R.string.checkin_other)) }
                if (close != null) TextButton(onClick = close) { Text(stringResource(R.string.checkin_close)) }
            }
        }
    }
}

/** "today", the weekday within the last week, else the date. */
@Composable
private fun lastDay(date: LocalDate, today: LocalDate): String = when {
    date == today -> stringResource(R.string.checkin_last_today)
    date > today.minusDays(7) -> date.dayOfWeek.getDisplayName(DateStyle.SHORT, Locale.ENGLISH)
    else -> coachDate(date, today)
}

/** One number: the logger's swipe, ticks and typing dialog on a measurement. */
@Composable
private fun CheckInDial(field: CheckInField, draft: CheckInDraft, modifier: Modifier, change: (CheckInDraft) -> Unit,
                        type: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val current by rememberUpdatedState(draft)
    var travel by remember { mutableFloatStateOf(0f) }
    var swiping by remember { mutableStateOf(false) }
    var start by remember { mutableStateOf(Dial()) }
    val dial = draft.dial(field)
    val value = draft.shown(field)
    val name = stringResource(if (field == CheckInField.WEIGHT) R.string.checkin_weight else R.string.checkin_waist)
    val unit = stringResource(if (field == CheckInField.WEIGHT) R.string.unit_kg else R.string.checkin_cm_waist)
    val spoken = if (value.isEmpty()) stringResource(R.string.checkin_dial_empty, name)
        else stringResource(R.string.checkin_dial_value, name, value, stringResource(
            if (field == CheckInField.WEIGHT) R.string.unit_kg else R.string.home_cm))
    val state = stringResource(if (dial.set) R.string.checkin_dial_set else R.string.checkin_dial_unset)
    val typeLabel = stringResource(R.string.type_value, name.lowercase(Locale.ENGLISH))
    fun apply(next: CheckInDraft) {
        if (next.shown(field) != current.shown(field)) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
        if (next != current) change(next)
    }
    val number = dial.value?.toFloat() ?: 0f
    // Once saved the card only shows what it stored.
    val gestures = if (draft.saved) Modifier else Modifier.stepSwipe(24.dp,
        value = { start = current.dial(field); current.shown(field) },
        drag = { moved, active -> travel += moved * 0.62f; swiping = active }) { _, steps ->
        if (start.value == null) { type(); false }
        else { apply(current.swipedFrom(field, start, steps)); true }
    }
    Column(modifier.then(gestures)
        .semantics(mergeDescendants = true) {
            contentDescription = spoken
            stateDescription = state
            // As on the logger: TalkBack's volume keys and swipes give a position, only its direction is used.
            if (!draft.saved) {
                progressBarRangeInfo = ProgressBarRangeInfo(number, 0f..maxOf(100f, number * 2))
                setProgress { target -> if (target != number) apply(current.swiped(field, if (target > number) 1 else -1)); true }
            }
        }
        .clickable(enabled = !draft.saved, onClickLabel = typeLabel, role = Role.Button) { type() }
        .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.clearAndSetSemantics {}, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value.ifEmpty { "–" }, maxLines = 1, softWrap = false, fontSize = displaySize(48),
                fontWeight = FontWeight.Light, lineHeight = 1.em,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (dial.set) 1f else 0.45f))
            Text(unit, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = displaySize(13), lineHeight = 1.3.em)
            Ticks({ travel }, swiping)
        }
    }
}
