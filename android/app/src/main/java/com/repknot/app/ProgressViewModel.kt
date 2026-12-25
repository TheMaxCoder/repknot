package com.repknot.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.repknot.data.CheckInDao
import com.repknot.data.CheckInRow
import com.repknot.data.ReferenceDao
import com.repknot.data.SessionDao
import com.repknot.domain.*
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ProgressUiState(
    val loading: Boolean = true,
    val items: List<ExerciseProgress> = emptyList(),
    val dipAlert: DipAlert? = null,
    val names: Map<String, String> = emptyMap(),
    val body: BodySummary? = null,
    val checkIns: List<CheckInRow> = emptyList(),
    val declines: Int = 0,
    val recentDip: Boolean = false,
    val today: LocalDate = LocalDate.now(),
    val pendingCheckInDeletion: Boolean = false,
    val waistStatus: WaistStatus = WaistStatus(WaistTrend.NO_DATA),
    /** Weekly means of the last 12 weeks, for the charts. */
    val waistPoints: List<Pair<LocalDate, Double>> = emptyList(),
    val weightPoints: List<Pair<LocalDate, Double>> = emptyList(),
)

class ProgressViewModel(
    private val sessions: SessionDao,
    private val reference: ReferenceDao,
    private val checkIns: CheckInDao,
    private val waistGoal: StateFlow<Double>,
    /** Asks the app to sync (pushes check-ins saved on this phone). */
    private val requestSync: () -> Unit,
    /** Queues a check-in deletion without racing its upload (SessionSync.deleteCheckIn). */
    private val removeCheckIn: suspend (String) -> Boolean,
    private val today: () -> LocalDate = LocalDate::now,
) : ViewModel() {
    private val mutableState = MutableStateFlow(ProgressUiState())
    val state: StateFlow<ProgressUiState> = mutableState.asStateFlow()
    private val date = MutableStateFlow(today())

    private data class Inputs(val rows: List<CheckInRow>, val goal: Double, val pendingDeletion: Boolean, val day: LocalDate)

    init {
        viewModelScope.launch {
            combine(sessions.observeAllSessions(), checkIns.observeAll(), waistGoal, checkIns.observeDeletionCount(), date) { _, rows, goal, deletions, day ->
                Inputs(rows, goal, deletions > 0, day)
            }.collect { (rows, goal, pendingDeletion, now) ->
                    mutableState.value = withContext(Dispatchers.Default) {
                        val history = sessions.history()
                        val prescriptions = reference.activeProgram()?.workouts?.flatMap { it.exercises }.orEmpty()
                        val items = attentionOrder(progress(history, prescriptions, now))
                        val declines = items.count { it.status == ProgressStatus.POSSIBLE_DECLINE && it.daysSinceLast <= 14 }
                        val checks = rows.map { CheckIn(LocalDate.parse(it.checkedOn), it.weightKg, it.waistCm) }
                        val weightRate = if (rows.isEmpty()) null else bodySummary(checks, now, goal, declines, false).recentWeightPctPerWeek
                        val alert = dipAlert(history, now, weightRate)
                        val recentDip = alert != null
                        val body = if (rows.isEmpty()) null else bodySummary(checks, now, goal, declines, recentDip)
                        ProgressUiState(
                            loading = false, items = items,
                            dipAlert = alert,
                            names = items.associate { it.exerciseId to it.name },
                            body = body,
                            checkIns = rows.sortedByDescending { it.checkedOn }, declines = declines,
                            recentDip = recentDip, today = now, pendingCheckInDeletion = pendingDeletion,
                            waistStatus = body?.let { waistStatus(checks, it, now) } ?: WaistStatus(WaistTrend.NO_DATA),
                            waistPoints = weeklyPoints(checks.mapNotNull { c -> c.waistCm?.let { c.date to it } }, now),
                            weightPoints = weeklyPoints(checks.mapNotNull { c -> c.weightKg?.let { c.date to it } }, now),
                        )
                    }
                }
        }
    }

    /** The trends read the date again on resume and at midnight, as Home does. */
    fun refreshDate() { date.value = today() }

    fun addCheckIn(date: String, weight: String, waist: String, notes: String): Boolean {
        val row = parseCheckIn(date, weight, waist, notes) ?: return false
        viewModelScope.launch { checkIns.add(row); requestSync() }
        return true
    }
    fun deleteCheckIn(id: String) { viewModelScope.launch { removeCheckIn(id) } }

    class Factory(
        private val sessions: SessionDao, private val reference: ReferenceDao,
        private val checkIns: CheckInDao, private val waistGoal: StateFlow<Double>,
        private val requestSync: () -> Unit, private val removeCheckIn: suspend (String) -> Boolean,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(ProgressViewModel::class.java))
            @Suppress("UNCHECKED_CAST") return ProgressViewModel(sessions, reference, checkIns, waistGoal, requestSync, removeCheckIn) as T
        }
    }
}

/** A typed weight or waist: above 0 and below 1000, with a comma or a dot. */
internal fun parseMeasurement(value: String): Double? =
    value.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 && it < 1000 }

internal fun parseCheckIn(date: String, weight: String, waist: String, notes: String): CheckInRow? {
    val parsedDate = runCatching { LocalDate.parse(date) }.getOrNull() ?: return null
    val w = parseMeasurement(weight)
    val c = parseMeasurement(waist)
    if ((weight.isNotBlank() && w == null) || (waist.isNotBlank() && c == null) || (w == null && c == null)) return null
    return CheckInRow(UUID.randomUUID().toString(), parsedDate.toString(), w, c, notes = notes.trim().ifEmpty { null })
}
