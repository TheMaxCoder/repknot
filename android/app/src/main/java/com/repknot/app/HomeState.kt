package com.repknot.app

import com.repknot.data.CloudState
import com.repknot.data.ExerciseRow
import com.repknot.data.SessionExerciseRow
import com.repknot.data.SessionRow
import com.repknot.data.parseUnit
import com.repknot.domain.LoadUnit
import com.repknot.domain.PastSession
import com.repknot.domain.PastSet
import com.repknot.domain.Prefill
import com.repknot.domain.Program
import com.repknot.domain.WeekPlan
import com.repknot.domain.comparisonSets
import com.repknot.domain.prefill
import com.repknot.domain.tomorrowKey
import com.repknot.domain.weekPlan
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** A shorter "usual" says nothing about how long a workout takes. */
private const val SHORTEST_USUAL_MINUTES = 5

/** The active program's week, on Home with and without a current workout (task 109). */
data class HomeWeek(
    val programId: String,
    val programName: String,
    val plan: WeekPlan,
    /** Workout key to the latest workout recorded for it this week, which its done box opens. */
    val doneSessions: Map<String, String>,
    /** How long that workout took, where it was timed; Sunday's card lists it. */
    val doneMinutes: Map<String, Int> = emptyMap(),
)

/** Home's workout card. What it shows is what Start stores. */
data class HomeWorkout(
    val programId: String,
    val date: LocalDate,
    val key: String,
    val name: String,
    val exercises: List<HomeExercise>,
    /** The editor changed the program's rows; Home then offers Reset. */
    val edited: Boolean,
    /** Median minutes of its last 4 timed runs; null before the first, or under 5. */
    val usualMinutes: Int?,
) {
    val rows: List<SessionExerciseRow> get() = exercises.map { it.row }
}

/** One row of the card, with last time's sets in its unit. */
data class HomeExercise(val row: SessionExerciseRow, val unit: LoadUnit, val previous: Prefill, val previousOn: LocalDate?) {
    /** The heaviest load last time; null without a previous session or a load. */
    val lastLoad: Double? get() = (previous as? Prefill.Previous)?.sets?.mapNotNull { it.load }?.maxOrNull()
}

/** The latest workout recorded today, for the card that says what moved; a [light] one compares nothing. */
data class DoneToday(val sessionId: String, val title: String, val minutes: Int?, val light: Boolean,
                     val exercises: List<DoneExercise>)

/** One exercise's [sets] today, none if it was skipped, and [last] time's from before this workout. */
data class DoneExercise(val exerciseId: String, val name: String, val sets: List<PastSet>, val last: List<PastSet>)

/** Home's one main card (task 109, "Home, top to bottom" 6). */
enum class HomeCard { RUNNING, FINISHED, DONE_TODAY, REST, WORKOUT }

/** A current workout wins, then a tapped box, then a workout finished today, then Sunday's rest. */
internal fun homeCard(currentStatus: String?, picked: String?, doneToday: Boolean, sunday: Boolean): HomeCard = when {
    currentStatus == "in_progress" -> HomeCard.RUNNING
    currentStatus != null -> HomeCard.FINISHED
    picked != null -> HomeCard.WORKOUT
    doneToday -> HomeCard.DONE_TODAY
    sunday -> HomeCard.REST
    else -> HomeCard.WORKOUT
}

/** Null while loading and without a program. */
fun WorkoutUiState.homeCard(): HomeCard? = when (this) {
    is WorkoutUiState.Session -> homeCard(row.status, picked = null, doneToday = false, sunday = false)
    is WorkoutUiState.Home -> homeCard(null, picked, doneToday != null, week.plan.today.dayOfWeek == DayOfWeek.SUNDAY)
    WorkoutUiState.Loading, WorkoutUiState.NoProgram -> null
}

/** The header's cloud-done mark: a signed-in account and nothing still only on this phone. */
internal fun cloudDone(account: CloudState, unsentWorkout: Boolean, progress: ProgressUiState): Boolean =
    account is CloudState.SignedIn && !unsentWorkout && !progress.loading && !progress.pendingCheckInDeletion &&
        progress.checkIns.none { it.pending }

/** How long until Home's day changes. */
internal fun millisToMidnight(now: Instant, zone: ZoneId): Long =
    Duration.between(now, now.atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant()).toMillis()

internal fun homeWeek(program: Program, programName: String?, today: LocalDate, history: List<PastSession>,
                      sessions: List<SessionRow>): HomeWeek {
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val week = monday..monday.plusDays(6)
    val done = sessions
        .filter { it.status != "in_progress" && it.programId in program.versionIds && LocalDate.parse(it.performedOn) in week }
        .sortedWith(compareBy<SessionRow> { it.performedOn }.thenBy { it.finishedAt ?: Long.MIN_VALUE })
        .mapNotNull { row -> row.programWorkoutKey?.let { it to row } }
        .toMap()  // the later workout of a key wins
    return HomeWeek(program.id, programName ?: "Program", weekPlan(program, history, today), done.mapValues { it.value.id },
        done.entries.mapNotNull { (key, row) -> timedMinutes(row)?.let { key to it } }.toMap())
}

/** The tapped, else suggested, workout with last time's values; [choice] is for this day and program. */
internal fun shownWorkout(program: Program, week: HomeWeek, choice: HomeChoice?, history: List<PastSession>,
                          sessions: List<SessionRow>, choices: List<ExerciseRow>): HomeWorkout? {
    val key = choice?.key ?: week.plan.suggestedKey ?: return null
    val workout = program.workouts.firstOrNull { it.key == key } ?: return null
    val date = week.plan.today
    val base = baseRows(date, program, workout)
    val byId = choices.associateBy { it.id }
    val exercises = (choice?.rows ?: base).map { row ->
        val prescription = inputPrescription(row, byId)
        val previous = prefill(prescription, history)
        HomeExercise(row, prescription.unit, previous, previousDate(previous, history))
    }
    return HomeWorkout(program.id, date, key, workout.name, exercises, choice?.rows != null && choice.rows != base,
        usualMinutes(sessions, program.versionIds, key)?.takeIf { it >= SHORTEST_USUAL_MINUTES })
}

internal fun homeState(program: Program, week: HomeWeek, choice: HomeChoice?, history: List<PastSession>,
                       sessions: List<SessionRow>, choices: List<ExerciseRow>): WorkoutUiState.Home {
    val today = week.plan.today
    return WorkoutUiState.Home(
        week = week,
        picked = choice?.key,
        workout = shownWorkout(program, week, choice, history, sessions, choices),
        editing = choice?.editing == true,
        doneToday = doneToday(sessions, history, today),
        tomorrow = tomorrowKey(program, history, today)?.let { key -> program.workouts.first { it.key == key }.name },
        choices = choices,
    )
}

internal fun doneToday(sessions: List<SessionRow>, history: List<PastSession>, today: LocalDate): DoneToday? {
    val row = sessions.filter { it.status != "in_progress" && it.performedOn == today.toString() }
        .maxByOrNull { it.finishedAt ?: it.startedAt ?: Long.MIN_VALUE } ?: return null
    val index = history.indexOfFirst { it.id == row.id }
    if (index < 0) return null
    val before = history.take(index)
    val exercises = history[index].exercises.sortedBy { it.position }
        .groupBy { it.exerciseId }.map { (id, slots) ->
            val sets = slots.flatMap { slot -> slot.sets.sortedBy { it.position } }
            DoneExercise(id, slots.first().exerciseName.ifBlank { "Exercise" }, sets,
                sets.firstOrNull()?.let { comparisonSets(id, it.unit, before) }.orEmpty())
        }
    return DoneToday(row.id, row.title, timedMinutes(row), row.light, exercises)
}

/** A current workout's exercises as the done card lists them, for the finished card (task 109). */
internal fun doneExercises(exercises: List<ExerciseUi>): List<DoneExercise> =
    exercises.sortedBy { it.row.position }.groupBy { it.row.exerciseId }.map { (id, slots) ->
        val sets = slots.flatMap { slot -> slot.sets.sortedBy { it.position } }.mapNotNull { set ->
            set.unit?.let { PastSet(set.position, set.load, parseUnit(it), set.reps, set.durationS, set.rir) }
        }
        val last = sets.firstOrNull()?.let { first -> slots.firstNotNullOfOrNull { it.comparison[first.unit] } }.orEmpty()
        DoneExercise(id, slots.first().row.exerciseName.ifBlank { "Exercise" }, sets, last)
    }

internal fun timedMinutes(row: SessionRow): Int? {
    val start = row.startedAt ?: return null
    val end = row.finishedAt ?: return null
    return if (end < start) null else ((end - start) / 60_000).toInt()
}

/** The median of the workout's last 4 runs that have a start and a finish time. */
internal fun usualMinutes(sessions: List<SessionRow>, programIds: Set<String>, key: String): Int? {
    val last = sessions.filter { it.status != "in_progress" && it.programId in programIds && it.programWorkoutKey == key }
        .sortedByDescending { it.startedAt }.mapNotNull(::timedMinutes).take(4).sorted()
    if (last.isEmpty()) return null
    return (last[(last.size - 1) / 2] + last[last.size / 2] + 1) / 2
}
