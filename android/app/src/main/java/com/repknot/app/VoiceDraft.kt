package com.repknot.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The longest draft dictation will produce; typing is not limited. */
internal const val DICTATION_LIMIT = 500

internal interface VoiceCapture {
    fun start(result: (String?) -> Unit, error: (VoiceState) -> Unit)
    fun stop()
    fun destroy()
}

internal enum class VoiceState {
    Idle, Listening, Processing, Denied, Unavailable, Retry, TooLong;
    val active get() = this == Listening || this == Processing
}

/** One controller per visible draft. Only the current attempt may deliver a final transcript. */
internal class VoiceDraft(private val append: (String) -> Unit) {
    var state by mutableStateOf(VoiceState.Idle)
        private set
    private var capture: VoiceCapture? = null

    fun permission(granted: Boolean) {
        if (!state.active) state = if (granted) VoiceState.Idle else VoiceState.Denied
    }

    fun begin(draft: String, permitted: Boolean, create: () -> VoiceCapture) {
        if (state.active) return
        if (!permitted) return permission(false)
        try {
            val attempt = create()
            capture = attempt
            state = VoiceState.Listening
            attempt.start(result = { text ->
                if (capture === attempt) {
                    val words = text?.trim().orEmpty()
                    val separator = if (draft.isEmpty() || draft.last().isWhitespace()) "" else " "
                    val combined = draft + separator + words
                    when {
                        words.isEmpty() -> finish(VoiceState.Retry)
                        combined.length > DICTATION_LIMIT -> finish(VoiceState.TooLong)
                        else -> {
                            finish(VoiceState.Idle)
                            append(combined)
                        }
                    }
                }
            }, error = { if (capture === attempt) finish(it) })
        } catch (_: SecurityException) {
            finish(VoiceState.Denied)
        } catch (_: RuntimeException) {
            finish(VoiceState.Unavailable)
        }
    }

    fun release() {
        if (state != VoiceState.Listening) return
        state = VoiceState.Processing
        try {
            capture?.stop()
        } catch (_: RuntimeException) {
            finish(VoiceState.Retry)
        }
    }

    fun cancel() = finish(VoiceState.Idle)

    fun timeout() {
        if (state.active) finish(VoiceState.Retry)
    }

    private fun finish(next: VoiceState) {
        val old = capture
        capture = null // Cancellation itself can trigger a callback.
        state = next
        old?.destroy()
    }
}
