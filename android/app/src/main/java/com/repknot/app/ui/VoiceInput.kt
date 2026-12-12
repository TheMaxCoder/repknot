package com.repknot.app

import android.Manifest.permission.RECORD_AUDIO
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay

@Composable
internal fun VoiceInput(voice: VoiceDraft, draft: String, enabled: Boolean) {
    val context = LocalContext.current
    val available = remember(context) { hasLocalVoice(context) }
    if (!available || Build.VERSION.SDK_INT < 31) {
        VoiceHint(R.string.voice_unavailable)
        return
    }
    fun permitted() = context.checkSelfPermission(RECORD_AUDIO) == PERMISSION_GRANTED
    var granted by remember { mutableStateOf(permitted()) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
        voice.permission(it)
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, voice) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) voice.cancel()
            if (event == Lifecycle.Event.ON_RESUME) granted = permitted()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            voice.cancel()
        }
    }
    val state = voice.state
    LaunchedEffect(voice, state) {
        if (state.active) {
            delay(if (state == VoiceState.Listening) 30_000L else 10_000L)
            voice.timeout()
        }
    }
    if (!granted) {
        TextButton(enabled = enabled, onClick = { request.launch(RECORD_AUDIO) }) {
            Text(stringResource(R.string.voice_enable))
        }
    } else {
        val focus = LocalFocusManager.current
        val currentText by rememberUpdatedState(draft)
        fun start() {
            if (!enabled || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
            focus.clearFocus()
            granted = permitted()
            voice.begin(currentText, granted) { OnDeviceVoice(context.applicationContext) }
        }
        fun toggle() {
            if (voice.state == VoiceState.Listening) voice.release() else start()
        }
        val label = stringResource(when (state) {
            VoiceState.Listening -> R.string.voice_listening
            VoiceState.Processing -> R.string.voice_processing
            else -> R.string.voice_hold
        })
        val action = stringResource(if (state.active) R.string.voice_stop else R.string.voice_start)
        val interactive = enabled && state != VoiceState.Processing
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    if (interactive) onClick(action) { toggle(); true } else disabled()
                    liveRegion = LiveRegionMode.Polite
                }
                .onKeyEvent {
                    if (interactive && it.type == KeyEventType.KeyUp &&
                        it.key in listOf(Key.Enter, Key.Spacebar, Key.DirectionCenter)) {
                        toggle(); true
                    } else false
                }.focusable(interactive)
                .pointerInput(voice, enabled) {
                    if (enabled) detectTapGestures(onPress = {
                        if (!voice.state.active) {
                            start()
                            if (tryAwaitRelease()) voice.release() else voice.cancel()
                        }
                    })
                }) {
            Box(Modifier.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) { Text(label) }
        }
    }
    when (state) {
        VoiceState.Denied -> VoiceHint(R.string.voice_denied)
        VoiceState.Unavailable -> VoiceHint(R.string.voice_unavailable)
        VoiceState.Retry -> VoiceHint(R.string.voice_retry)
        VoiceState.TooLong -> VoiceHint(R.string.voice_too_long)
        else -> Unit
    }
}

@Composable
private fun VoiceHint(message: Int) {
    Text(stringResource(message), Modifier.padding(vertical = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
