package com.repknot.app

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal fun updatedDoneCoachItems(items: Set<String>, noteId: String, index: Int, done: Boolean): Set<String> {
    val current = items.filter { it.startsWith("$noteId:") }.toSet()
    val key = "$noteId:$index"
    return if (done) current + key else current - key
}

internal const val KEY_REST_PREFIX = "rest_target_s."

/** Saved rest targets keyed by [restOverrideKey]. Older unqualified entries no longer apply. */
internal fun savedRestOverrides(all: Map<String, *>): Map<String, Int> = all.mapNotNull { (key, value) ->
    if (key.startsWith(KEY_REST_PREFIX) && '@' in key && value is Int) key.removePrefix(KEY_REST_PREFIX) to value else null
}.toMap()

internal fun legacyRestKeys(all: Map<String, *>): List<String> =
    all.keys.filter { it.startsWith(KEY_REST_PREFIX) && '@' !in it }

/** Device settings. Uploading is per workout / check-in (task 028), not a setting. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val waistGoal = MutableStateFlow(prefs.getString(KEY_WAIST_GOAL, null)?.toDoubleOrNull() ?: 80.0)
    val waistGoalCm: StateFlow<Double> = waistGoal.asStateFlow()
    private val seenNote = MutableStateFlow(prefs.getString(KEY_SEEN_COACH_NOTE, null))
    val seenCoachNoteId: StateFlow<String?> = seenNote.asStateFlow()

    private val doneItems = MutableStateFlow(prefs.getStringSet(KEY_DONE_COACH_ITEMS, emptySet())!!.toSet())
    val doneCoachItems: StateFlow<Set<String>> = doneItems.asStateFlow()

    fun setCoachItemDone(noteId: String, index: Int, done: Boolean) {
        val next = updatedDoneCoachItems(doneItems.value, noteId, index, done)
        check(prefs.edit().putStringSet(KEY_DONE_COACH_ITEMS, next).commit())
        doneItems.value = next
    }

    fun markCoachNoteSeen(id: String) {
        check(prefs.edit().putString(KEY_SEEN_COACH_NOTE, id).commit())
        seenNote.value = id
    }

    private val overrides = MutableStateFlow(savedRestOverrides(prefs.all))

    init {
        val legacy = legacyRestKeys(prefs.all)
        if (legacy.isNotEmpty()) prefs.edit().apply { legacy.forEach(::remove) }.apply()
    }
    val restOverrides: StateFlow<Map<String, Int>> = overrides.asStateFlow()

    internal fun currentRestStore() = CurrentRestStore(prefs.getString(KEY_CURRENT_REST, null)) { identity ->
        prefs.edit().putString(KEY_CURRENT_REST, identity).apply()
    }

    /** A tap on the rest target: set, replace or clear the exercise's saved target. */
    fun tapRestTarget(exerciseId: String, programRestS: Int?) = saveRestOverrides(restOverridesAfterTap(exerciseId, programRestS, overrides.value))

    fun setRestOverride(exerciseId: String, programRestS: Int?, seconds: Int) {
        val replaced = overrides.value.keys.filter { '@' in it && it.substringBeforeLast('@') == exerciseId }
        saveRestOverrides(overrides.value - replaced.toSet() + (restOverrideKey(exerciseId, programRestS) to seconds))
    }

    internal fun retireChangedTargets(targets: Map<String, Set<Int?>>) {
        val stale = staleRestOverrides(overrides.value, targets)
        if (stale.isNotEmpty()) saveRestOverrides(overrides.value - stale)
    }

    private fun saveRestOverrides(next: Map<String, Int>) {
        val before = overrides.value
        if (next == before) return
        val edit = prefs.edit()
        (before.keys - next.keys).forEach { edit.remove(KEY_REST_PREFIX + it) }
        next.forEach { (key, seconds) -> if (before[key] != seconds) edit.putInt(KEY_REST_PREFIX + key, seconds) }
        check(edit.commit())
        overrides.value = next
    }

    fun setWaistGoalCm(value: Double) {
        check(prefs.edit().putString(KEY_WAIST_GOAL, value.toString()).commit())
        waistGoal.value = value
    }

    private companion object {
        const val KEY_DONE_COACH_ITEMS = "done_coach_items"
        const val KEY_SEEN_COACH_NOTE = "seen_coach_note_id"
        const val KEY_CURRENT_REST = "current_rest_extension"
        const val KEY_WAIST_GOAL = "waist_goal_cm"
    }
}
