package com.repknot.app

import com.repknot.data.UploadFailure
import com.repknot.data.uploadFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Runs one upload at a time in [scope], outside the workout's action lock, so Done never waits
 * for the network (task 097). Keeps why the last upload failed until one succeeds.
 */
internal class UploadRunner(
    private val scope: CoroutineScope,
    private val push: suspend () -> Unit,
    private val log: (Exception) -> Unit = {},
) {
    private val mutableRunning = MutableStateFlow(false)
    val running: StateFlow<Boolean> = mutableRunning.asStateFlow()
    private val mutableFailure = MutableStateFlow<UploadFailure?>(null)
    val failure: StateFlow<UploadFailure?> = mutableFailure.asStateFlow()
    private val again = AtomicBoolean(false)

    /**
     * Starts an upload and returns at once; [onFailure] runs if it fails. While one runs, a start
     * asks it to run once more, since it may have read the pending workouts already.
     */
    fun start(onFailure: (UploadFailure) -> Unit = {}) {
        again.set(true)
        if (!mutableRunning.compareAndSet(false, true)) return
        scope.launch {
            while (true) {
                try {
                    while (again.getAndSet(false)) push()
                    mutableFailure.value = null
                }
                catch (e: CancellationException) { throw e }
                catch (e: Exception) { log(e); uploadFailure(e).let { mutableFailure.value = it; onFailure(it) } }
                finally { mutableRunning.value = false }
                // A start that landed after the last check and before the release above found
                // the runner busy; take it over here unless a new runner already did.
                if (!again.get() || !mutableRunning.compareAndSet(false, true)) return@launch
            }
        }
    }
}

/** Finished workouts waiting to upload, other than the one open in the logger (task 097). */
data class PendingUploads(val count: Int = 0, val failure: UploadFailure? = null, val running: Boolean = false)
