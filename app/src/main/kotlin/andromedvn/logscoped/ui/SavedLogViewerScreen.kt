package andromedvn.logscoped.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import andromedvn.logscoped.apps.AppIdentity
import andromedvn.logscoped.logs.ClipboardCopyPolicy
import andromedvn.logscoped.logs.LogEntry
import andromedvn.logscoped.logs.LogFilter
import andromedvn.logscoped.logs.LogLevel
import andromedvn.logscoped.recordings.RecordingInfo
import andromedvn.logscoped.utils.JsonFormatting
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Display cap so a 64 MiB recording can never blow the heap. */
internal const val VIEWER_MAX_DISPLAY_LINES = 50_000

/** Byte cap for the select-mode copy, mirroring the live feed's clipboard policy. */
internal const val VIEWER_COPY_CAP_BYTES = 180 * 1024

internal fun isBookmarkLine(message: String): Boolean = message.startsWith("# --- BOOKMARK")

/**
 * Builds the copy payload for a selected line range: newest-biased when the
 * joined text exceeds the clipboard cap, matching the live feed's policy.
 */
internal fun snippetForRange(lines: List<String>, startInclusive: Int, endInclusive: Int): ByteArray {
    if (lines.isEmpty()) return ByteArray(0)
    val from = startInclusive.coerceIn(0, lines.size - 1)
    val to = endInclusive.coerceIn(0, lines.size - 1)
    val lo = minOf(from, to)
    val hi = maxOf(from, to)
    val selected = lines.subList(lo, hi + 1)
    val payload = ClipboardCopyPolicy.packNewest(selected, VIEWER_COPY_CAP_BYTES)
    return payload.text.toByteArray(StandardCharsets.UTF_8)
}

/** Steps to the nth (1-based) line matching the query in message or tag. */
internal fun nthViewerMatchIndex(lines: List<LogEntry>, query: String, n: Int): Int? {
    if (query.isBlank() || n < 1) return null
    val needle = query.trim()
    var count = 0
    lines.forEachIndexed { index, entry ->
        if (entry.message.contains(needle, ignoreCase = true) || entry.tag.contains(needle, ignoreCase = true)) {
            count += 1
            if (count == n) return index
        }
    }
    return null
}

@Composable
fun SavedLogViewerScreen(
    recording: RecordingInfo,
    apps: List<AppIdentity>,
    softWrap: Boolean,
    onSoftWrapChange: (Boolean) -> Unit,
    compact: Boolean,
    onCompactChange: (Boolean) -> Unit,
    onRename: (String) -> Unit,
    onSaveSnippet: (ByteArray, String) -> Unit,
    onExport: (RecordingInfo, Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val timeFormat = remember { java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US) }
    val displayName = recording.displayName.ifBlank {
        recordingAppLabel(recording, apps)
    }
    var entries by remember(recording.id) { mutableStateOf(emptyList<LogEntry>()) }
    var totalLines by remember(recording.id) { mutableIntStateOf(0) }
    var loading by remember(recording.id) { mutableStateOf(true) }
    var selectMode by remember(recording.id) { mutableStateOf(false) }
    var selectStart by remember(recording.id) { mutableStateOf<Int?>(null) }
    var selectEnd by remember(recording.id) { mutableStateOf<Int?>(null) }
    var showFilterModal by remember(recording.id) { mutableStateOf(false) }
    var filter by remember(recording.id) { mutableStateOf(LogFilter()) }
    var showRenameDialog by remember(recording.id) { mutableStateOf(false) }
    var renameText by remember(recording.id) { mutableStateOf(displayName) }
    var detailEntry by remember(recording.id) { mutableStateOf<LogEntry?>(null) }
    var detailPretty by remember(recording.id) { mutableStateOf(false) }
    var matchCursor by remember(recording.id) { mutableIntStateOf(0) }

    LaunchedEffect(recording.id) {
        loading = true
        val (parsed, total) = withContext(Dispatchers.IO) { loadViewerLines(recording.path) }
        entries = parsed
        totalLines = total
        loading = false
    }

    fun toggleSelectLine(index: Int) {
        val start = selectStart
        if (start == null || (selectEnd != null)) {
            selectStart = index
            selectEnd = null
        } else {
            selectEnd = index
        }
    }

    Column(Modifier.fillMaxSize().background(LogScopedColors.Background).statusBarsPadding()) {
        // Header: back + kicker + display name + rename + export.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = DvnDimens.Gutter, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = LogScopedColors.Text)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "SAVED LOGS",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                    color = LogScopedColors.Accent,
                )
                Text(
                    displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = { showRenameDialog = true }) {
                Icon(Icons.Outlined.Edit, contentDescription = "Rename", tint = LogScopedColors.Muted)
            }
            IconButton(onClick = { onExport(recording, true) }) {
                Icon(Icons.Outlined.Download, contentDescription = "Export", tint = LogScopedColors.Accent)
            }
        }
        Text(
            buildString {
                append("${formatRecordedWindow(recording.startedAt, recording.endedAt)} · ${formatLineCount(recording.lineCount)} lines · ${formatByteSize(recording.byteCount)}")
            },
            style = MaterialTheme.typography.labelSmall,
            color = LogScopedColors.Faint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = DvnDimens.Gutter),
        )
        Spacer(Modifier.height(8.dp))

        // Mode row: pills, select toggle, filter chip.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = DvnDimens.Gutter)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val isAll = filter.minimumLevel == LogLevel.VERBOSE && filter.exactLevels.isEmpty()
            val isWarnPlus = filter.minimumLevel == LogLevel.WARNING && filter.exactLevels.isEmpty()
            val isErrOnly = filter.minimumLevel == LogLevel.VERBOSE && filter.exactLevels == setOf(LogLevel.ERROR)
            CompactFilterChip("All", isAll, { filter = LogFilter(hiddenTags = filter.hiddenTags) })
            CompactFilterChip("W+", isWarnPlus, { filter = LogFilter(minimumLevel = LogLevel.WARNING, hiddenTags = filter.hiddenTags) })
            CompactFilterChip("Err", isErrOnly, { filter = LogFilter(exactLevels = setOf(LogLevel.ERROR), hiddenTags = filter.hiddenTags) })
            CompactFilterChip(
                "Filter" + if (filter.tag != null || filter.query.isNotBlank()) " ·" else "",
                showFilterModal,
                { showFilterModal = true },
                leadingIcon = null,
            )
            CompactFilterChip(
                if (selectMode) "Selecting" else "Select",
                selectMode,
                {
                    selectMode = !selectMode
                    selectStart = null
                    selectEnd = null
                },
            )
            val bookmarks = entries.indices.filter { isBookmarkLine(entries[it].message) }
            if (bookmarks.isNotEmpty()) {
                CompactFilterChip("Jump to bookmark", false, {
                    val next = bookmarks.firstOrNull { it > (listState.firstVisibleItemIndex) } ?: bookmarks.first()
                    scope.launch { listState.animateScrollToItem(next) }
                })
            }
        }
        Spacer(Modifier.height(6.dp))

        if (loading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Loading file...", style = MaterialTheme.typography.labelMedium, color = LogScopedColors.Muted)
            }
        } else {
            val visible = entries.filter { filterMatches(it, filter) }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                Column {
                    if (totalLines > entries.size) {
                        Text(
                            "Showing last ${formatLineCount(entries.size.toLong())} of ${formatLineCount(totalLines.toLong())} lines.",
                            style = MaterialTheme.typography.labelSmall,
                            color = LogScopedColors.Muted,
                            modifier = Modifier.padding(horizontal = DvnDimens.Gutter, vertical = 2.dp),
                        )
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .verticalFadingEdges(listState.canScrollBackward, listState.canScrollForward),
                        contentPadding = PaddingValues(horizontal = DvnDimens.Gutter, vertical = 4.dp),
                    ) {
                        itemsIndexed(visible, key = { _, entry -> entry.epochSeconds.toString() + "-" + entry.nanosecond + "-" + entry.raw.hashCode() }) { index, entry ->
                            val originalIndex = if (filter == LogFilter()) index else entries.indexOf(entry)
                            val inRange = selectStart != null && selectEnd != null &&
                                originalIndex >= minOf(selectStart!!, selectEnd!!) &&
                                originalIndex <= maxOf(selectStart!!, selectEnd!!)
                            val isBookmark = isBookmarkLine(entry.message)
                            Row(Modifier.fillMaxWidth()) {
                                if (isBookmark || inRange) {
                                    Box(
                                        Modifier
                                            .width(3.dp)
                                            .height(28.dp)
                                            .background(LogScopedColors.Accent),
                                    )
                                }
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .then(
                                            if (selectMode || detailEntry != null) {
                                                Modifier.clickable {
                                                    if (selectMode) toggleSelectLine(originalIndex) else detailEntry = entry
                                                }
                                            } else {
                                                Modifier.clickable { detailEntry = entry }
                                            },
                                        ),
                                ) {
                                    LogRow(
                                        attributed = andromedvn.logscoped.logs.AttributedLogEntry(entry, setOf(recording.packageName)),
                                        showAppPrefix = false,
                                        showPidTid = false,
                                        timeFormat = timeFormat,
                                        softWrap = softWrap,
                                        compact = compact,
                                        highlight = isBookmark,
                                        highlightQuery = filter.query,
                                        caseSensitive = filter.caseSensitive,
                                        onClick = {
                                            if (selectMode) toggleSelectLine(originalIndex) else detailEntry = entry
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                // Select-mode bottom bar.
                if (selectMode && selectStart != null && selectEnd != null) {
                    val lo = minOf(selectStart!!, selectEnd!!)
                    val hi = maxOf(selectStart!!, selectEnd!!)
                    val count = hi - lo + 1
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(LogScopedColors.CardActiveFill)
                            .padding(horizontal = DvnDimens.Gutter, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "$count lines selected",
                            style = MaterialTheme.typography.labelMedium,
                            color = LogScopedColors.Text,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = {
                            val snippet = snippetForRange(visible.map { it.raw }, lo, hi)
                            val manager = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                            manager?.setPrimaryClip(
                                android.content.ClipData.newPlainText(
                                    "Log Scoped selection",
                                    String(snippet, StandardCharsets.UTF_8),
                                ),
                            )
                            android.widget.Toast.makeText(context, "Selection copied", android.widget.Toast.LENGTH_SHORT).show()
                        }) { Text("Copy", color = LogScopedColors.Accent) }
                        TextButton(onClick = {
                            val snippet = snippetForRange(visible.map { it.raw }, lo, hi)
                            onSaveSnippet(snippet, "$displayName snippet")
                            selectMode = false
                            selectStart = null
                            selectEnd = null
                        }) { Text("Save snippet", color = LogScopedColors.Accent) }
                    }
                }
            }
        }

        DvnFloatingDock(selected = "saved", onApps = {}, onIncidents = {}, onSaved = onBack)
    }

    if (showRenameDialog) {
        DvnOutlinedDialog(onDismissRequest = { showRenameDialog = false }, title = "Rename saved file") {
            androidx.compose.material3.OutlinedTextField(
                value = renameText,
                onValueChange = { renameText = it.take(80) },
                singleLine = true,
                label = { Text("Display name") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel", color = LogScopedColors.Muted) }
                TextButton(onClick = {
                    val next = renameText.trim()
                    if (next.isNotEmpty() && next != displayName) onRename(next)
                    showRenameDialog = false
                }) {
                    Text("Save", fontWeight = FontWeight.Bold, color = LogScopedColors.Accent)
                }
            }
        }
    }

    if (showFilterModal) {
        DvnOutlinedDialog(onDismissRequest = { showFilterModal = false }, title = "Filter logs") {
            var tagQuery by remember(showFilterModal) { mutableStateOf(filter.tag.orEmpty()) }
            androidx.compose.material3.OutlinedTextField(
                value = tagQuery,
                onValueChange = { tagQuery = it },
                singleLine = true,
                label = { Text("Tag") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            androidx.compose.material3.OutlinedTextField(
                value = filter.query,
                onValueChange = { filter = filter.copy(query = it) },
                singleLine = true,
                label = { Text("Search text") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CompactFilterChip("Case sensitive", filter.caseSensitive, { filter = filter.copy(caseSensitive = !filter.caseSensitive) })
                CompactFilterChip("Soft wrap", softWrap, { onSoftWrapChange(!softWrap) })
                CompactFilterChip("Compact view", compact, { onCompactChange(!compact) })
            }
            if (filter.hiddenTags.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("HIDDEN TAGS", style = MaterialTheme.typography.labelSmall, color = LogScopedColors.Faint)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    filter.hiddenTags.forEach { tag ->
                        CompactFilterChip("$tag ×", true, { filter = filter.copy(hiddenTags = filter.hiddenTags - tag) })
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = {
                    filter = LogFilter(hiddenTags = filter.hiddenTags)
                    showFilterModal = false
                }) { Text("Reset", color = LogScopedColors.Muted) }
                TextButton(onClick = {
                    filter = filter.copy(tag = tagQuery.trim().takeIf { it.isNotBlank() })
                    showFilterModal = false
                }) { Text("Apply", color = LogScopedColors.Accent, fontWeight = FontWeight.Bold) }
            }
        }
    }

    detailEntry?.let { entry ->
        DvnOutlinedDialog(onDismissRequest = { detailEntry = null }, title = "Log details") {
            val pretty = if (detailPretty) JsonFormatting.formatPrettyJson(entry.message) else null
            DvnDottedReceiptRow("Time", formatTimeOfDay(entry.epochSeconds * 1_000L + entry.nanosecond / 1_000_000L))
            DvnDottedReceiptRow("Level", levelName(entry.level))
            DvnDottedReceiptRow("PID / TID", "${entry.pid} / ${entry.tid}")
            DvnDottedReceiptRow("Tag", entry.tag)
            Spacer(Modifier.height(8.dp))
            if (pretty != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompactFilterChip("Raw", !detailPretty, { detailPretty = false })
                    CompactFilterChip("Formatted", detailPretty, { detailPretty = true })
                }
                Spacer(Modifier.height(6.dp))
            }
            Text(
                pretty ?: entry.message,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = LogScopedColors.Text,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .verticalScroll(rememberScrollState()),
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = {
                    val clip = ClipboardCopyPolicy.packNewest(listOf(entry.raw)).text
                    val manager = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                    manager?.setPrimaryClip(android.content.ClipData.newPlainText("Log Scoped line", clip))
                    android.widget.Toast.makeText(context, "Line copied", android.widget.Toast.LENGTH_SHORT).show()
                }) { Text("Copy line", color = LogScopedColors.Accent) }
                TextButton(onClick = {
                    filter = filter.copy(tag = entry.tag.takeIf { it.isNotBlank() })
                    detailEntry = null
                    showFilterModal = true
                }) { Text("Filter from this line", color = LogScopedColors.Muted) }
            }
        }
    }
}

private fun filterMatches(entry: LogEntry, filter: LogFilter): Boolean {
    if (entry.tag in filter.hiddenTags) return false
    if (filter.exactLevels.isNotEmpty() && entry.level !in filter.exactLevels) return false
    if (filter.exactLevels.isEmpty() && entry.level < filter.minimumLevel) return false
    if (filter.tag != null && entry.tag != filter.tag) return false
    if (filter.query.isNotBlank()) {
        val matches = if (filter.caseSensitive) {
            entry.message.contains(filter.query) || entry.tag.contains(filter.query)
        } else {
            entry.message.contains(filter.query, ignoreCase = true) || entry.tag.contains(filter.query, ignoreCase = true)
        }
        if (!matches) return false
    }
    return true
}

/** Streams the saved file into parsed entries, keeping the tail when it overflows. */
internal fun loadViewerLines(path: Path, maxLines: Int = VIEWER_MAX_DISPLAY_LINES): Pair<List<LogEntry>, Int> {
    val parser = andromedvn.logscoped.logs.LogcatParser()
    val parsed = ArrayList<LogEntry>(maxLines)
    var total = 0
    Files.newBufferedReader(path, StandardCharsets.UTF_8).use { reader ->
        val buffer = CharArray(1 shl 20)
        var leftover = StringBuilder()
        while (true) {
            val read = reader.read(buffer)
            if (read < 0) break
            leftover.append(buffer, 0, read)
            var newline = leftover.indexOf('\n')
            while (newline >= 0) {
                val line = leftover.substring(0, newline).trimEnd('\r')
                leftover.delete(0, newline + 1)
                total += 1
                parser.parse(line)?.let { entry ->
                    if (parsed.size == maxLines) parsed.removeAt(0)
                    parsed.add(entry)
                }
                newline = leftover.indexOf('\n')
            }
        }
        val tail = leftover.toString().trimEnd('\r')
        if (tail.isNotBlank()) {
            total += 1
            parser.parse(tail)?.let { entry ->
                if (parsed.size == maxLines) parsed.removeAt(0)
                parsed.add(entry)
            }
        }
    }
    return parsed to total
}
