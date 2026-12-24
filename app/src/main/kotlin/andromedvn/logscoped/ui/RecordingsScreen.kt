package andromedvn.logscoped.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Dehaze
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import andromedvn.logscoped.recordings.RecordingController
import andromedvn.logscoped.recordings.RecordingInfo
import andromedvn.logscoped.recordings.RecordingState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import andromedvn.logscoped.logs.LogFilter
import andromedvn.logscoped.logs.LogLevel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class RecordingAction { STOP_SAVE, EXPORT_LOG, EXPORT_ZIP, DELETE }

fun availableRecordingActions(state: RecordingState): List<RecordingAction> = when (state) {
    RecordingState.RECORDING -> listOf(RecordingAction.STOP_SAVE, RecordingAction.DELETE)
    RecordingState.SAVED,
    RecordingState.PARTIAL,
    -> listOf(RecordingAction.EXPORT_LOG, RecordingAction.EXPORT_ZIP, RecordingAction.DELETE)
    RecordingState.FAILED -> listOf(RecordingAction.DELETE)
}

fun recordingAppLabel(recording: RecordingInfo, apps: List<AppIdentity>): String =
    if (recording.packageName == RecordingController.ALL_PACKAGES) "Live logs"
    else apps.firstOrNull { it.packageName == recording.packageName }?.label ?: recording.packageName

internal fun formatRecordingFilter(filter: LogFilter): String {
    val parts = mutableListOf<String>()
    when {
        filter.exactLevels.isNotEmpty() -> parts += filter.exactLevels.sortedBy { it.ordinal }.joinToString("/") { it.letter }
        filter.minimumLevel != LogLevel.VERBOSE -> parts += "${filter.minimumLevel.letter}+"
    }
    filter.tag?.takeIf { it.isNotBlank() }?.let { parts += "tag:$it" }
    if (filter.query.isNotBlank()) parts += "\"${filter.query}\""
    if (filter.caseSensitive) parts += "case"
    return if (parts.isEmpty()) "All levels" else parts.joinToString(" · ")
}

internal fun formatRecordedWindow(startedAtMillis: Long, endedAtMillis: Long?): String {
    val full = SimpleDateFormat("MMM d · HH:mm:ss", Locale.US)
    val timeOnly = SimpleDateFormat("HH:mm:ss", Locale.US)
    val dayKey = SimpleDateFormat("yyyyMMdd", Locale.US)
    val startDate = Date(startedAtMillis)
    if (endedAtMillis == null || endedAtMillis <= startedAtMillis) return full.format(startDate)
    val endDate = Date(endedAtMillis)
    return if (dayKey.format(startDate) == dayKey.format(endDate)) {
        "${full.format(startDate)} -> ${timeOnly.format(endDate)}"
    } else {
        "${full.format(startDate)} -> ${full.format(endDate)}"
    }
}

fun recordingReasonLabel(recording: RecordingInfo): String = when {
    recording.state == RecordingState.RECORDING -> "Recording now"
    recording.reason == "snapshot" -> "Saved logs"
    recording.reason == "completed" -> "Saved"
    recording.reason == "interrupted" -> "Recovered after restart"
    recording.reason == "size-limit" -> "Storage limit reached"
    recording.reason == "duration-limit" -> "Previous 30-minute limit"
    recording.state == RecordingState.PARTIAL -> "Partial recording"
    recording.state == RecordingState.FAILED -> "Recording failed"
    else -> "Saved"
}

@Composable
fun RecordingsScreen(
    controller: RecordingController,
    apps: List<AppIdentity>,
    listState: LazyListState,
    maxRecordingMiB: Int,
    includeDeviceInfo: Boolean,
    onIncludeDeviceInfoChange: (Boolean) -> Unit,
    onExport: (RecordingInfo, Boolean) -> Unit,
    onStopRecording: (String) -> Unit,
    onDelete: (RecordingInfo) -> Unit,
    onApps: () -> Unit,
    onIncidents: () -> Unit,
) {
    var recordings by remember { mutableStateOf(emptyList<RecordingInfo>()) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var pendingDelete by remember { mutableStateOf<RecordingInfo?>(null) }
    var pendingExport by remember { mutableStateOf<RecordingInfo?>(null) }
    var exportZip by remember { mutableStateOf(true) }
    val maxCapBytes = maxRecordingMiB.toLong() * 1024L * 1024L

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            recordings = withContext(Dispatchers.IO) { controller.listRecordings() }
            delay(1_000)
        }
    }

    Column(Modifier.fillMaxSize().background(LogScopedColors.Background).statusBarsPadding()) {
        Column(Modifier.padding(horizontal = DvnDimens.Gutter, vertical = 12.dp)) {
            RootHeader("Saved", "Kept on this phone until you delete them")
            if (recordings.isNotEmpty()) {
                val activeCount = recordings.count { it.state == RecordingState.RECORDING }
                val totalBytes = recordings.sumOf(RecordingInfo::byteCount)
                Spacer(Modifier.height(12.dp))
                LedgerCard(listOf(
                    "Active" to if (activeCount > 0) "$activeCount recording${if (activeCount == 1) "" else "s"}" else "None",
                    "Files" to recordings.size.toString(),
                    "Disk used" to formatByteSize(totalBytes),
                ))
            }
        }
        if (recordings.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.Album,
                title = "No saved files yet.",
                body = "Use Save logs or Record on any app or Live logs.",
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
                items(recordings, key = RecordingInfo::id) { recording ->
                    val appLabel = recordingAppLabel(recording, apps)
                    val isLiveAll = recording.packageName == RecordingController.ALL_PACKAGES
                    val isRec = recording.state == RecordingState.RECORDING
                    val stateLabel = when {
                        isRec -> "Recording"
                        recording.reason == "snapshot" -> "Saved logs"
                        recording.state == RecordingState.SAVED -> "Saved"
                        recording.state == RecordingState.PARTIAL -> "Partial"
                        else -> "Failed"
                    }
                    val stateColor = when (recording.state) {
                        RecordingState.RECORDING -> LogScopedColors.Danger
                        RecordingState.SAVED -> LogScopedColors.Success
                        RecordingState.PARTIAL -> LogScopedColors.Warning
                        RecordingState.FAILED -> LogScopedColors.Danger
                    }
                    val shape = RoundedCornerShape(DvnDimens.RadiusCard)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(if (isRec) LogScopedColors.CardActiveFill else Color.Transparent)
                            .border(if (isRec) 2.dp else 1.dp, if (isRec) LogScopedColors.Accent else LogScopedColors.Border, shape)
                            .padding(DvnDimens.CardPad),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (isLiveAll) {
                                Box(
                                    modifier = Modifier
                                        .size(DvnDimens.IconWellSize)
                                        .clip(RoundedCornerShape(DvnDimens.RadiusWell))
                                        .background(LogScopedColors.Accent.copy(alpha = 0.15f))
                                        .border(1.dp, LogScopedColors.Border, RoundedCornerShape(DvnDimens.RadiusWell)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Outlined.Dehaze, contentDescription = null, tint = LogScopedColors.Accent)
                                }
                            } else {
                                PackageIcon(recording.packageName, appLabel)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(appLabel, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (isLiveAll) "All apps + system" else recording.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LogScopedColors.Faint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            StatusPill(stateLabel, stateColor, showDot = isRec, pulseDot = isRec)
                        }
                        if (isRec) {
                            DvnDottedReceiptRow("Started", formatRecordedWindow(recording.startedAt, null))
                            DvnDottedReceiptRow("Elapsed", formatElapsed(recording.startedAt, nowMillis))
                            DvnDottedReceiptRow("Content", "${formatLineCount(recording.lineCount)} lines · ${formatByteSize(recording.byteCount)} / $maxRecordingMiB MiB")
                            DvnDottedReceiptRow("Filter", formatRecordingFilter(recording.filter))
                        } else if (recording.reason == "snapshot") {
                            DvnDottedReceiptRow("Saved", formatRecordedWindow(recording.startedAt, null))
                            DvnDottedReceiptRow("Content", "${formatLineCount(recording.lineCount)} lines · ${formatByteSize(recording.byteCount)}")
                            DvnDottedReceiptRow("Filter", formatRecordingFilter(recording.filter))
                        } else {
                            DvnDottedReceiptRow("Recorded", formatRecordedWindow(recording.startedAt, recording.endedAt))
                            DvnDottedReceiptRow("Duration", recording.endedAt?.let { formatElapsed(recording.startedAt, it) } ?: "Unknown")
                            DvnDottedReceiptRow("Content", "${formatLineCount(recording.lineCount)} lines · ${formatByteSize(recording.byteCount)}")
                            DvnDottedReceiptRow("Status", recordingReasonLabel(recording))
                            DvnDottedReceiptRow("Filter", formatRecordingFilter(recording.filter))
                        }
                        if (isRec) {
                            DvnHollowTube(recording.byteCount.toFloat() / maxCapBytes.coerceAtLeast(1L).toFloat())
                            WarmButton(
                                text = "Stop & save",
                                onClick = { onStopRecording(recording.packageName) },
                                critical = true,
                                leadingIcon = Icons.Outlined.Stop,
                                tone = LogScopedColors.Danger,
                            )
                        } else {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                if (recording.state == RecordingState.SAVED || recording.state == RecordingState.PARTIAL) {
                                    TextButton(onClick = { exportZip = true; pendingExport = recording }) {
                                        Text("Export", style = MaterialTheme.typography.labelMedium, color = LogScopedColors.Accent)
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { pendingDelete = recording }) {
                                    Text("Delete", style = MaterialTheme.typography.labelMedium, color = LogScopedColors.Danger)
                                }
                            }
                        }
                    }
                }
            }
        }
        DvnFloatingDock(
            selected = "saved",
            onApps = onApps,
            onIncidents = onIncidents,
            onSaved = {},
        )
    }

    pendingExport?.let { recording ->
        DvnOutlinedDialog(onDismissRequest = { pendingExport = null }, title = "Export file") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(false to "Plain .log", true to "ZIP bundle").forEach { (isZip, label) ->
                    val active = exportZip == isZip
                    val chipShape = RoundedCornerShape(DvnDimens.RadiusCard)
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(chipShape)
                            .background(if (active) LogScopedColors.Accent.copy(alpha = 0.16f) else Color.Transparent)
                            .border(if (active) 2.dp else 1.dp, if (active) LogScopedColors.Accent else LogScopedColors.Border, chipShape)
                            .clickable { exportZip = isZip }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) LogScopedColors.Accent else LogScopedColors.Muted)
                    }
                }
            }
            if (exportZip) {
                Spacer(Modifier.height(10.dp))
                SettingsToggleItem(
                    title = "Include device info",
                    subtitle = "Android version, model, and Log Scoped version.",
                    checked = includeDeviceInfo,
                    onCheckedChange = onIncludeDeviceInfoChange,
                )
            }
            Spacer(Modifier.height(14.dp))
            WarmButton(
                text = if (exportZip) "Export ZIP" else "Export .log",
                onClick = {
                    pendingExport = null
                    onExport(recording, exportZip)
                },
                critical = true,
                leadingIcon = Icons.Outlined.Download,
            )
            TextButton(onClick = { pendingExport = null }, modifier = Modifier.fillMaxWidth()) {
                Text("Cancel", style = MaterialTheme.typography.labelMedium, color = LogScopedColors.Muted)
            }
        }
    }

    pendingDelete?.let { recording ->
        DvnOutlinedDialog(
            onDismissRequest = { pendingDelete = null },
            title = "Delete saved file?",
        ) {
            Text(
                "Removes ${recordingAppLabel(recording, apps)} (${formatLineCount(recording.lineCount)} lines · ${formatByteSize(recording.byteCount)}) from this phone.",
                style = MaterialTheme.typography.bodyMedium,
                color = LogScopedColors.Muted,
            )
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel", color = LogScopedColors.Muted) }
                TextButton(onClick = {
                    pendingDelete = null
                    onDelete(recording)
                }) {
                    Text("Delete", fontWeight = FontWeight.Bold, color = LogScopedColors.Danger)
                }
            }
        }
    }
}
