package com.repknot.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class CheckInDeletionTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "delete-${java.util.UUID.randomUUID()}.db"
    private fun open() = Room.databaseBuilder(context, WorkoutDatabase::class.java, name).build()
    private var db = open()
    private val row = CheckInRow("entry", "2001-01-01")
    @After fun close() { db.close(); context.deleteDatabase(name) }

    @Test fun lostAcknowledgementAndOfflineDeleteSurviveRestart() = runBlocking {
        db.checkIns().add(row)
        val original = CheckInUploads(db.checkIns())
        val server = mutableListOf<ServerCheckIn>()
        original.push { server.add(it.toServer()); error("lost response") }
        assertTrue(original.delete(row.id) { error("offline") })
        db.close()
        db = open()
        val dao = db.checkIns()
        val uploads = CheckInUploads(dao)
        val attempts = mutableListOf<String>()
        assertTrue(dao.observeAll().first().isEmpty())
        val failure = uploads.refresh({ attempts += it; error("offline") }) { server.toList() }
        assertTrue(dao.all().isEmpty())
        assertNotNull(failure)
        assertTrue(dao.pending().isEmpty())
        assertNull(uploads.push { fail("deleted row re-uploaded") })
        assertNull(uploads.refresh({ attempts += it; server.clear() }) { server.toList() })
        assertTrue(dao.all().isEmpty())
        assertNull(uploads.refresh({ fail("retried after success") }) { server.toList() })
        assertEquals(listOf(row.id, row.id), attempts)
    }

    @Test fun deleteDuringDownloadCannotBeUndoneByOldResponse() = runBlocking {
        val dao = db.checkIns()
        dao.add(row)
        val uploads = CheckInUploads(dao)
        val started = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        val server = mutableListOf(row.toServer())
        withTimeout(10_000) {
            val refresh = async {
                uploads.refresh({ server.clear() }) {
                    val stale = server.toList()
                    started.complete(Unit)
                    resume.await()
                    stale
                }
            }
            started.await()
            assertTrue(uploads.delete(row.id) { server.clear() })
            resume.complete(Unit)
            assertNull(refresh.await())
        }
        assertNull(dao.get(row.id))
        assertTrue(dao.all().isEmpty())
    }
}
