package com.repknot.app

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.repknot.data.CloudState
import com.repknot.data.LabCoach
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private lateinit var coach: LabCoach

internal fun startCoachLab(app: RepknotApplication, scope: CoroutineScope) {
    coach = LabCoach(app.cloud, app.database.sessions(), app.noBackupFilesDir.resolve("coach.json")) {
        app.getSharedPreferences("sync_account", Context.MODE_PRIVATE).getString("user_id", null)
    }
    coach.observe(scope)
}

internal fun refreshCoachLab() = coach.requestRefresh()

@Composable
internal fun CoachLabPanel() {
    val app = LocalContext.current.applicationContext as RepknotApplication
    val account by app.cloud.state.collectAsState(CloudState.Loading)
    val finding by coach.visible.collectAsState()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    fun run(action: suspend () -> Unit) {
        busy = true
        failed = false
        scope.launch {
            try { withContext(Dispatchers.IO) { action() } }
            catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { failed = true }
            finally { busy = false }
        }
    }
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Coach · Local demo", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary)
                if (account is CloudState.SignedIn) {
                    TextButton(enabled = !busy, onClick = { run { coach.signOut() } }) { Text("Sign out") }
                }
            }
            when (account) {
                CloudState.Loading -> LinearProgressIndicator()
                CloudState.NotConfigured -> Text("Start the local emulator demo to connect.")
                CloudState.SignedOut -> if (app.getSharedPreferences("sync_account", Context.MODE_PRIVATE).contains("user_id")) {
                    Text("Demo signed out")
                } else {
                    Button(enabled = !busy, onClick = { run { coach.startDemo() } }) { Text("Start demo") }
                }
                is CloudState.SignedIn -> {
                    val result = finding
                    if (result != null) {
                        Text("${result.evidence.last().name} · ${result.resultLabel()}", style = MaterialTheme.typography.titleMedium)
                        result.evidence.asReversed().forEach {
                            Text(exposureLine(it.copy(sets = it.topSets)), style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(enabled = !busy, onClick = { run { coach.dismiss() } }) { Text("Dismiss observation") }
                    } else {
                        Text("No current observation")
                        TextButton(onClick = app::requestRefresh) { Text("Refresh demo") }
                    }
                }
            }
            if (failed) Text("Could not complete the demo action.", color = MaterialTheme.colorScheme.error)
        }
    }
}
