package andromedvn.logscope.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import andromedvn.logscope.recordings.RecordingController
import andromedvn.logscope.recordings.RecordingInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext


enum class RecordingAction { STOP_SAVE, EXPORT_LOG, EXPORT_ZIP, DELETE }

fun availableRecordingActions(state: andromedvn.logscope.recordings.RecordingState): List<RecordingAction> = when (state) {
    andromedvn.logscope.recordings.RecordingState.RECORDING -> listOf(RecordingAction.STOP_SAVE, RecordingAction.DELETE)
    andromedvn.logscope.recordings.RecordingState.SAVED,
    andromedvn.logscope.recordings.RecordingState.PARTIAL,
    -> listOf(RecordingAction.EXPORT_LOG, RecordingAction.EXPORT_ZIP, RecordingAction.DELETE)
    andromedvn.logscope.recordings.RecordingState.FAILED -> listOf(RecordingAction.DELETE)
}

@Composable
fun RecordingsScreen(
    controller: RecordingController,
    includeDeviceInfo: Boolean,
    onIncludeDeviceInfoChange: (Boolean) -> Unit,
    onExport: (RecordingInfo, Boolean) -> Unit,
    onStopRecording: () -> Unit,
    onDelete: (RecordingInfo) -> Unit,
    onBack: () -> Unit,
    onIncidents: () -> Unit,
) {
    var recordings by remember { mutableStateOf(emptyList<RecordingInfo>()) }
    LaunchedEffect(Unit) {
        while (true) {
            recordings = withContext(Dispatchers.IO) { controller.listRecordings() }
            delay(1_000)
        }
    }
    Column(Modifier.fillMaxSize().background(LogScopeColors.Background).navigationBarsPadding()) {
        Column(Modifier.padding(16.dp)) {
            RootHeader("Recordings", "Bounded sessions kept on this phone")
            val latest = recordings.firstOrNull()
            LedgerCard(listOf(
                "Active" to (if (recordings.any { it.state == andromedvn.logscope.recordings.RecordingState.RECORDING }) "Recording" else "None"),
                "Latest" to (latest?.packageName ?: "None"),
                "Sessions" to recordings.size.toString(),
            ))
            SettingsToggleItem(
                title = "Include device info in ZIP exports",
                subtitle = "Add Android version, device model, and Log Scoped version to ZIP exports.",
                checked = includeDeviceInfo,
                onCheckedChange = onIncludeDeviceInfoChange,
            )
        }
        if (recordings.isEmpty()) {
            Column(Modifier.weight(1f).padding(28.dp), verticalArrangement = Arrangement.Center) {
                Text("No recordings yet", style = MaterialTheme.typography.headlineMedium)
                Text("Start recording from an app's live feed. Completed and partial sessions appear here.", color = LogScopeColors.Muted)
            }
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(recordings, key = RecordingInfo::id) { recording ->
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            PackageIcon(recording.packageName, recording.packageName)
                            Column(Modifier.weight(1f)) {
                                Text(recording.packageName, style = MaterialTheme.typography.titleMedium)
                                Text("${recording.state} · ${recording.reason}", style = MaterialTheme.typography.labelMedium, color = LogScopeColors.Faint)
                            }
                        }
                        Text("${recording.lineCount} lines · ${recording.byteCount / 1024} KiB", color = LogScopeColors.Muted)
                        if (recording.state == andromedvn.logscope.recordings.RecordingState.RECORDING) {
                            Text("Still capturing. Stop and save to enable exports.", color = LogScopeColors.Warning)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            availableRecordingActions(recording.state).forEach { action ->
                                when (action) {
                                    RecordingAction.STOP_SAVE -> TextButton(onClick = onStopRecording) { Text("Stop & save") }
                                    RecordingAction.EXPORT_LOG -> TextButton(onClick = { onExport(recording, false) }) { Text("Export log") }
                                    RecordingAction.EXPORT_ZIP -> TextButton(onClick = { onExport(recording, true) }) { Text("Export ZIP") }
                                    RecordingAction.DELETE -> TextButton(onClick = { onDelete(recording) }) { Text("Delete", color = LogScopeColors.Danger) }
                                }
                            }
                        }
                    }
                }
            }
        }
        FinalMixBottomNav("recordings", onApps = onBack, onIncidents = onIncidents, onRecordings = {})
    }
}
