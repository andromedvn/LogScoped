package andromedvn.logscope.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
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

@Composable
fun RecordingsScreen(
    controller: RecordingController,
    includeDeviceInfo: Boolean,
    onIncludeDeviceInfoChange: (Boolean) -> Unit,
    onExport: (RecordingInfo, Boolean) -> Unit,
    onDelete: (RecordingInfo) -> Unit,
    onBack: () -> Unit,
) {
    var recordings by remember { mutableStateOf(emptyList<RecordingInfo>()) }
    LaunchedEffect(Unit) {
        while (true) {
            recordings = withContext(Dispatchers.IO) { controller.listRecordings() }
            delay(1_000)
        }
    }
    Column(Modifier.fillMaxSize().background(LogScopeColors.Background).padding(16.dp)) {
        TextButton(onClick = onBack) { Text("← Back to apps") }
        Text("Recordings", style = MaterialTheme.typography.headlineMedium)
        Text("Bounded sessions and interrupted evidence saved on this phone.", color = LogScopeColors.Muted)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(includeDeviceInfo, onIncludeDeviceInfoChange)
            Text("Include device info in ZIP exports", color = LogScopeColors.Muted)
        }
        if (recordings.isEmpty()) {
            Column(Modifier.weight(1f).padding(28.dp), verticalArrangement = Arrangement.Center) {
                Text("No recordings yet", style = MaterialTheme.typography.headlineMedium)
                Text("Start recording from an app's live feed. Completed and partial sessions appear here.", color = LogScopeColors.Muted)
            }
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(recordings, key = RecordingInfo::id) { recording ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                        Text(recording.packageName, style = MaterialTheme.typography.titleMedium)
                        Text("${recording.state} · ${recording.reason}", style = MaterialTheme.typography.labelMedium, color = LogScopeColors.Faint)
                        Text("${recording.lineCount} lines · ${recording.byteCount / 1024} KiB", color = LogScopeColors.Muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (recording.state != andromedvn.logscope.recordings.RecordingState.RECORDING) {
                                TextButton(onClick = { onExport(recording, false) }) { Text("Export log") }
                                TextButton(onClick = { onExport(recording, true) }) { Text("Export ZIP") }
                            }
                            TextButton(onClick = { onDelete(recording) }) { Text("Delete", color = LogScopeColors.Danger) }
                        }
                    }
                }
            }
        }
    }
}
