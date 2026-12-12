package com.repknot.app

import java.io.DataInputStream
import java.io.File
import java.io.IOException
import java.util.UUID
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class QuickInputStoreTest {
    @get:Rule val directory = TemporaryFolder()
    private fun reopen() = QuickInputStore(directory.root)
    private val first = QuestionContext("session-one", "row-one", "exercise-x")
    private val next = QuestionContext("session-two", "row-two", first.exerciseId)

    @Test fun questionsFollowExerciseAcrossSessionsAndKeepOriginalContext() {
        val original = reopen().saveQuestion(first, "Pause here?").single() as ExerciseQuestion
        val other = next.copy(sessionExerciseId = "row-three", exerciseId = "exercise-y")
        val unrelated = reopen().saveQuestion(other, "Other question").single()
        val recent = reopen().saveQuestion(next, "Stop timer\nor continue?").first() as ExerciseQuestion
        assertEquals(first, original.context)
        assertEquals(next, recent.context)
        assertEquals(listOf(recent, original), reopen().questions(first.exerciseId))
        reopen().deleteQuestion(first.exerciseId, unrelated.id)
        reopen().deleteQuestion(first.exerciseId, recent.id)
        assertEquals(listOf(original), reopen().questions(first.exerciseId))
        assertEquals(listOf(unrelated), reopen().questions(other.exerciseId))
    }

    @Test fun ideasHaveOnlyIndependentIdTimeAndTextAndNoTrainingData() {
        val question = reopen().saveQuestion(first, "Private question").single()
        val idea = reopen().saveIdea("Bigger buttons").single() as AppIdea
        val raw = File(directory.root, "app-ideas.v1").readBytes()
        DataInputStream(raw.inputStream()).use {
            it.readFully(ByteArray(32)) // checksum
            assertEquals("app-ideas.v1", it.readUTF())
            assertEquals(UUID.fromString(idea.id).toString(), it.readUTF())
            assertNotEquals(question.id, idea.id)
            assertEquals(idea.timestamp, it.readLong())
            assertEquals("Bigger buttons", it.readUTF())
            assertEquals(-1, it.read())
        }
        val newest = reopen().saveIdea("Bigger buttons").first()
        assertEquals(listOf(newest, idea), reopen().ideas())
        reopen().deleteIdea(idea.id)
        assertEquals(listOf(newest), reopen().ideas())
        assertEquals(listOf(question), reopen().questions(first.exerciseId))
    }

    @Test fun invalidTextNeverReplacesSavedItems() {
        val limit = "a".repeat(500)
        reopen().saveIdea(limit)
        for (invalid in listOf("", " \n\t", limit + "b")) {
            assertThrows(IllegalArgumentException::class.java) { reopen().saveIdea(invalid) }
            assertThrows(IllegalArgumentException::class.java) { reopen().saveQuestion(first, invalid) }
        }
        assertEquals(limit, reopen().ideas().single().text)
        assertTrue(reopen().questions(first.exerciseId).isEmpty())
    }

    @Test fun corruptFileBlocksSaveAndDeleteWithoutAffectingOtherQueue() {
        val idea = reopen().saveIdea("Original").single()
        val file = File(directory.root, "app-ideas.v1")
        val damaged = file.readBytes().apply { this[lastIndex] = 0 }
        file.writeBytes(damaged)
        assertThrows(IllegalStateException::class.java) { reopen().saveIdea("Replacement") }
        assertThrows(IllegalStateException::class.java) { reopen().deleteIdea(idea.id) }
        assertArrayEquals(damaged, file.readBytes())
        assertEquals("Still works", reopen().saveQuestion(first, "Still works").single().text)
    }

    @Test fun failedReplacementPreservesOriginal() {
        val original = reopen().saveIdea("Original")
        directory.newFolder("app-ideas.v1.tmp")
        assertThrows(IOException::class.java) { reopen().saveIdea("Replacement") }
        assertEquals(original, reopen().ideas())
    }
}
