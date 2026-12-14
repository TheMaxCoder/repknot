package com.repknot.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class QuickInputCategory { Question, Idea }
internal data class QuickInputState(val items: List<QuickInput>? = null, val busy: Boolean = false, val failed: Boolean = false)

internal class QuickInputOwner(
    private val store: QuickInputStore,
    private val context: QuestionContext,
    private val category: QuickInputCategory,
    parent: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val scope = CoroutineScope(parent.coroutineContext + SupervisorJob(parent.coroutineContext[Job]))
    var state by mutableStateOf(QuickInputState())
        private set

    fun close() = scope.cancel()
    fun load() = access { if (category == QuickInputCategory.Question) questions(context.exerciseId) else ideas() }
    fun save(text: String, saved: () -> Unit) = access(saved) {
        if (category == QuickInputCategory.Question) saveQuestion(context, text) else saveIdea(text)
    }
    fun delete(item: QuickInput) = access {
        when (item) {
            is ExerciseQuestion -> deleteQuestion(context.exerciseId, item.id)
            is AppIdea -> deleteIdea(item.id)
        }
    }

    private fun access(saved: () -> Unit = {}, operation: QuickInputStore.() -> List<QuickInput>) {
        if (state.busy) return
        state = state.copy(busy = true, failed = false)
        scope.launch {
            try {
                val items = withContext(io) { store.operation() }
                state = QuickInputState(items = items)
                saved()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state = state.copy(busy = false, failed = true)
            }
        }
    }
}

internal fun quickInputOwner(app: RepknotApplication, context: QuestionContext, category: QuickInputCategory, scope: CoroutineScope) =
    QuickInputOwner(QuickInputStore(app.noBackupFilesDir), context, category, scope)
