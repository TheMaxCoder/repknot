package com.repknot.app

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.UUID

internal const val QUICK_INPUT_LIMIT = 500
internal fun validQuickInput(text: String) = text.isNotBlank() && text.length <= QUICK_INPUT_LIMIT

internal data class QuestionContext(val sessionId: String, val sessionExerciseId: String, val exerciseId: String) {
    init { require(sessionId.isNotBlank() && sessionExerciseId.isNotBlank() && exerciseId.isNotBlank()) }
}

internal sealed interface QuickInput {
    val id: String
    val timestamp: Long
    val text: String
}

internal data class AppIdea(override val id: String, override val timestamp: Long, override val text: String) : QuickInput
internal data class ExerciseQuestion(
    override val id: String, override val timestamp: Long, override val text: String, val context: QuestionContext,
) : QuickInput

/** Blocking: call on IO. A single lock covers read-modify-replace across dialog instances. */
internal class QuickInputStore(directory: File) {
    private val ideas = File(directory, "app-ideas.v1")
    private val questions = File(directory, "exercise-questions.v1")

    fun ideas() = update(ideas)
    fun saveIdea(text: String) = update(ideas, AppIdea(UUID.randomUUID().toString(), System.currentTimeMillis(), text))
    fun deleteIdea(id: String) = update(ideas, deleteId = id)

    fun questions(exerciseId: String) = update(questions, exerciseId = exerciseId)
    fun saveQuestion(context: QuestionContext, text: String) = update(questions,
        ExerciseQuestion(UUID.randomUUID().toString(), System.currentTimeMillis(), text, context), context.exerciseId)
    fun deleteQuestion(exerciseId: String, id: String) = update(questions, exerciseId = exerciseId, deleteId = id)

    private fun update(file: File, add: QuickInput? = null, exerciseId: String? = null, deleteId: String? = null) = synchronized(lock) {
        require(add == null || validQuickInput(add.text))
        fun visible(item: QuickInput) = when (item) {
            is AppIdea -> exerciseId == null
            is ExerciseQuestion -> item.context.exerciseId == exerciseId
        }
        val items = read(file).toMutableList()
        if (add != null) items.add(0, add)
        if (deleteId != null) items.removeAll { it.id == deleteId && visible(it) }
        if (add != null || deleteId != null) replace(file, items)
        items.filter(::visible)
    }

    private fun read(file: File): List<QuickInput> {
        val bytes = try {
            file.readBytes()
        } catch (e: FileNotFoundException) {
            if (Files.notExists(file.toPath())) return emptyList()
            throw e
        }
        // Reject damaged or misplaced queues before any rewrite, including a truncated last entry.
        val input = DataInputStream(bytes.inputStream())
        val expected = ByteArray(32).also(input::readFully)
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(bytes, 32, bytes.size - 32)
        check(expected.contentEquals(digest.digest()) && input.readUTF() == file.name)
        return buildList {
            while (input.available() > 0) {
                val id = input.readUTF()
                val timestamp = input.readLong()
                val text = input.readUTF()
                check(validQuickInput(text))
                add(if (file == ideas) AppIdea(id, timestamp, text) else ExerciseQuestion(id, timestamp, text,
                    QuestionContext(input.readUTF(), input.readUTF(), input.readUTF())))
            }
        }
    }

    private fun replace(file: File, items: List<QuickInput>) {
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { out ->
            out.writeUTF(file.name)
            for (item in items) {
                out.writeUTF(item.id)
                out.writeLong(item.timestamp)
                out.writeUTF(item.text)
                if (item is ExerciseQuestion) with(item.context) {
                    out.writeUTF(sessionId)
                    out.writeUTF(sessionExerciseId)
                    out.writeUTF(exerciseId)
                }
            }
        }
        val bytes = buffer.toByteArray()
        val temp = File(file.parentFile, file.name + ".tmp")
        try {
            temp.outputStream().use {
                it.write(MessageDigest.getInstance("SHA-256").digest(bytes))
                it.write(bytes)
                it.fd.sync()
            }
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            if (temp.isFile) temp.delete()
        }
    }

    private companion object { val lock = Any() }
}
