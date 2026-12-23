package com.repknot.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

/** Server responses here are synthetic, and go through the same code the sync uses. */
class ReferenceDownloadTest {
    private val db = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext, WorkoutDatabase::class.java,
    ).build()
    private val dao = db.reference()
    @After fun close() = db.close()

    private fun exercise(id: String) = """{"id":"$id","slug":"$id","name":"Example $id"}"""

    private fun prescription(id: String) =
        """{"id":"$id","position":0,"exercise_id":"e-old","sets":1,"unit":"kg"}"""

    private fun workout(id: String, expected: Int = 1) = """{
        "id":"$id","key":"$id","name":"Example","sequence_position":0,
        "prescription_count":[{"count":$expected}],"program_exercises":[${prescription("r-$id")}]}"""

    private fun program(id: String, active: Boolean = true, expected: Int = 1, workouts: String = workout("w-$id")) = """{
        "id":"$id","key":"$id","name":"Example","version":1,"starts_on":"2000-01-01","is_active":$active,
        "workout_count":[{"count":$expected}],"program_workouts":[$workouts]}"""

    /** A server holding these rows that returns at most one of them per response. */
    private fun server(exercises: List<String>, programs: List<String>): suspend (String, String, Long) -> Pair<String, Long?> =
        { table, _, offset ->
            val rows = if (table == "exercises") exercises else programs
            "[${rows.drop(offset.toInt()).take(1).joinToString()}]" to rows.size.toLong()
        }

    private suspend fun refresh(fetch: suspend (String, String, Long) -> Pair<String, Long?>) =
        dao.replaceAll(fetchReference(fetch))

    private suspend fun cache() = listOf(
        dao.getExercises(), dao.activeProgram(), dao.getPrescriptions(),
    )

    private suspend fun seed() = refresh(server(listOf(exercise("e-old")), listOf(program("old"))))

    private suspend fun assertRejected(fetch: suspend (String, String, Long) -> Pair<String, Long?>) {
        val before = cache()
        val result = runCatching { refresh(fetch) }
        assertEquals(before, cache())
        assertTrue(result.isFailure)
    }

    /** The first response of [table] claims one more row than the server ever returns. */
    private fun truncated(table: String): suspend (String, String, Long) -> Pair<String, Long?> {
        val complete = server(listOf(exercise("e-old")), listOf(program("a", active = false)))
        return { requested, columns, offset ->
            val (body, count) = complete(requested, columns, offset)
            body to if (requested == table) count!! + 1 else count
        }
    }

    @Test fun missingExercisesKeepTheOldCache() = runBlocking {
        seed()
        assertRejected(truncated("exercises"))
    }

    @Test fun missingProgramsKeepTheOldCacheAndActiveProgram() = runBlocking {
        seed()
        assertRejected(truncated("programs"))
        assertEquals("old", dao.activeProgram()!!.id)
    }

    @Test fun missingWorkoutsInAProgramKeepTheOldCache() = runBlocking {
        seed()
        assertRejected(server(listOf(exercise("e-old")), listOf(program("a", expected = 2))))
    }

    @Test fun missingPrescriptionsInAWorkoutKeepTheOldCache() = runBlocking {
        seed()
        assertRejected(server(listOf(exercise("e-old")), listOf(program("a", workouts = workout("w-a", expected = 2)))))
    }

    @Test fun unverifiableOrInterruptedReadKeepsTheOldCache() = runBlocking {
        seed()
        val complete = server(listOf(exercise("e-old")), listOf(program("a")))
        assertRejected { table, columns, offset -> complete(table, columns, offset).first to null }
        assertRejected { table, columns, offset ->
            if (table == "programs") error("offline") else complete(table, columns, offset)
        }
        assertRejected(server(listOf(exercise("e-old")), listOf(program("a").replace("workout_count", "absent"))))
        assertRejected(server(listOf(exercise("e-old")), listOf(program("a").replace("prescription_count", "absent"))))
    }

    @Test fun completeCappedPagesAddAndRemoveRows() = runBlocking {
        seed()
        refresh(server(listOf(exercise("e-new"), exercise("e-old")), listOf(program("a", active = false), program("b"))))
        assertEquals(setOf("e-new", "e-old"), dao.getExercises().map { it.id }.toSet())
        assertEquals("b", dao.activeProgram()!!.id)
        assertEquals(setOf("r-w-a", "r-w-b"), dao.getPrescriptions().map { it.id }.toSet())
        assertTrue(dao.getProgramVersionIds("old").isEmpty())
    }

    @Test fun countedEmptyAccountClearsTheCache() = runBlocking {
        seed()
        refresh(server(emptyList(), emptyList()))
        assertTrue(dao.getExercises().isEmpty())
        assertNull(dao.activeProgram())
        assertTrue(dao.getPrescriptions().isEmpty())
    }
}
