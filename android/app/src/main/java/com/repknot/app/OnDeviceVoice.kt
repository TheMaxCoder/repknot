package com.repknot.app

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.annotation.RequiresApi

internal fun hasLocalVoice(context: Context): Boolean = Build.VERSION.SDK_INT >= 31 && try {
    SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
} catch (_: RuntimeException) {
    false
}

/** Never substitute the default recognizer: an offline preference alone is not a guarantee. */
@RequiresApi(31)
internal class OnDeviceVoice(context: Context) : VoiceCapture {
    private val recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)

    override fun start(result: (String?) -> Unit, error: (VoiceState) -> Unit) {
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                result(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull())
            }
            override fun onError(code: Int) = error(when (code) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> VoiceState.Denied
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> VoiceState.Unavailable
                else -> VoiceState.Retry
            })
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        recognizer.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        })
    }

    override fun stop() = recognizer.stopListening()

    override fun destroy() {
        // A disappearing recognition service must not prevent releasing its client.
        try { recognizer.cancel() } catch (_: RuntimeException) { }
        try { recognizer.destroy() } catch (_: RuntimeException) { }
    }
}
