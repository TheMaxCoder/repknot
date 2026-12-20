package com.repknot.app

import com.repknot.data.UploadFailure
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class UploadRunnerTest {
    /** Task 097: the push after Finish runs outside the action lock, so Done is not held up. */
    @Test fun runningUploadDoesNotHoldTheActionLock() = runBlocking {
        val actionLock = Mutex()
        val server = CompletableDeferred<Unit>()
        var pushes = 0
        val uploads = UploadRunner(this, push = { pushes++; server.await() })
        actionLock.withLock { finishAndPush("session", { 1L }, { _, _ -> 1 }) { uploads.start() } }
        yield()
        assertEquals(1, pushes)
        assertTrue(uploads.running.value)
        var done = false
        withTimeout(1_000) { actionLock.withLock { done = true } }
        assertTrue("Done took the lock while the upload still ran", done && uploads.running.value)
        uploads.start()
        yield()
        assertEquals("a second start does not run in parallel", 1, pushes)
        server.complete(Unit)
        while (uploads.running.value) yield()
        assertEquals("but runs once more afterwards, for a workout finished meanwhile", 2, pushes)
        assertNull(uploads.failure.value)
    }

    /** Change review of 099's batch: a start while a failed upload winds down was dropped. */
    @Test fun aStartWhileAnUploadEndsStillRuns() = runBlocking {
        var pushes = 0
        lateinit var uploads: UploadRunner
        // The log call sits after the loop's last check and before the runner lets go,
        // where a Finish can land.
        uploads = UploadRunner(this, push = { pushes++; if (pushes == 1) throw IOException("offline") },
            log = { uploads.start() })
        uploads.start()
        repeat(20) { yield() }
        while (uploads.running.value) yield()
        assertEquals("the workout finished meanwhile is pushed", 2, pushes)
        assertNull(uploads.failure.value)
    }

    @Test fun keepsTheLastFailureUntilAnUploadSucceeds() = runBlocking {
        var error: Exception? = IOException("offline")
        val seen = mutableListOf<UploadFailure>()
        val uploads = UploadRunner(this, push = { error?.let { throw it } })
        suspend fun run() { uploads.start { seen += it }; yield(); while (uploads.running.value) yield() }
        run()
        assertEquals(UploadFailure.OFFLINE, uploads.failure.value)
        error = IllegalStateException("unexpected")
        run()
        assertEquals(UploadFailure.OTHER, uploads.failure.value)
        assertEquals(listOf(UploadFailure.OFFLINE, UploadFailure.OTHER), seen)
        error = null
        run()
        assertNull(uploads.failure.value)
    }
}
