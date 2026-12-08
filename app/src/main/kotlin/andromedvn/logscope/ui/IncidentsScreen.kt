package andromedvn.logscope.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import andromedvn.logscope.incidents.IncidentGroup
import andromedvn.logscope.incidents.IncidentStorage
import andromedvn.logscope.incidents.IncidentType
import andromedvn.logscope.incidents.OfflineIncidentSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun IncidentsScreen(storage: IncidentStorage, onApps: () -> Unit, onIncident: (IncidentGroup) -> Unit, onDeleteAll: () -> Unit) {
    var groups by remember { mutableStateOf(emptyList<IncidentGroup>()) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            groups = withContext(Dispatchers.IO) { storage.listGroups() }
            delay(1_000)
        }
    }
    Column(Modifier.fillMaxSize().background(LogScopeColors.Background)) {
        Column(Modifier.padding(16.dp)) {
            Text("Incident history", style = MaterialTheme.typography.headlineMedium)
            Text("Deterministic crash and ANR groups saved on this phone.", color = LogScopeColors.Muted)
            if (groups.isNotEmpty()) TextButton(onClick = { confirmDeleteAll = true }) { Text("Delete all history", color = LogScopeColors.Danger) }
        }
        if (groups.isEmpty()) {
            Column(Modifier.weight(1f).padding(28.dp), verticalArrangement = Arrangement.Center) {
                Text("No incidents yet", style = MaterialTheme.typography.headlineMedium)
                Text("Capture is running. New Java, native, and ANR groups will appear here without using AI.", color = LogScopeColors.Muted)
                DebugIncidentButton()
            }
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(groups, key = IncidentGroup::signature) { group ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onIncident(group) }.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(group.title, style = MaterialTheme.typography.titleMedium)
                            Text(group.packages.joinToString(), style = MaterialTheme.typography.labelMedium, color = LogScopeColors.Faint)
                            Text(group.signature, style = MaterialTheme.typography.labelMedium, color = LogScopeColors.Muted)
                        }
                        Column {
                            SmallBadge(group.type.name, if (group.type == IncidentType.ANR) LogScopeColors.Warning else LogScopeColors.Danger)
                            Text("×${group.occurrenceCount}", style = MaterialTheme.typography.titleMedium, color = LogScopeColors.AccentStrong)
                        }
                    }
                }
            }
        }
        LogScopeBottomNav("incidents", onApps = onApps, onIncidents = {})
    }
    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text("Delete all incident history?") },
            text = { Text("This removes every incident group, excerpt, and saved AI report from this phone. Recordings are kept separately.") },
            confirmButton = { TextButton(onClick = { confirmDeleteAll = false; onDeleteAll() }) { Text("Delete all", color = LogScopeColors.Danger) } },
            dismissButton = { TextButton(onClick = { confirmDeleteAll = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun IncidentDetailScreen(
    group: IncidentGroup,
    onBack: () -> Unit,
    onExport: () -> Unit,
    onAiReport: () -> Unit,
    includeDeviceInfo: Boolean,
    onIncludeDeviceInfoChange: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val timeFormat = remember { SimpleDateFormat("MMM d · HH:mm:ss", Locale.US) }
    Column(Modifier.fillMaxSize().background(LogScopeColors.Background).verticalScroll(rememberScrollState()).padding(16.dp)) {
        TextButton(onClick = onBack) { Text("← Back to incidents") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallBadge(group.type.name, LogScopeColors.Danger)
            SmallBadge("${group.occurrenceCount} OCCURRENCES", LogScopeColors.AccentStrong)
        }
        Text(group.title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 10.dp))
        Text(group.packages.joinToString(), style = MaterialTheme.typography.labelMedium, color = LogScopeColors.Muted)
        SectionLabel("Recurrence")
        Text("First seen  ${timeFormat.format(Date(group.firstSeen * 1_000))}")
        Text("Last seen  ${timeFormat.format(Date(group.lastSeen * 1_000))}")
        SectionLabel("Normalized signature")
        SelectionContainer { Text(group.signature, style = MaterialTheme.typography.labelMedium, color = LogScopeColors.Muted) }
        SectionLabel("Latest excerpt")
        SelectionContainer { Text(group.latestExcerpt, style = MaterialTheme.typography.labelMedium) }
        SectionLabel("Offline summary")
        Text(OfflineIncidentSummary.summarize(group), color = LogScopeColors.Muted)
        VerticalSpace(16)
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Checkbox(includeDeviceInfo, onIncludeDeviceInfoChange)
            Text("Include device info", color = LogScopeColors.Muted)
        }
        WarmOutlinedButton("AI incident report", onAiReport)
        WarmOutlinedButton("Export incident", onExport)
        WarmOutlinedButton("Delete incident group", { confirmDelete = true })
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this incident group?") },
            text = { Text("This removes the recurrence history and all saved excerpts from this phone.") },
            confirmButton = { TextButton(onClick = onDelete) { Text("Delete", color = LogScopeColors.Danger) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}
