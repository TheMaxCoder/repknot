package com.repknot.app

import com.repknot.data.CheckInRow
import com.repknot.domain.BodySummary
import com.repknot.domain.BodyVerdict
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val bodyDateFormat = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
private fun date(value: LocalDate) = value.format(bodyDateFormat)
private fun number(value: Double) = String.format(Locale.ENGLISH, "%.1f", value).removeSuffix(".0")
/** Measurements keep the precision they were taken with (waist to 0.25 cm): up to 2 decimals. */
internal fun measure(value: Double) = String.format(Locale.ENGLISH, "%.2f", value).trimEnd('0').removeSuffix(".")
/** One decimal, signed; a change that rounds away reads as 0, without a sign. */
private fun signed(value: Double): String {
    val size = number(abs(value))
    return if (size == "0") size else (if (value < 0) "−" else "+") + size
}

/** Home's weekly change. */
internal fun weeklyChange(rate: Double): String = signed(rate)

fun bodyMeasurement(value: Double, unit: String): String = "${measure(value)} $unit"

fun rateLine(s: BodySummary): String {
    val waist = s.waist ?: return ""
    val rate = waist.perWeek ?: return "Not enough check-ins for a trend (needs 3 different weeks)"
    return "${signed(rate)} cm/week over ${waist.weeks} weeks" + (s.goalDate?.let { " · ${number(s.goalCm)} cm around ${date(it)}" } ?: "")
}
/** The long trend; while the waist is flagged flat or rising it drops the goal date, which the
 *  trend still projects from the weeks before. */
fun longRateLine(s: BodySummary, stalled: Boolean): String = rateLine(if (stalled) s.copy(goalDate = null) else s)

/** The fast-reacting 4-week rate, shown beside the longer trend so a recent stall stays visible. */
fun recentRateLine(s: BodySummary): String {
    val waist = s.waist ?: return ""
    if (waist.perWeek == null) return ""
    return waist.recentPerWeek?.let { "Last 4 weeks: ${signed(it)} cm/week" } ?: ""
}
fun weightTrendLine(s: BodySummary): String = s.weight?.perWeek?.let { rate ->
    "${signed(rate)} kg/week" + (s.weightPctPerWeek?.let { " (${signed(it)} %/week)" } ?: "")
} ?: ""

fun verdictLine(s: BodySummary, declines: Int, recentDip: Boolean): String = when (s.verdict) {
    BodyVerdict.ON_TRACK -> if (declines == 0 && !recentDip) "On track — waist down, strength holding."
        else "On track — waist down; keep an eye on your strength."
    BodyVerdict.STALLED -> "Waist hasn't moved in ${s.waist?.weeks ?: 0} weeks — consider tightening the deficit."
    BodyVerdict.TOO_FAST -> "Losing over 1 % of bodyweight a week while strength slips — consider eating a bit more."
    BodyVerdict.GOAL_REACHED -> "Goal reached — time to set the next phase."
    BodyVerdict.NOT_ENOUGH_DATA -> ""
}
/** The Body page's verdict when the recent weeks raise no flag of their own; [tag] is that flag. */
internal fun pageVerdict(s: BodySummary, tag: WaistTag?, declines: Int, recentDip: Boolean): String =
    // A fall that has just started shows here before the 12-week verdict stops reading stalled.
    if (tag == WaistTag.DOWN && s.verdict == BodyVerdict.STALLED) "" else verdictLine(s, declines, recentDip)
fun checkInLine(row: CheckInRow): String = listOfNotNull(
    date(LocalDate.parse(row.checkedOn)), row.weightKg?.let { "${measure(it)} kg" },
    row.waistCm?.let { "waist ${measure(it)} cm".takeIf { row.weightKg == null } ?: "${measure(it)} cm" },
    row.chestCm?.let { "chest ${measure(it)}" }, row.armsCm?.let { "arms ${measure(it)}" },
    row.armsFlexedCm?.let { "arms flexed ${measure(it)}" }, row.legsCm?.let { "legs ${measure(it)}" },
    "waiting to upload".takeIf { row.pending },
).joinToString(" · ")
