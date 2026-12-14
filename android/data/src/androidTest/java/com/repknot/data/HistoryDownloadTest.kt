package com.repknot.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class HistoryDownloadTest {
    private val db = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext, WorkoutDatabase::class.java,
    ).build()
    private val dao = db.sessions()
    @After fun close() = db.close()

    private fun page(id: String, exercises: Int = 1, sets: Int = 1) = """[{
        "id":"$id","number":1,"performed_on":"2000-01-01","revision":1,
        "exercise_count":[{"count":$exercises}],"exercises":[{
            "id":"ex-$id","exercise_id":"example","exercise_name":"Example",
            "set_count":[{"count":$sets}],"sets":[{"id":"set-$id"}]}]}]"""

    @Test fun cappedPagesAreCombinedBeforeRetiringAnOldEntry() = runBlocking {
        dao.refreshHistory { page("old") to 1L }
        dao.refreshHistory { offset -> page(if (offset == 0L) "a" else "b") to 2L }
        assertEquals(setOf("a", "b"), dao.allSessions().map { it.id }.toSet())
        assertEquals(2, dao.allSets().size)
        dao.refreshHistory { "[]" to 0L }
        assertTrue(dao.allSessions().isEmpty())
    }

    @Test fun incompleteOrUnstableReadCannotEraseOrOverwriteCachedRows() = runBlocking {
        dao.refreshHistory { page("old") to 1L }
        val before = dao.allSnapshots()
        suspend fun reject(fetch: suspend (Long) -> Pair<String, Long?>) {
            val result = runCatching { dao.refreshHistory(fetch) }
            assertEquals(before, dao.allSnapshots())
            assertTrue(result.isFailure)
        }
        reject { offset -> if (offset == 0L) page("a") to 2L else error("offline") }
        reject { page("a") to null }
        reject { page("a") to 2L }
        reject { offset -> if (offset == 0L) page("a") to 2L else page("b") to 3L }
        reject { "[]" to 1L }
        reject { page("old", exercises = 2) to 1L }
        reject { page("old", sets = 2) to 1L }
        reject { page("old").replace("set_count", "absent") to 1L }
    }
}
