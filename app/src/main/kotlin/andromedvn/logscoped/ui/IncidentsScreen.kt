package andromedvn.logscoped.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import andromedvn.logscoped.apps.AppIdentity
import andromedvn.logscoped.incidents.IncidentGroup
import andromedvn.logscoped.incidents.IncidentStorage
import andromedvn.logscoped.incidents.IncidentType
import andromedvn.logscoped.incidents.OfflineIncidentSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun IncidentsScreen(
    storage: IncidentStorage,
    apps: List<AppIdentity>,
    typeFilter: IncidentType?,
    onTypeFilterChange: (IncidentType?) -> Unit,
    listState: LazyListState,
    onApps: () -> Unit,
    onSaved: () -> Unit,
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

    val visible = if (typeFilter == null) groups else groups.filter { it.type == typeFilter }
    Column(Modifier.fillMaxSize().background(LogScopedColors.Background).statusBarsPadding()) {
        Column(Modifier.padding(horizontal = DvnDimens.Gutter, vertical = 12.dp)) {
            RootHeader(
                title = "Incidents",
                subtitle = "Crashes and ANRs saved on this phone",
                trailing = {
                    if (groups.isNotEmpty()) {
                        TextButton(onClick = { confirmDeleteAll = true }) {
                            Text("Delete all", style = MaterialTheme.typography.labelMedium, color = LogScopedColors.Danger)
                        }
                    }
                },
            )
            if (groups.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    CompactFilterChip("All", typeFilter == null, { onTypeFilterChange(null) })
                    IncidentType.entries.forEach { t ->
                        val tone = if (t == IncidentType.ANR) LogScopedColors.Warning else LogScopedColors.Danger
                        CompactFilterChip(t.name, typeFilter == t, { onTypeFilterChange(t) }, tone = tone)
                    }
                }
            }
        }
        if (visible.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.BugReport,
                title = "No incidents yet.",
                body = "Java, native, and ANR crashes appear here automatically.",
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .verticalFadingEdges(listState.canScrollBackward, listState.canScrollForward),
                contentPadding = PaddingValues(horizontal = DvnDimens.Gutter, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(DvnDimens.CardGap),
            ) {
                items(visible, key = IncidentGroup::signature) { group ->
                    val pkg = group.packages.sorted().firstOrNull().orEmpty()
                    val appLabel = apps.firstOrNull { it.packageName == pkg }?.label ?: pkg.ifBlank { "Unknown" }
                    val tone = if (group.type == IncidentType.ANR) LogScopedColors.Warning else LogScopedColors.Danger
                    val shape = RoundedCornerShape(DvnDimens.RadiusCard)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(Color.Transparent)
                            .border(1.dp, LogScopedColors.Border, shape)
                            .clickable(
                                onClick = { onIncident(group) },
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(color = LogScopedColors.Accent),
                            )
                            .padding(DvnDimens.CardPad),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PackageIcon(pkg, appLabel)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(group.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(appLabel, style = MaterialTheme.typography.labelSmall, color = LogScopedColors.Faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            CompactBadge(group.type.name, tone)
                            Text("×${group.occurrenceCount}", style = MaterialTheme.typography.labelMedium, color = LogScopedColors.Accent)
                        }
                    }
                }
            }
        }
        DvnFloatingDock(
            selected = "incidents",
            onApps = onApps,
            onIncidents = {},
            onSaved = onSaved,
        )
    }

    if (confirmDeleteAll) {
        val totalOccurrences = groups.sumOf(IncidentGroup::occurrenceCount)
        DvnOutlinedDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = "Delete all incidents?",
        ) {
            Text(
                "Removes ${groups.size} groups ($totalOccurrences occurrences) and saved excerpts. Saved files stay separate.",
                style = MaterialTheme.typography.bodyMedium,
                color = LogScopedColors.Muted,
            )
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { confirmDeleteAll = false }) { Text("Cancel", color = LogScopedColors.Muted) }
                TextButton(onClick = { confirmDeleteAll = false; onDeleteAll() }) {
                    Text("Delete all", fontWeight = FontWeight.Bold, color = LogScopedColors.Danger)
                }
            }
        }
    }
}

@Composable
fun IncidentDetailScreen(
    group: IncidentGroup,
    onBack: () -> Unit,
    onExport: (Boolean) -> Unit,
    includeDeviceInfo: Boolean,
    onIncludeDeviceInfoChange: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    val timeFormat = remember { SimpleDateFormat("MMM d · HH:mm:ss", Locale.US) }
    val tone = if (group.type == IncidentType.ANR) LogScopedColors.Warning else LogScopedColors.Danger
    val hint = remember(group) { OfflineIncidentSummary.summarize(group) }

    Column(
        Modifier
            .fillMaxSize()
            .background(LogScopedColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(DvnDimens.Gutter),
    ) {
        BackIconButton(onBack, "Back to Incidents")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactBadge(group.type.name, tone)
            CompactBadge("${group.occurrenceCount} occurrences", LogScopedColors.Accent)
        }
        Text(group.title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 10.dp))
        Text(group.packages.sorted().joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = LogScopedColors.Muted)
        SectionLabel("Recurrence")
        LedgerCard(listOf(
            "First seen" to timeFormat.format(Date(group.firstSeen * 1_000L)),
            "Last seen" to timeFormat.format(Date(group.lastSeen * 1_000L)),
            "Occurrences" to group.occurrenceCount.toString(),
        ))
        SectionLabel("Normalized signature")
        EvidenceCard(group.signature, muted = true)
        SectionLabel("Latest excerpt")
        EvidenceCard(group.latestExcerpt)
        if (hint != null) {
            SectionLabel("Note")
            Text(hint, style = MaterialTheme.typography.bodyMedium, color = LogScopedColors.Muted)
        }
        VerticalSpace(18)
        WarmButton(
            text = "Export incident",
            onClick = { showExportDialog = true },
            leadingIcon = Icons.Outlined.Download,
        )
        TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Delete incident group", style = MaterialTheme.typography.labelMedium, color = LogScopedColors.Danger)
        }
    }

    if (showExportDialog) {
        DvnOutlinedDialog(onDismissRequest = { showExportDialog = false }, title = "Export incident") {
            SettingsToggleItem(
                title = "Include device info",
                subtitle = "Android version, model, and Log Scoped version.",
                checked = includeDeviceInfo,
                onCheckedChange = onIncludeDeviceInfoChange,
            )
            Spacer(Modifier.height(14.dp))
            WarmButton(
                text = "Export ZIP",
                onClick = { showExportDialog = false; onExport(true) },
                critical = true,
                leadingIcon = Icons.Outlined.Download,
            )
            TextButton(onClick = { showExportDialog = false }, modifier = Modifier.fillMaxWidth()) {
                Text("Cancel", style = MaterialTheme.typography.labelMedium, color = LogScopedColors.Muted)
            }
        }
    }

    if (confirmDelete) {
        DvnOutlinedDialog(
            onDismissRequest = { confirmDelete = false },
            title = "Delete incident group?",
        ) {
            Text(
                "Removes ${group.occurrenceCount} saved occurrences and excerpt files from this phone.",
                style = MaterialTheme.typography.bodyMedium,
                color = LogScopedColors.Muted,
            )
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = LogScopedColors.Muted) }
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text("Delete", fontWeight = FontWeight.Bold, color = LogScopedColors.Danger)
                }
            }
        }
    }
}
