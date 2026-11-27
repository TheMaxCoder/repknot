package com.repknot.app

import com.repknot.domain.CoachNoteGroups
import com.repknot.domain.CoachNoteItem
import java.text.BreakIterator
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun coachDate(date: LocalDate, today: LocalDate): String = date.format(
    DateTimeFormatter.ofPattern(if (date.year == today.year) "d MMM" else "d MMM yyyy", Locale.ENGLISH))

fun coachNoteDate(publishedAt: String, zone: ZoneId, today: LocalDate): String? =
    runCatching { coachDate(OffsetDateTime.parse(publishedAt).atZoneSameInstant(zone).toLocalDate(), today) }.getOrNull()

fun kindLabel(kind: String): String = when (kind) {
    "progress" -> "Go up"
    "hold" -> "Hold"
    "technique" -> "Technique"
    "recovery" -> "Recovery"
    else -> "Focus"
}

/** Emphasize the opening instruction; keep the remaining published text without rewriting it. */
internal fun coachNoteLines(text: String): Pair<String, String> {
    val clean = text.trim()
    val sentences = BreakIterator.getSentenceInstance(Locale.ENGLISH).apply { setText(clean) }
    val firstLineEnd = clean.indexOf('\n').takeIf { it >= 0 } ?: clean.length
    val firstSentenceEnd = sentences.next().takeIf { it != BreakIterator.DONE } ?: clean.length
    val end = minOf(firstLineEnd, firstSentenceEnd)
    return clean.substring(0, end).trimEnd() to clean.substring(end).trimStart()
}

/** Do not put a cue for another workout on the current workout’s Home card. */
internal fun coachHomeCueItem(groups: CoachNoteGroups): CoachNoteItem? =
    groups.forWorkout.firstOrNull() ?: groups.general.firstOrNull()

internal fun coachHomeCue(groups: CoachNoteGroups): String? =
    coachHomeCueItem(groups)?.text?.let { coachNoteLines(it).first }

internal fun coachCueExercise(item: CoachNoteItem, names: Map<String, String>): String? =
    item.exerciseId?.let { names[it] }

internal fun briefHeadline(note: CoachNoteUi): String? {
    if (note.items.isEmpty() || note.headline.isBlank()) return null
    fun normalized(text: String) = text.trim().trimEnd('.', '!').trimEnd()
    val headline = normalized(note.headline)
    return note.headline.takeUnless {
        note.items.any { item -> normalized(coachNoteLines(item.text).first).equals(headline, ignoreCase = true) }
    }
}
