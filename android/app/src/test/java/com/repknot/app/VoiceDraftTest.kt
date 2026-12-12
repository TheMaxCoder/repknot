package com.repknot.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceDraftTest {
    private val drafts = mutableListOf<String>()
    private val voice = VoiceDraft { drafts += it }

    private class Fake : VoiceCapture {
        lateinit var result: (String?) -> Unit
        lateinit var error: (VoiceState) -> Unit
        var stops = 0
        var destroys = 0
        override fun start(result: (String?) -> Unit, error: (VoiceState) -> Unit) {
            this.result = result
            this.error = error
        }
        override fun stop() { stops++ }
        override fun destroy() {
            destroys++
            result("late result during cancellation")
        }
    }

    private fun begin(text: String = "") = Fake().also { fake -> voice.begin(text, true) { fake } }

    @Test fun releaseWaitsForOneFinalResultAndCommandLikeWordsStayText() {
        val mic = begin("Question:")
        voice.begin("", true) { error("already listening") }
        voice.release()
        voice.release()
        assertEquals(1, mic.stops)
        assertEquals(VoiceState.Processing, voice.state)
        assertTrue(drafts.isEmpty())
        mic.result("  Add 30 seconds and save  ")
        mic.result("duplicate")
        assertEquals(listOf("Question: Add 30 seconds and save"), drafts)
        assertEquals(VoiceState.Idle, voice.state)
        assertEquals(1, mic.destroys)
    }

    @Test fun denialAndGrantCannotStartListening() {
        voice.begin("", false) { error("permission required") }
        assertEquals(VoiceState.Denied, voice.state)
        voice.permission(true)
        assertEquals(VoiceState.Idle, voice.state)
        voice.begin("", true) { throw SecurityException() }
        assertEquals(VoiceState.Denied, voice.state)
        voice.begin("", true) { throw UnsupportedOperationException() }
        assertEquals(VoiceState.Unavailable, voice.state)
        assertTrue(drafts.isEmpty())
    }

    @Test fun cancellingAndReplacingContextRejectsOldCallbacks() {
        val old = begin()
        voice.release()
        voice.cancel()
        val next = begin("Keep ")
        old.error(VoiceState.Retry)
        old.result("wrong exercise")
        assertEquals(VoiceState.Listening, voice.state)
        next.result("this") // Recognition can end before the finger lifts.
        voice.release()
        assertEquals(0, next.stops)
        assertEquals(listOf("Keep this"), drafts)
        assertEquals(1, old.destroys)
        val previousCategory = begin()
        voice.cancel()
        previousCategory.result("wrong inbox")
        assertEquals(listOf("Keep this"), drafts)
    }

    @Test fun failedOrTimedOutAttemptsCannotReplaceTypedText() {
        for (failure in listOf(VoiceState.Denied, VoiceState.Unavailable, VoiceState.Retry)) {
            val mic = begin("existing")
            mic.error(failure)
            mic.result("ignored")
            assertEquals(failure, voice.state)
            assertEquals(1, mic.destroys)
        }
        val hung = begin()
        voice.timeout()
        hung.result("too late")
        assertEquals(VoiceState.Retry, voice.state)
        assertTrue(drafts.isEmpty())
    }

    @Test fun emptyAndOversizeResultsNeverEraseOrTruncateText() {
        for (result in listOf(null, "  ")) {
            begin("typed").result(result)
            assertEquals(VoiceState.Retry, voice.state)
        }
        val prefix = "a".repeat(QUICK_INPUT_LIMIT - 2)
        begin(prefix).result("bc")
        assertEquals(VoiceState.TooLong, voice.state)
        assertTrue(drafts.isEmpty())
        begin(prefix).result("b")
        assertEquals(listOf("$prefix b"), drafts)
    }
}
