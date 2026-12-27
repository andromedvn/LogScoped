package andromedvn.logscoped.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Dehaze
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Visibility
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import andromedvn.logscoped.apps.AppIdentity
import andromedvn.logscoped.recordings.RecordingController
import andromedvn.logscoped.recordings.RecordingInfo
import andromedvn.logscoped.recordings.RecordingState
import andromedvn.logscoped.utils.LogScopedLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import andromedvn.logscoped.logs.LogFilter
import andromedvn.logscoped.logs.LogLevel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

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

internal fun formatTimeOfDay(epochMillis: Long): String =
    SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(epochMillis))

internal fun formatCollapsedWindow(startedAtMillis: Long, endedAtMillis: Long?): String =
    if (endedAtMillis == null || endedAtMillis <= startedAtMillis) {
        formatTimeOfDay(startedAtMillis)
    } else {
        "${formatTimeOfDay(startedAtMillis)} -> ${formatTimeOfDay(endedAtMillis)}"
    }

/**
 * Compact collapsed-card summary (M2): lines, duration, notable reason, severity
 * tallies, then the filter summary. Counts of -1 (legacy .meta) are omitted, an
 * empty recording reads "No logs", a known clean recording reads "0 err", and a
 * default filter renders nothing (no "All levels").
 */
internal fun formatSavedSummary(
    lineCount: Long,
    errorCount: Int,
    warningCount: Int,
    durationText: String?,
    reason: String,
    filter: LogFilter,
): String {
    val parts = mutableListOf("${formatLineCount(lineCount)} lines")
    if (durationText != null) parts += durationText
    when (reason) {
        "interrupted" -> parts += "Interrupted"
        "size-limit", "duration-limit" -> parts += "Cap hit"
        "imported" -> parts += "Imported"
        "snapshot" -> parts += "Snapshot"
    }
    if (errorCount >= 0) {
        when {
            lineCount == 0L -> parts += "No logs"
            errorCount > 0 -> {
                parts += "$errorCount err"
                if (warningCount > 0) parts += "$warningCount warn"
            }
            warningCount > 0 -> parts += "$warningCount warn"
            else -> parts += "0 err"
        }
    }
    if (filter != LogFilter()) {
        val filterSummary = formatRecordingFilter(filter)
        if (filterSummary != "All levels") parts += filterSummary
    }
    return parts.joinToString(" · ")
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

internal data class SavedSection(val label: String, val sortKey: Long)

internal fun savedSectionFor(recording: RecordingInfo, nowMillis: Long): SavedSection {
    if (recording.state == RecordingState.RECORDING) return SavedSection("RECORDING", Long.MIN_VALUE)
    val dayStart = startOfDayMillis(recording.startedAt, TimeZone.getDefault())
    return SavedSection(savedSectionLabelFor(dayStart, nowMillis), dayStart)
}

private fun savedSectionLabelFor(dayStart: Long, nowMillis: Long): String {
    val zone = TimeZone.getDefault()
    val todayStart = startOfDayMillis(nowMillis, zone)
    val yesterdayStart = Calendar.getInstance(zone, Locale.US).apply {
        timeInMillis = todayStart
        add(Calendar.DAY_OF_YEAR, -1)
    }.timeInMillis
    return when {
        dayStart == todayStart -> "TODAY"
        dayStart == yesterdayStart -> "YESTERDAY"
        else -> SimpleDateFormat("MMM d", Locale.US).format(Date(dayStart)).uppercase(Locale.US)
    }
}

internal fun buildSavedSections(
    recordings: List<RecordingInfo>,
    order: SavedSortOrder,
    nowMillis: Long,
): List<Pair<SavedSection, List<RecordingInfo>>> {
    val sections = mutableListOf<Pair<SavedSection, List<RecordingInfo>>>()
    val active = recordings.filter { it.state == RecordingState.RECORDING }.sortedByDescending { it.startedAt }
    if (active.isNotEmpty()) sections += SavedSection("RECORDING", Long.MIN_VALUE) to active
    val rest = recordings.filterNot { it.state == RecordingState.RECORDING }
    when (order) {
        SavedSortOrder.NEWEST -> rest
            .groupBy { startOfDayMillis(it.startedAt, TimeZone.getDefault()) }
            .entries.sortedByDescending { it.key }
            .forEach { (dayStart, items) ->
                sections += SavedSection(savedSectionLabelFor(dayStart, nowMillis), dayStart) to
                    items.sortedByDescending { it.startedAt }
            }
        SavedSortOrder.OLDEST -> rest
            .groupBy { startOfDayMillis(it.startedAt, TimeZone.getDefault()) }
            .entries.sortedBy { it.key }
            .forEach { (dayStart, items) ->
                sections += SavedSection(savedSectionLabelFor(dayStart, nowMillis), dayStart) to
                    items.sortedBy { it.startedAt }
            }
        SavedSortOrder.LARGEST -> sections +=
            SavedSection("LARGEST FIRST", Long.MAX_VALUE) to rest.sortedByDescending { it.byteCount }
    }
    return sections
}

private fun startOfDayMillis(millis: Long, zone: TimeZone): Long =
    Calendar.getInstance(zone, Locale.US).apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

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
    redactSecrets: Boolean,
    onRedactSecretsChange: (Boolean) -> Unit,
    savedSortOrder: SavedSortOrder,
    onViewRecording: (RecordingInfo) -> Unit,
    onRenameRecording: (RecordingInfo, String) -> Unit,
    onImport: () -> Unit,
) {
    var recordings by remember { mutableStateOf(emptyList<RecordingInfo>()) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var pendingDelete by remember { mutableStateOf<RecordingInfo?>(null) }
    var pendingExport by remember { mutableStateOf<RecordingInfo?>(null) }
    var pendingRename by remember { mutableStateOf<RecordingInfo?>(null) }
    var renameText by remember { mutableStateOf("") }
    var exportZip by remember { mutableStateOf(true) }
    var showExportPreview by remember { mutableStateOf(false) }
    var exportPreviewLines by remember { mutableStateOf(emptyList<String>()) }
    var expandedIds by rememberSaveable { mutableStateOf(listOf<String>()) }
    val maxCapBytes = maxRecordingMiB.toLong() * 1024L * 1024L

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            recordings = withContext(Dispatchers.IO) {
                // One-time backfill: legacy recordings carry -1 tallies until counted.
                recordings.filter { it.errorCount == -1 && it.warningCount == -1 && it.byteCount <= 4L * 1024L * 1024L }
                    .forEach {
                        runCatching { controller.backfillSeverityCounts(it.id) }
                            .onFailure { LogScopedLogger.logError("Recordings", "Legacy metadata backfill failed", it) }
                    }
                controller.listRecordings()
            }
            delay(1_000)
        }
    }

    fun toggleExpanded(id: String) {
        expandedIds = if (id in expandedIds) expandedIds - id else expandedIds + id
    }

    Column(Modifier.fillMaxSize().background(LogScopedColors.Background).statusBarsPadding()) {
        Column(Modifier.padding(horizontal = DvnDimens.Gutter, vertical = 12.dp)) {
            RootHeader(
                kicker = "SAVED FILES",
                title = "Log Scoped",
                subtitle = "Kept on this phone until you delete them",
                trailing = {
                    DvnHeaderActionButton(
                        label = "Import",
                        onClick = onImport,
                        tone = LogScopedColors.Accent,
                    )
                },
            )
            if (recordings.isNotEmpty()) {
                val activeCount = recordings.count { it.state == RecordingState.RECORDING }
                val totalBytes = recordings.sumOf(RecordingInfo::byteCount)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiTile("FILES", Modifier.weight(1f)) {
                        Text(
                            formatLineCount(recordings.size.toLong()),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                            ),
                            color = LogScopedColors.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.alignByBaseline(),
                        )
                        if (activeCount > 0) {
                            Text(
                                " · $activeCount rec",
                                style = MaterialTheme.typography.labelSmall,
                                color = LogScopedColors.Danger,
                                maxLines = 1,
                                modifier = Modifier.alignByBaseline(),
                            )
                        }
                    }
                    KpiTile("DISK USED", Modifier.weight(1f)) {
                        val size = formatByteSize(totalBytes)
                        val unit = size.substringAfterLast(' ', "")
                        val number = if (unit.isEmpty()) size else size.removeSuffix(unit).trim()
                        Text(
                            number,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                            ),
                            color = LogScopedColors.Text,
                            maxLines = 1,
                            modifier = Modifier.alignByBaseline(),
                        )
                        if (unit.isNotEmpty()) {
                            Spacer(Modifier.width(4.dp))
                            Text(
                                unit,
                                style = MaterialTheme.typography.labelSmall,
                                color = LogScopedColors.Faint,
                                maxLines = 1,
                                modifier = Modifier.alignByBaseline(),
                            )
                        }
                    }
                }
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
                buildSavedSections(recordings, savedSortOrder, nowMillis).forEach { (section, entries) ->
                    item(key = "section-${section.sortKey}-${section.label}") {
                        SectionLabel(section.label)
                    }
                    items(entries, key = RecordingInfo::id) { recording ->
                        RecordingCard(
                            recording = recording,
                            appLabel = recording.displayName.ifBlank { recordingAppLabel(recording, apps) },
                            isLiveAll = recording.packageName == RecordingController.ALL_PACKAGES,
                            expanded = recording.id in expandedIds,
                            nowMillis = nowMillis,
                            maxCapBytes = maxCapBytes,
                            maxRecordingMiB = maxRecordingMiB,
                            onToggle = { toggleExpanded(recording.id) },
                            onStop = { onStopRecording(recording.packageName) },
                            onView = { onViewRecording(recording) },
                            onRename = {
                                renameText = recording.displayName.ifBlank { recordingAppLabel(recording, apps) }
                                pendingRename = recording
                            },
                            onExport = { exportZip = true; pendingExport = recording },
                            onDelete = { pendingDelete = recording },
                        )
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
            SettingsToggleItem(
                title = "Redact common secrets",
                subtitle = "Masks common patterns only. Review before sharing.",
                checked = redactSecrets,
                onCheckedChange = onRedactSecretsChange,
            )
            TextButton(onClick = {
                exportPreviewLines = emptyList()
                showExportPreview = true
            }) {
                Text("Preview", style = MaterialTheme.typography.labelMedium, color = LogScopedColors.Accent)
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

    if (showExportPreview) {
        pendingExport?.let { recording ->
            LaunchedEffect(recording.id, redactSecrets) {
                exportPreviewLines = withContext(Dispatchers.IO) {
                    val redactor = if (redactSecrets) {
                        val inner = andromedvn.logscoped.utils.LogRedactor()
                        ({ line: String -> inner.redact(line) })
                    } else {
                        null
                    }
                    runCatching {
                        java.nio.file.Files.newBufferedReader(recording.path, java.nio.charset.StandardCharsets.UTF_8)
                            .use { reader ->
                                reader.lineSequence().take(200).map { line -> redactor?.invoke(line) ?: line }.toList()
                            }
                    }.getOrDefault(emptyList())
                }
            }
            DvnOutlinedDialog(onDismissRequest = { showExportPreview = false }, title = "Export preview") {
                Text(
                    "First ${exportPreviewLines.size} lines" + if (redactSecrets) ", after redaction." else ". Redaction is off.",
                    style = MaterialTheme.typography.labelSmall,
                    color = LogScopedColors.Muted,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    exportPreviewLines.joinToString("\n"),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = LogScopedColors.Text,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                        .verticalScroll(rememberScrollState()),
                )
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = { showExportPreview = false }, modifier = Modifier.fillMaxWidth()) {
                    Text("Close", style = MaterialTheme.typography.labelMedium, color = LogScopedColors.Muted)
                }
            }
        }
    }

    pendingRename?.let { recording ->
        DvnOutlinedDialog(onDismissRequest = { pendingRename = null }, title = "Rename saved file") {
            androidx.compose.material3.OutlinedTextField(
                value = renameText,
                onValueChange = { renameText = it.take(80) },
                singleLine = true,
                label = { Text("Display name") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { pendingRename = null }) {
                    Text("Cancel", color = LogScopedColors.Muted)
                }
                TextButton(onClick = {
                    val current = recording
                    val currentLabel = current.displayName.ifBlank { recordingAppLabel(current, apps) }
                    val next = renameText.trim()
                    if (next.isNotEmpty() && next != currentLabel) {
                        onRenameRecording(current, next)
                    }
                    pendingRename = null
                }) {
                    Text("Save", fontWeight = FontWeight.Bold, color = LogScopedColors.Accent)
                }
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

@Composable
private fun RecordingCard(
    recording: RecordingInfo,
    appLabel: String,
    isLiveAll: Boolean,
    expanded: Boolean,
    nowMillis: Long,
    maxCapBytes: Long,
    maxRecordingMiB: Int,
    onToggle: () -> Unit,
    onStop: () -> Unit,
    onView: () -> Unit,
    onRename: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    val isRec = recording.state == RecordingState.RECORDING
    val filterIsDefault = recording.filter == LogFilter()
    val stateLabel = when {
        isRec -> "Recording"
        recording.reason == "snapshot" -> "Saved logs"
        recording.state == RecordingState.SAVED -> "Saved"
        recording.state == RecordingState.PARTIAL -> "Partial"
        else -> "Failed"
    }
    val shape = RoundedCornerShape(DvnDimens.RadiusCard)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isRec) LogScopedColors.CardActiveFill else Color.Transparent)
            .border(if (isRec) 2.dp else 1.dp, if (isRec) LogScopedColors.Accent else LogScopedColors.Border, shape)
            .animateContentSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Row 1: icon well + label and time window + bold accent size and muted state.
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
                    if (isRec) {
                        if (isLiveAll) "All apps + system" else recording.packageName
                    } else {
                        formatCollapsedWindow(recording.startedAt, recording.endedAt)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = LogScopedColors.Faint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isRec) {
                StatusPill("Recording", LogScopedColors.Danger, showDot = true, pulseDot = true)
            } else {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        formatByteSize(recording.byteCount),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = LogScopedColors.Accent,
                        maxLines = 1,
                    )
                    Text(
                        stateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = LogScopedColors.Faint,
                        maxLines = 1,
                    )
                }
            }
        }
        if (isRec) {
            // Active recording: compact 2x2 grid + tube + stop, unchanged.
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MiniStat("STARTED", formatTimeOfDay(recording.startedAt), Modifier.weight(1f))
                    MiniStat("ELAPSED", formatElapsed(recording.startedAt, nowMillis), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MiniStat("SIZE", "${formatByteSize(recording.byteCount)} / $maxRecordingMiB MiB", Modifier.weight(1f))
                    if (filterIsDefault) {
                        MiniStat("LINES", "${formatLineCount(recording.lineCount)} lines", Modifier.weight(1f))
                    } else {
                        MiniStat("FILTER", formatRecordingFilter(recording.filter), Modifier.weight(1f))
                    }
                }
            }
            DvnHollowTube(recording.byteCount.toFloat() / maxCapBytes.coerceAtLeast(1L).toFloat())
            WarmButton(
                text = "Stop & save",
                onClick = onStop,
                critical = true,
                leadingIcon = Icons.Outlined.Stop,
                tone = LogScopedColors.Danger,
            )
        } else {
            // Row 2: morphing summary (collapsed) / DETAILS header (expanded) on the left,
            // bare rotating chevron on the right; the whole row toggles expand/collapse.
            val chevronRotation by animateFloatAsState(
                targetValue = if (expanded) 180f else 0f,
                animationSpec = tween(DvnMotion.MS_MODAL, easing = DvnMotion.SilkyEasing),
                label = "saved-chevron",
            )
            val durationText = recording.endedAt
                ?.takeIf { it > recording.startedAt }
                ?.let { formatElapsed(recording.startedAt, it) }
            val summary = formatSavedSummary(
                recording.lineCount,
                recording.errorCount,
                recording.warningCount,
                durationText,
                recording.reason,
                recording.filter,
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 32.dp)
                    .clickable { onToggle() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedContent(
                    targetState = expanded,
                    transitionSpec = {
                        (fadeIn(tween(DvnMotion.MS_MODAL, easing = DvnMotion.SilkyEasing)) +
                            slideInVertically(tween(DvnMotion.MS_MODAL, easing = DvnMotion.SilkyEasing)) { it / 3 }) togetherWith
                            (fadeOut(tween(DvnMotion.MS_MODAL, easing = DvnMotion.SilkyEasing)) +
                            slideOutVertically(tween(DvnMotion.MS_MODAL, easing = DvnMotion.SilkyEasing)) { -it / 3 })
                    },
                    modifier = Modifier.weight(1f),
                    label = "saved-row2",
                ) { isExpanded ->
                    if (isExpanded) {
                        Text(
                            "DETAILS",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                            color = LogScopedColors.Muted,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Text(
                            buildAnnotatedString {
                                append(summary)
                                Regex("\\d+ err").find(summary)?.let {
                                    addStyle(SpanStyle(color = LogScopedColors.Danger), it.range.first, it.range.last + 1)
                                }
                                Regex("\\d+ warn").find(summary)?.let {
                                    addStyle(SpanStyle(color = LogScopedColors.Warning), it.range.first, it.range.last + 1)
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = LogScopedColors.Muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Icon(
                    Icons.Outlined.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = LogScopedColors.Faint,
                    modifier = Modifier
                        .size(24.dp)
                        .graphicsLayer { rotationZ = chevronRotation },
                )
            }
            // Expanded: glide-open divider + dotted detail rows + right-aligned rename.
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(DvnMotion.MS_MODAL, easing = DvnMotion.SilkyEasing)) +
                    fadeIn(tween(DvnMotion.MS_MODAL, easing = DvnMotion.SilkyEasing)),
                exit = shrinkVertically(tween(DvnMotion.MS_MODAL, easing = DvnMotion.SilkyEasing)) +
                    fadeOut(tween(DvnMotion.MS_MODAL, easing = DvnMotion.SilkyEasing)),
            ) {
                Column {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(LogScopedColors.Accent.copy(alpha = 0.20f)),
                    )
                    val isSnapshot = recording.reason == "snapshot"
                    if (isSnapshot) {
                        DvnDottedReceiptRow("Saved", formatRecordedWindow(recording.startedAt, null))
                    } else {
                        DvnDottedReceiptRow("Recorded", formatRecordedWindow(recording.startedAt, recording.endedAt))
                        recording.endedAt?.let {
                            DvnDottedReceiptRow("Duration", formatElapsed(recording.startedAt, it))
                        }
                    }
                    DvnDottedReceiptRow("Content", "${formatLineCount(recording.lineCount)} lines · ${formatByteSize(recording.byteCount)}")
                    if (recording.errorCount > 0) {
                        DvnDottedReceiptRow("Errors", "${recording.errorCount}", LogScopedColors.Danger)
                    }
                    if (recording.warningCount > 0) {
                        DvnDottedReceiptRow("Warnings", "${recording.warningCount}", LogScopedColors.Warning)
                    }
                    DvnDottedReceiptRow("Status", recordingReasonLabel(recording))
                    if (!filterIsDefault) {
                        DvnDottedReceiptRow("Filter", formatRecordingFilter(recording.filter))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onRename, contentPadding = PaddingValues(horizontal = 4.dp)) {
                            Text("Rename", style = MaterialTheme.typography.labelMedium, color = LogScopedColors.Muted)
                        }
                    }
                }
            }
            // Row 3: View left, Export center (when available), Delete right.
            Row(
                Modifier.fillMaxWidth().heightIn(min = 36.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val tightButtons = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                TextButton(onClick = onView, contentPadding = tightButtons) {
                    Icon(
                        Icons.Outlined.Visibility,
                        contentDescription = null,
                        tint = LogScopedColors.Accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("View", style = MaterialTheme.typography.labelMedium, color = LogScopedColors.Accent)
                }
                if (recording.state == RecordingState.SAVED || recording.state == RecordingState.PARTIAL) {
                    TextButton(onClick = onExport, contentPadding = tightButtons) {
                        Icon(
                            Icons.Outlined.Download,
                            contentDescription = null,
                            tint = LogScopedColors.Muted,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Export", style = MaterialTheme.typography.labelMedium, color = LogScopedColors.Muted)
                    }
                }
                TextButton(onClick = onDelete, contentPadding = tightButtons) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = null,
                        tint = LogScopedColors.Danger,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Delete", style = MaterialTheme.typography.labelMedium, color = LogScopedColors.Danger)
                }
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            label.uppercase(Locale.US),
            style = MaterialTheme.typography.labelSmall,
            color = LogScopedColors.Faint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
            ),
            color = LogScopedColors.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun KpiTile(label: String, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(LogScopedColors.Accent.copy(alpha = 0.06f))
            .border(1.dp, LogScopedColors.Border, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(
            label.uppercase(Locale.US),
            style = MaterialTheme.typography.labelSmall,
            color = LogScopedColors.Faint,
            maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        Row(content = content)
    }
}
