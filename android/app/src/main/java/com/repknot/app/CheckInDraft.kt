package com.repknot.app

import com.repknot.data.CheckInRow
import java.io.Serializable
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** One dial of the check-in card: [value] starts at the last reading and counts only once [set]. */
data class Dial(val value: Double? = null, val set: Boolean = false) : Serializable

enum class CheckInField(val step: Double) { WEIGHT(0.1), WAIST(0.25) }

/**
 * The check-in card for one opening (task 109). A dial starts dimmed at the last reading and is not
 * saved until swiped or confirmed, so Save alone cannot record old numbers as today's; one opening
 * saves once. It belongs to the day it opened, so a value set before midnight is never dated the
 * next day. Serializable, so a screen can keep it with rememberSaveable.
 */
data class CheckInDraft(val openedOn: LocalDate, val weight: Dial = Dial(), val waist: Dial = Dial(),
                        val saved: Boolean = false) : Serializable {
    val canSave: Boolean get() = !saved && (weight.set || waist.set)

    fun dial(field: CheckInField): Dial = if (field == CheckInField.WEIGHT) weight else waist

    /** Dials not yet set take the latest readings up to its day, also when those load after the card
     *  opens. The full dialog can enter a later date; that is not a last reading. */
    fun withReadings(checkIns: List<CheckInRow>): CheckInDraft {
        val past = checkIns.filter { it.checkedOn <= openedOn.toString() }
        return copy(weight = if (weight.set) weight else Dial(latest(past) { it.weightKg }),
            waist = if (waist.set) waist else Dial(latest(past) { it.waistCm }))
    }

    /** A swipe of [steps] sets the value; an empty dial has nothing to step from. */
    fun swiped(field: CheckInField, steps: Int): CheckInDraft =
        if (steps == 0) this else swipedFrom(field, dial(field), steps)

    /** A swipe still going: [steps] from [start], the dial when the finger went down. No steps, as
     *  when the gesture is cancelled, puts that back. */
    fun swipedFrom(field: CheckInField, start: Dial, steps: Int): CheckInDraft {
        val value = start.value ?: return this
        if (steps == 0) return with(field, start)
        val next = Math.round((value + steps * field.step) * 100) / 100.0
        return with(field, Dial(next.coerceIn(field.step, 999.0), set = true))
    }

    /** Tap and confirm: [typed] is the input, prefilled with the shown value. Null: not a measurement. */
    fun confirmed(field: CheckInField, typed: String = shown(field)): CheckInDraft? =
        parseMeasurement(typed)?.let { with(field, Dial(it, set = true)) }

    /** The dial's number as text; empty without a reading. */
    fun shown(field: CheckInField): String = dial(field).value?.let(::measure).orEmpty()

    /** What Save stores and what the full dialog starts with: empty unless set. */
    fun entered(field: CheckInField): String = if (dial(field).set) shown(field) else ""

    /** Saves the set values through [add]: once, and only while [today] is still the day it opened. */
    fun save(today: LocalDate, add: (date: String, weight: String, waist: String, notes: String) -> Boolean): CheckInDraft =
        if (canSave && today == openedOn && add(today.toString(), entered(CheckInField.WEIGHT), entered(CheckInField.WAIST), ""))
            copy(saved = true)
        else this

    /** The full dialog saved a check-in dated [date]: for the card's day that was its save, and
     *  another date leaves it to start over. */
    fun savedInDialog(date: String): CheckInDraft =
        if (date == openedOn.toString()) copy(saved = true) else CheckInDraft(openedOn)

    private fun with(field: CheckInField, dial: Dial) =
        if (field == CheckInField.WEIGHT) copy(weight = dial) else copy(waist = dial)
}

/** The card's draft for [today]: the one [held], or a fresh one when that belongs to another day. */
internal fun draftFor(held: CheckInDraft?, today: LocalDate, checkIns: List<CheckInRow>): CheckInDraft =
    (held?.takeIf { it.openedOn == today } ?: CheckInDraft(today)).withReadings(checkIns)

/** The newest reading of one value; of two on a day, the one the trends read. */
private fun latest(checkIns: List<CheckInRow>, value: (CheckInRow) -> Double?): Double? {
    val readings = checkIns.filter { value(it) != null }
    val day = readings.maxOfOrNull { it.checkedOn } ?: return null
    return value(readings.last { it.checkedOn == day })
}

/** The card takes the waist card's place on a reminder morning until today is logged. */
internal fun checkInCardDue(now: LocalDateTime, checkedDates: Collection<LocalDate>): Boolean =
    now.dayOfWeek in CHECK_IN_DAYS && now.toLocalTime().isBefore(LocalTime.NOON) && now.toLocalDate() !in checkedDates
