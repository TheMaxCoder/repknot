package com.repknot.app

import com.repknot.domain.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateFormat = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
private fun date(value: LocalDate) = value.format(dateFormat)
private fun number(value: Double) = if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
private fun load(value: Double?, unit: LoadUnit): String? = when {
    value == null || unit == LoadUnit.BODYWEIGHT -> null
    unit == LoadUnit.PLATES -> "${number(value)}p"
    else -> "${number(value)} ${unit.name.lowercase(Locale.ROOT)}"
}

/** The heading an exercise sits under; Home's "go up" and "slipping" marks are two of them. */
internal enum class ProgressGroup(val label: String) {
    NOT_RECENT("Not trained recently"), NEEDS_A_LOOK("Needs a look"), READY("Ready to move up"),
    IMPROVING("Improving"), HOLDING("Holding steady"), NOT_ENOUGH("Not enough data yet")
}

internal fun progressGroup(p: ExerciseProgress): ProgressGroup = when {
    p.daysSinceLast > 14 -> ProgressGroup.NOT_RECENT
    p.status == ProgressStatus.POSSIBLE_DECLINE -> ProgressGroup.NEEDS_A_LOOK
    p.readyStreak >= 2 -> ProgressGroup.READY
    p.status == ProgressStatus.IMPROVING -> ProgressGroup.IMPROVING
    p.status == ProgressStatus.MAINTAINING -> ProgressGroup.HOLDING
    else -> ProgressGroup.NOT_ENOUGH
}

fun groupLabel(p: ExerciseProgress): String = progressGroup(p).label

fun reasonText(r: ProgressReason): String = when (r) {
    is ProgressReason.BackAfterGap -> "Back after ${r.days} days — judged again after 2 sessions"
    is ProgressReason.FewSessions -> "${r.count} ${if (r.count == 1) "session" else "sessions"} so far — needs 3"
    is ProgressReason.MovedUp -> "Moved up${load(r.load, r.unit)?.let { " to $it" }.orEmpty()} on ${date(r.on)}"
    is ProgressReason.MoreReps -> "More reps${load(r.load, r.unit)?.let { " at $it" }.orEmpty()} on ${date(r.on)}"
    is ProgressReason.BelowUsual -> "Below your usual${load(r.load, r.unit)?.let { " at $it" }.orEmpty()} for 2 sessions"
    is ProgressReason.LoadDown -> {
        val from = load(r.from, r.unit)
        val to = load(r.to, r.unit)
        if (from != null && to != null) "Load down from $from to $to for 2 sessions"
        else "Load down for 2 sessions"
    }
    is ProgressReason.NoNewBestSince -> r.lastBest?.let {
        "Holding steady — last best ${date(it)}, ${r.sessionsSince} ${if (r.sessionsSince == 1) "session" else "sessions"} since"
    } ?: "Holding steady — no best yet"
}

fun flagText(p: ExerciseProgress): List<String> = buildList {
    if (p.readyStreak >= 2) add("Top of the range ${p.readyStreak} sessions in a row — move up, or change tempo or pause if the stack is maxed")
    if (p.daysSinceLast > 14) add("Not trained for ${p.daysSinceLast} days")
}

fun exposureLine(e: Exposure): String = "${date(e.date)} · ${previousSummary(e.sets)}" + if (e.light) " · light" else ""

fun dipAlertText(alert: DipAlert, names: Map<String, String>): String {
    val status = alert.dips.last()
    val dip = status.dip
    fun named(ids: List<String>) = ids.joinToString(", ") { names[it] ?: it }
    return when (alert.kind) {
        DipAlertKind.PATTERN -> "${alert.dips.size} broad dips in your last 8 workouts (${alert.dips.joinToString(", ") { date(it.dip.date) }}) — recovery may not be keeping up with the cut. Check sleep and food; consider eating a bit more or a lighter session."
        DipAlertKind.PERSISTING -> "Still below usual since the dip on ${date(dip.date)} (${named(status.stillBelow)}) — recovery isn't catching up. Check sleep and food; consider a lighter session."
        DipAlertKind.FAST_LOSS -> "Broad dip on ${date(dip.date)} while losing over 1 % of bodyweight a week — consider eating a bit more."
        DipAlertKind.NOTICE -> "Off day on ${date(dip.date)} — ${dip.below.size} of ${dip.evaluable} exercises below usual (${named(dip.below)}). Usually nothing; this clears when those exercises are back to normal."
    }
}
