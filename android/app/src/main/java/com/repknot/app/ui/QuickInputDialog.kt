package com.repknot.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

private val QuickInputCategory.label: Int get() = when (this) {
    QuickInputCategory.Question -> R.string.quick_question
    QuickInputCategory.Idea -> R.string.quick_idea
}

@Composable
internal fun QuickInputDialog(
    context: QuestionContext, exerciseName: String, captured: CurrentRestKey?, rest: CurrentRest,
    now: () -> Long, changeRest: (CurrentRestKey, String, CurrentRestAction) -> Boolean, dismiss: () -> Unit,
) {
    var timerChanged by remember { mutableStateOf(false) }
    val app = LocalContext.current.applicationContext as RepknotApplication
    val scope = rememberCoroutineScope()
    var category by remember { mutableStateOf(QuickInputCategory.Question) }
    var draft by remember(context, category) { mutableStateOf("") }
    val voice = remember(context, category) { VoiceDraft { draft = it } }
    val dictating = voice.state.active
    val owner = remember(app, context, category) {
        quickInputOwner(app, context, category, scope)
    }
    DisposableEffect(owner) { onDispose { owner.close() } }
    LaunchedEffect(owner) { owner.load() }
    val items = owner.state.items
    val busy = owner.state.busy
    val failed = owner.state.failed

    fun cancelOrClose() {
        if (voice.state.active) voice.cancel() else if (!busy) dismiss()
    }

    AlertDialog(onDismissRequest = ::cancelOrClose, title = { Text(stringResource(R.string.quick_input)) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                if (category == QuickInputCategory.Question && draft.isEmpty() && captured != null) {
                    val action = currentRestAction(captured, rest.key, context.sessionExerciseId, now(), rest.extension)
                    if (action != null) {
                        val extended = action == CurrentRestAction.Undo
                        val seconds = captured.baseTargetS + if (extended) EXTRA_REST_S else 0
                        Text(stringResource(R.string.quick_rest_target, restText(seconds.toLong())),
                            style = MaterialTheme.typography.labelLarge)
                        FilledTonalButton(enabled = !dictating, onClick = {
                            if (category == QuickInputCategory.Question && draft.isEmpty() &&
                                changeRest(captured, context.sessionExerciseId, action)) timerChanged = true
                        }) { Text(stringResource(if (extended) R.string.quick_rest_undo else R.string.quick_rest_add)) }
                    }
                }
                Text(stringResource(R.string.quick_local))
                Column(Modifier.selectableGroup()) {
                    for (choice in QuickInputCategory.entries) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                            selected = choice == category, enabled = !busy, role = Role.RadioButton,
                            onClick = {
                                if (category != choice) {
                                    voice.cancel()
                                    category = choice
                                }
                            }), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(choice == category, onClick = null, enabled = !busy)
                            Text(stringResource(choice.label), Modifier.padding(start = 12.dp))
                        }
                    }
                }
                if (category == QuickInputCategory.Question) Text(exerciseName, style = MaterialTheme.typography.titleSmall)
                // Text fields can save their own editing state even when the caller uses remember.
                CompositionLocalProvider(LocalSaveableStateRegistry provides null) {
                    key(category) {
                        OutlinedTextField(draft, { if (it.length <= QUICK_INPUT_LIMIT) draft = it },
                            modifier = Modifier.fillMaxWidth(), enabled = !busy && !dictating, minLines = 2, maxLines = 4,
                            label = { Text(stringResource(R.string.quick_text)) },
                            supportingText = { Text("${draft.length}/$QUICK_INPUT_LIMIT") })
                    }
                }
                VoiceInput(voice, draft, enabled = !busy && items != null)
                if (failed) {
                    Text(stringResource(R.string.quick_error), color = MaterialTheme.colorScheme.error)
                    if (items == null) TextButton(onClick = { owner.load() }) { Text(stringResource(R.string.quick_retry)) }
                }
                for (item in items.orEmpty()) {
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(item.text, Modifier.weight(1f))
                        IconButton(enabled = !busy && !dictating, onClick = {
                            owner.delete(item)
                        }) {
                            Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.quick_delete, item.text))
                        }
                    }
                }
            }
        },
        confirmButton = {
            val focus = LocalFocusManager.current
            TextButton(enabled = !busy && !dictating && items != null && validQuickInput(draft), onClick = {
                focus.clearFocus()
                val text = draft
                owner.save(text) { draft = "" }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = ::cancelOrClose) {
            Text(stringResource(when {
                dictating -> R.string.voice_cancel
                timerChanged && draft.isEmpty() -> R.string.quick_close
                else -> R.string.cancel
            }))
        } },
    )
}
