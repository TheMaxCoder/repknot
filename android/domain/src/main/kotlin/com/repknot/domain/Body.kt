package com.repknot.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.IsoFields
import kotlin.math.ceil
import kotlin.math.roundToLong

data class CheckIn(val date: LocalDate, val weightKg: Double?, val waistCm: Double?)
/**
 * [perWeek]: the trend over up to [TREND_WEEKS] weeks, covering [weeks] of them; check-ins are
 * averaged per week first, so a busy week counts once. [recentPerWeek]: the last 4 weeks only,
 * which reacts fast (a stall, or losing too quickly).
 */
data class BodyTrend(
    val latest: Double, val latestOn: LocalDate, val perWeek: Double?,
    val weeks: Int = 0, val recentPerWeek: Double? = null,
)
const val TREND_WEEKS = 12
private const val RECENT_WEEKS = 4
enum class BodyVerdict { NOT_ENOUGH_DATA, GOAL_REACHED, ON_TRACK, STALLED, TOO_FAST }
data class BodySummary(
    val waist: BodyTrend?, val weight: BodyTrend?, val goalCm: Double,
    val toGoalCm: Double?, val goalDate: LocalDate?, val weightPctPerWeek: Double?,
    val verdict: BodyVerdict,
    /** Over the last 4 weeks; the too-fast checks use this so they react quickly. */
    val recentWeightPctPerWeek: Double? = null,
)

fun bodyTrend(points: List<Pair<LocalDate, Double>>, today: LocalDate): BodyTrend? {
    val eligible = points.filter { it.first <= today }
    val latest = eligible.maxByOrNull { it.first } ?: return null
    // maxByOrNull retains the first tie; the last measurement on that date wins.
    val last = eligible.last { it.first == latest.first }
    val recent = trailing(eligible, today, RECENT_WEEKS)
    val recentRate = if (recent.size >= 4 && span(recent) >= 14) leastSquaresPerWeek(recent) else null
    val window = trailing(eligible, today, TREND_WEEKS)
    // The median of all pairwise slopes between the weekly means (Theil–Sen): a single bloated or
    // lean week cannot swing the trend.
    val weekly = weeklyMeans(window)
    val rate = if (weekly.size >= 3 && weekly.last().first - weekly.first().first >= 14) {
        val slopes = weekly.flatMapIndexed { i, a -> weekly.drop(i + 1).map { b -> (b.second - a.second) / (b.first - a.first) * 7 } }
        slopes.sorted().let { if (it.size % 2 == 1) it[it.size / 2] else (it[it.size / 2 - 1] + it[it.size / 2]) / 2 }
    } else null
    val weeks = if (rate == null) 0 else ceil((latest.first.toEpochDay() - window.minOf { it.first.toEpochDay() } + 1) / 7.0).toInt()
    return BodyTrend(last.second, last.first, rate, weeks, recentRate)
}

/** The readings of the [weeks] weeks ending [today]. */
private fun trailing(points: List<Pair<LocalDate, Double>>, today: LocalDate, weeks: Int) =
    points.filter { it.first > today.minusWeeks(weeks.toLong()) && it.first <= today }

/** One point per calendar week (mean day, mean value), oldest first. */
private fun weeklyMeans(points: List<Pair<LocalDate, Double>>): List<Pair<Double, Double>> =
    points.groupBy { it.first.get(IsoFields.WEEK_BASED_YEAR) to it.first.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) }
        .values.map { week -> week.map { it.first.toEpochDay().toDouble() }.average() to week.map { it.second }.average() }
        .sortedBy { it.first }

/** The weekly means behind the long trend, for charts; each mean day is rounded to a date. */
fun weeklyPoints(values: List<Pair<LocalDate, Double>>, today: LocalDate): List<Pair<LocalDate, Double>> =
    weeklyMeans(trailing(values, today, TREND_WEEKS)).map { LocalDate.ofEpochDay(it.first.roundToLong()) to it.second }

private fun span(points: List<Pair<LocalDate, Double>>): Long =
    points.maxOf { it.first.toEpochDay() } - points.minOf { it.first.toEpochDay() }

private fun leastSquaresPerWeek(points: List<Pair<LocalDate, Double>>): Double {
    val xMean = points.map { it.first.toEpochDay().toDouble() }.average()
    val yMean = points.map { it.second }.average()
    val numerator = points.sumOf { (it.first.toEpochDay() - xMean) * (it.second - yMean) }
    val denominator = points.sumOf { val x = it.first.toEpochDay() - xMean; x * x }
    return numerator / denominator * 7
}

fun bodySummary(
    checkIns: List<CheckIn>, today: LocalDate, goalCm: Double,
    declines: Int, recentDip: Boolean,
): BodySummary {
    val waist = bodyTrend(checkIns.mapNotNull { c -> c.waistCm?.let { c.date to it } }, today)
    val weight = bodyTrend(checkIns.mapNotNull { c -> c.weightKg?.let { c.date to it } }, today)
    val toGoal = waist?.latest?.minus(goalCm)
    val rate = waist?.perWeek
    val goalDate = if (waist != null && toGoal != null && toGoal > 0 && rate != null && rate <= -0.05) {
        val days = ceil(toGoal / -rate * 7)
        val limit = java.time.temporal.ChronoUnit.DAYS.between(waist.latestOn, today.plusDays(365))
        if (days <= limit) waist.latestOn.plusDays(days.toLong()) else null
    } else null
    val weightPct = weight?.perWeek?.let { it / weight.latest * 100 }
    val recentWeightPct = weight?.recentPerWeek?.let { it / weight.latest * 100 }
    val verdict = when {
        waist == null -> BodyVerdict.NOT_ENOUGH_DATA
        waist.latest <= goalCm -> BodyVerdict.GOAL_REACHED
        recentWeightPct != null && recentWeightPct < -1.0 && (declines >= 2 || recentDip) -> BodyVerdict.TOO_FAST
        rate == null -> BodyVerdict.NOT_ENOUGH_DATA
        rate <= -0.1 -> BodyVerdict.ON_TRACK
        else -> BodyVerdict.STALLED
    }
    return BodySummary(waist, weight, goalCm, toGoal, goalDate, weightPct, verdict, recentWeightPct)
}

enum class WaistTrend { NO_DATA, GOAL_REACHED, TOO_FAST, UP, FLAT, DOWN, UNCLEAR }

/** For UP and FLAT: [weeks] is how long the waist has read that way, 3 to 12 from recent readings,
 *  and [since] the first reading in that stretch. The long-trend fallback has no [since]. */
data class WaistStatus(val trend: WaistTrend, val weeks: Int? = null, val since: LocalDate? = null)

/** cm a week: up above +0.1, flat above -0.1. The margin keeps a slope that is exactly a threshold
 *  in decimals from being placed by rounding. */
private fun direction(perWeek: Double): WaistTrend = when {
    perWeek > 0.1 + 1e-9 -> WaistTrend.UP
    perWeek > -0.1 + 1e-9 -> WaistTrend.FLAT
    else -> WaistTrend.DOWN
}

/** The waist flag's readings of the last [weeks] weeks, the day that many weeks back included, so
 *  one reading a week still leaves four on log day. [bodyTrend]'s windows leave that day out. */
private fun flagWindow(points: List<Pair<LocalDate, Double>>, today: LocalDate, weeks: Int) =
    points.filter { it.first >= today.minusWeeks(weeks.toLong()) && it.first <= today }

/** The waist flag. The last 4 weeks decide when they hold enough readings, because the 12-week
 *  verdict still reads on track for weeks after a fall has stopped. [summary] is of [checkIns]. */
fun waistStatus(checkIns: List<CheckIn>, summary: BodySummary, today: LocalDate): WaistStatus {
    val waist = summary.waist ?: return WaistStatus(WaistTrend.NO_DATA)
    if (waist.latest <= summary.goalCm) return WaistStatus(WaistTrend.GOAL_REACHED)
    if (summary.verdict == BodyVerdict.TOO_FAST) return WaistStatus(WaistTrend.TOO_FAST)
    val points = checkIns.mapNotNull { c -> c.waistCm?.let { c.date to it } }
    val recent = flagWindow(points, today, RECENT_WEEKS)
    if (recent.size < 4 || span(recent) < 14) return when (summary.verdict) {
        BodyVerdict.ON_TRACK -> WaistStatus(WaistTrend.DOWN)
        // STALLED covers a rise too; the long trend says which.
        BodyVerdict.STALLED -> WaistStatus(
            if (direction(waist.perWeek!!) == WaistTrend.UP) WaistTrend.UP else WaistTrend.FLAT, waist.weeks)
        else -> WaistStatus(WaistTrend.UNCLEAR)
    }
    val trend = direction(leastSquaresPerWeek(recent))
    if (trend == WaistTrend.DOWN) return WaistStatus(trend)
    // A stretch counts only as far back as a reading reaches: 15 days of them are in the third week.
    val reached = (ChronoUnit.DAYS.between(recent.minOf { it.first }, today) / 7).toInt() + 1
    // A longer stretch counts while it has a reading in the week it adds and still reads the same.
    val weeks = (RECENT_WEEKS + 1..TREND_WEEKS).takeWhile { longer ->
        val window = flagWindow(points, today, longer)
        window.any { it.first <= today.minusWeeks(longer - 1L) } &&
            direction(leastSquaresPerWeek(window)) == trend
    }.lastOrNull() ?: minOf(RECENT_WEEKS, reached)
    return WaistStatus(trend, weeks, flagWindow(points, today, weeks).minOfOrNull { it.first })
}
