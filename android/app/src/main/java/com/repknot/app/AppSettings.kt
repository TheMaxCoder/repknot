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

    fun setRestOverride(exerciseId: String, programRestS: Int?, seconds: Int) {
        val key = restOverrideKey(exerciseId, programRestS)
        val replaced = overrides.value.keys.filter { it.substringBeforeLast('@') == exerciseId && it != key }
        val edit = prefs.edit().putInt(KEY_REST_PREFIX + key, seconds)
        replaced.forEach { edit.remove(KEY_REST_PREFIX + it) }
        check(edit.commit())
        overrides.value = overrides.value - replaced.toSet() + (key to seconds)
    }

    /** Back to the plan: the exercise follows the program rest on every day again (task 099). */
    fun clearRestOverride(exerciseId: String) {
        val saved = overrides.value.keys.filter { '@' in it && it.substringBeforeLast('@') == exerciseId }
        if (saved.isEmpty()) return
        val edit = prefs.edit()
        saved.forEach { edit.remove(KEY_REST_PREFIX + it) }
        check(edit.commit())
        overrides.value = overrides.value - saved.toSet()
    }

    internal fun retireChangedTargets(targets: Map<String, Set<Int?>>) {
        // An exercise can appear with different rest times in the same program. A target
        // saved where the exercise was unplanned replaced no program rest, so no program
        // change can retire it (task 099); only another tap replaces it.
        val stale = overrides.value.keys.filter { key ->
            val id = key.substringBeforeLast('@')
            key != restOverrideKey(id, null) && targets[id]?.none { restOverrideKey(id, it) == key } == true
        }.toSet()
        if (stale.isEmpty()) return
        prefs.edit().apply { stale.forEach { remove(KEY_REST_PREFIX + it) } }.apply()
        overrides.value = overrides.value - stale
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
