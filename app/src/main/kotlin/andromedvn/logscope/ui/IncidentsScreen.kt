package andromedvn.logscope.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
fun IncidentsScreen(
    storage: IncidentStorage,
    onApps: () -> Unit,
    onRecordings: () -> Unit,
    onIncident: (IncidentGroup) -> Unit,
    onDeleteAll: () -> Unit,
) {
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
            RootHeader(
                title = "Incidents",
                subtitle = "Deterministic crashes & ANRs saved on this phone",
                trailing = {
                    if (groups.isNotEmpty()) {
                        TextButton(onClick = { confirmDeleteAll = true }) { Text("Delete all", color = LogScopeColors.Danger) }
                    }
                },
            )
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 11.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, LogScopeColors.Border, RoundedCornerShape(16.dp))
                            .clickable { onIncident(group) }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .border(1.dp, LogScopeColors.Border, RoundedCornerShape(13.dp))
                                .background(LogScopeColors.SurfaceStrong),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Outlined.BugReport,
                                contentDescription = null,
                                tint = LogScopeColors.AccentStrong,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(group.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Text(group.packages.joinToString(), style = MaterialTheme.typography.labelMedium, color = LogScopeColors.Faint, maxLines = 1)
                            Text(group.signature, style = MaterialTheme.typography.labelMedium, color = LogScopeColors.Muted, maxLines = 1)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            SmallBadge(group.type.name, if (group.type == IncidentType.ANR) LogScopeColors.Warning else LogScopeColors.Danger)
                            Text("×${group.occurrenceCount}", style = MaterialTheme.typography.titleMedium, color = LogScopeColors.AccentStrong)
                        }
                    }
                }
            }
        }
        FinalMixBottomNav("incidents", onApps = onApps, onIncidents = {}, onRecordings = onRecordings)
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
        BackButton(onBack, "Back to incidents")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallBadge(group.type.name, LogScopeColors.Danger)
            SmallBadge("${group.occurrenceCount} OCCURRENCES", LogScopeColors.AccentStrong)
        }
        Text(group.title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 10.dp))
        Text(group.packages.joinToString(), style = MaterialTheme.typography.labelMedium, color = LogScopeColors.Muted)
        SectionLabel("Recurrence")
        LedgerCard(listOf(
            "First seen" to timeFormat.format(Date(group.firstSeen * 1_000)),
            "Last seen" to timeFormat.format(Date(group.lastSeen * 1_000)),
            "Occurrences" to group.occurrenceCount.toString(),
        ))
        SectionLabel("Normalized signature")
        EvidenceCard(group.signature, muted = true)
        SectionLabel("Latest excerpt")
        EvidenceCard(group.latestExcerpt)
        SectionLabel("Offline summary")
        Text(OfflineIncidentSummary.summarize(group), color = LogScopeColors.Muted)
        VerticalSpace(16)
        SectionLabel("AI & export")
        SettingsToggleItem(
            title = "Include device info in ZIP exports",
            subtitle = "Add Android version, device model, and Log Scoped version to ZIP exports.",
            checked = includeDeviceInfo,
            onCheckedChange = onIncludeDeviceInfoChange,
        )
        WarmButton("AI incident report", onAiReport)
        WarmOutlinedButton("Export incident", onExport)
        TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Delete incident group", color = LogScopeColors.Danger)
        }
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
