package com.repknot.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject

internal val referenceCodec = Json { ignoreUnknownKeys = true }

@Serializable
data class ServerExercise(
    val id: String, val slug: String, val name: String,
    @SerialName("default_unit") val defaultUnit: String? = null,
    @SerialName("archived_at") val archivedAt: String? = null,
)

@Serializable
data class ServerProgram(
    val id: String, val key: String, val name: String, val version: Int,
    @SerialName("starts_on") val startsOn: String, val rules: String? = null,
    @SerialName("is_active") val isActive: Boolean,
    @SerialName("program_workouts") val workouts: List<ServerProgramWorkout>,
)

@Serializable
data class ServerProgramWorkout(
    val id: String, val key: String, val name: String,
    @SerialName("sequence_position") val sequencePosition: Int,
    @SerialName("default_weekday") val defaultWeekday: Int? = null,
    @SerialName("program_exercises") val exercises: List<ServerPrescription>,
)

@Serializable
data class ServerPrescription(
    val id: String, val position: Int, @SerialName("exercise_id") val exerciseId: String,
    val sets: Int, @SerialName("rep_min") val repMin: Int? = null,
    @SerialName("rep_max") val repMax: Int? = null,
    @SerialName("rir_min") val rirMin: Int? = null,
    @SerialName("rir_max") val rirMax: Int? = null,
    @SerialName("rest_s_min") val restSMin: Int? = null,
    @SerialName("rest_s_max") val restSMax: Int? = null,
    val load: Double? = null, val unit: String, val notes: String? = null,
)

data class ReferenceSnapshot(val exercises: List<ServerExercise>, val programs: List<ServerProgram>)

// Each embedded list is requested with its count, so a capped response is detected.
private const val PROGRAM_COLUMNS = "*,workout_count:program_workouts(count),program_workouts(*," +
    "prescription_count:program_exercises(count),program_exercises(*))"

suspend fun fetchReference(cloud: CloudAccount): ReferenceSnapshot {
    val client = cloud.requireClient()
    return fetchReference { table, columns, offset -> client.page(table, columns, offset) }
}

/**
 * [fetch] reads one page of a table from an offset, returning its body and the total row count.
 * Returns only a complete snapshot; anything less throws, so the caller keeps its cache.
 */
internal suspend fun fetchReference(
    fetch: suspend (table: String, columns: String, offset: Long) -> Pair<String, Long?>,
): ReferenceSnapshot {
    val exercises = completeRows { offset -> fetch("exercises", "*", offset) }
    val programs = completeRows { offset -> fetch("programs", PROGRAM_COLUMNS, offset) }
    for (program in programs) {
        for (workout in program.children("program_workouts", "workout_count")) {
            workout.jsonObject.children("program_exercises", "prescription_count")
        }
    }
    return ReferenceSnapshot(
        exercises.map { referenceCodec.decodeFromJsonElement<ServerExercise>(it) },
        programs.map { referenceCodec.decodeFromJsonElement<ServerProgram>(it) },
    )
}
