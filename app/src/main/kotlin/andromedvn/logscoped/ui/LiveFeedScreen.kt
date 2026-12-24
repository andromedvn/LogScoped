package andromedvn.logscoped.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Dehaze
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import andromedvn.logscoped.access.AccessBackend
import andromedvn.logscoped.apps.AppIdentity
import andromedvn.logscoped.logs.AttributedLogEntry
import andromedvn.logscoped.logs.ClipboardCopyPolicy
import andromedvn.logscoped.logs.FeedBufferStats
import andromedvn.logscoped.logs.FeedViewState
import andromedvn.logscoped.logs.LiveLogRepository
import andromedvn.logscoped.logs.LogFilter
import andromedvn.logscoped.logs.LogLevel
import andromedvn.logscoped.recordings.RecordingController
import andromedvn.logscoped.recordings.RecordingInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LiveFeedScreen(
    app: AppIdentity?,
    repository: LiveLogRepository,
    recordingController: RecordingController,
    backend: AccessBackend,
    bufferSizeLimit: Int,
    maxRecordingMiB: Int,
    showPidTid: Boolean,
    pausedForLowBattery: Boolean,
    onSaveLogs: (String, List<AttributedLogEntry>, LogFilter) -> Unit,
    onStartRecording: (String, LogFilter, List<AttributedLogEntry>) -> Unit,
    onStopRecording: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val isLiveAll = app == null
    val targetKey = app?.packageName ?: LiveLogRepository.GLOBAL_KEY
    val screenTitle = app?.label ?: "Live logs"
    val maxCapBytes = maxRecordingMiB.toLong() * 1024L * 1024L
    val launchIntent = remember(targetKey) {
        if (isLiveAll) null else context.packageManager.getLaunchIntentForPackage(targetKey)
    }

    var filter by remember(targetKey) { mutableStateOf(repository.filterFor(targetKey)) }
    var displayed by remember(targetKey) { mutableStateOf(emptyList<AttributedLogEntry>()) }
    var viewState by remember(targetKey) { mutableStateOf(FeedViewState()) }
    var activeRecording by remember(targetKey) { mutableStateOf(recordingController.activeRecording(targetKey)) }
    var bufferStats by remember(targetKey) { mutableStateOf(FeedBufferStats(0, 0, 0L)) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var availableTags by remember(targetKey) { mutableStateOf(emptyList<String>()) }
    var showFilterModal by remember(targetKey) { mutableStateOf(false) }
    var pickedEntry by remember(targetKey) { mutableStateOf<AttributedLogEntry?>(null) }
    var clearedBackup by remember(targetKey) { mutableStateOf<List<AttributedLogEntry>?>(null) }
    var userScrolled by remember(targetKey) { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
    val detailTimeFormat = remember { SimpleDateFormat("HH:mm:ss.SSS", Locale.US) }
    val isKeyboardOpen = WindowInsets.ime.getBottom(density) > 0

    val atEnd by remember {
        derivedStateOf {
            val layout = listState.layoutInfo
            val lastVisible = layout.visibleItemsInfo.lastOrNull()
            lastVisible == null || lastVisible.index >= layout.totalItemsCount - 1
        }
    }

    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) userScrolled = true
        }
    }
    LaunchedEffect(atEnd, userScrolled) {
        if (userScrolled && !atEnd && displayed.isNotEmpty()) viewState = viewState.pause()
    }
    LaunchedEffect(clearedBackup) {
        if (clearedBackup != null) {
            delay(5_000)
            clearedBackup = null
        }
    }
    LaunchedEffect(targetKey, filter) {
        viewState = FeedViewState()
        displayed = emptyList()
        userScrolled = false
        repository.setFilter(targetKey, filter)
        while (true) {
            val data = withContext(Dispatchers.Default) {
                Triple(
                    repository.entriesFor(targetKey),
                    repository.tagsFor(targetKey),
                    repository.bufferStatsFor(targetKey),
                )
            }
            nowMillis = System.currentTimeMillis()
            activeRecording = recordingController.activeRecording(targetKey)
            availableTags = data.second
            bufferStats = data.third
            val monotonic = data.third.totalAccepted.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            viewState = viewState.onSnapshot(monotonic.toLong())
            if (!viewState.paused) displayed = data.first
            delay(400)
        }
    }
    LaunchedEffect(displayed.size, viewState.paused) {
        if (!viewState.paused && displayed.isNotEmpty()) listState.scrollToItem(displayed.lastIndex)
    }

    val hasData = displayed.isNotEmpty() || bufferStats.lineCount > 0
    val extraFilterCount = (if (filter.tag != null) 1 else 0) + (if (filter.caseSensitive) 1 else 0)

    Column(
        Modifier
            .fillMaxSize()
            .background(LogScopedColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackIconButton(onBack, "Back to Apps", modifier = Modifier.tutorialTarget("backBtn"))
            Text(
                if (isLiveAll) "LIVE LOGS" else "APP LOGS",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                color = LogScopedColors.Accent,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                enabled = hasData,
                onClick = {
                    val backup = repository.clearBuffer(targetKey)
                    if (backup.isNotEmpty()) {
                        clearedBackup = backup
                        displayed = emptyList()
                    }
                },
                modifier = Modifier.alpha(if (hasData) 1f else 0.38f),
            ) {
                Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(15.dp), tint = LogScopedColors.Muted)
                Spacer(Modifier.width(5.dp))
                Text("Clear", style = MaterialTheme.typography.labelSmall, color = LogScopedColors.Muted)
            }
        }

        FeedHeroCard(
            app = app,
            title = screenTitle,
            backend = backend,
            activeRecording = activeRecording,
            bufferStats = bufferStats,
            bufferSizeLimit = if (isLiveAll) maxOf(bufferSizeLimit, 5_000) else bufferSizeLimit,
            maxRecordingMiB = maxRecordingMiB,
            maxCapBytes = maxCapBytes,
            nowMillis = nowMillis,
            paused = viewState.paused,
            pausedForLowBattery = pausedForLowBattery,
            modifier = Modifier.tutorialTarget("statusCard"),
        )

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (displayed.isEmpty()) {
                val emptyFilter = filter == LogFilter()
                EmptyState(
                    icon = if (emptyFilter) Icons.Outlined.Inbox else Icons.Outlined.Search,
                    title = if (emptyFilter) "No logs yet." else "No matching logs.",
                    body = when {
                        !emptyFilter -> "Nothing in memory matches these filters."
                        isLiveAll -> "Android log output will appear here."
                        launchIntent != null -> "Android emits logs while $screenTitle runs. Open it, then return."
                        else -> "Waiting for $screenTitle output."
                    },
                    actionLabel = when {
                        !emptyFilter -> "Clear filters"
                        launchIntent != null -> "Open $screenTitle"
                        else -> null
                    },
                    onAction = when {
                        !emptyFilter -> { { filter = LogFilter() } }
                        launchIntent != null -> { { runCatching { context.startActivity(launchIntent) } } }
                        else -> null
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalFadingEdges(listState.canScrollBackward, listState.canScrollForward),
                    contentPadding = PaddingValues(bottom = 52.dp),
                ) {
                    itemsIndexed(displayed) { _, attributed ->
                        LogRow(
                            attributed = attributed,
                            showAppPrefix = isLiveAll,
                            showPidTid = showPidTid,
                            timeFormat = timeFormat,
                            onClick = { pickedEntry = attributed },
                        )
                    }
                }
            }

            if (viewState.paused && viewState.backlog > 0) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(LogScopedColors.Background)
                        .border(1.6.dp, LogScopedColors.Accent, RoundedCornerShape(50))
                        .clickable {
                            val snapshot = repository.entriesFor(targetKey)
                            val seq = repository.bufferStatsFor(targetKey).totalAccepted.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                            userScrolled = false
                            displayed = snapshot
                            viewState = viewState.resume(seq.toLong())
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Outlined.ArrowDownward, contentDescription = null, modifier = Modifier.size(13.dp), tint = LogScopedColors.Accent)
                    Text(
                        "${formatLineCount(viewState.backlog.toLong())} new · resume",
                        style = MaterialTheme.typography.labelSmall,
                        color = LogScopedColors.Accent,
                    )
                }
            }

            clearedBackup?.let { backup ->
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(LogScopedColors.Background)
                        .border(1.5.dp, LogScopedColors.Accent, RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Logs cleared", style = MaterialTheme.typography.labelSmall, color = LogScopedColors.Text)
                    Text(
                        "UNDO",
                        modifier = Modifier.clickable {
                            repository.restoreBuffer(targetKey, backup)
                            displayed = repository.entriesFor(targetKey)
                            clearedBackup = null
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = LogScopedColors.Accent,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = DvnDimens.Gutter, vertical = 8.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(LogScopedColors.Accent.copy(alpha = 0.03f))
                .border(1.dp, LogScopedColors.Accent.copy(alpha = 0.38f), RoundedCornerShape(18.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth().tutorialTarget("bottomConsole")) {
                val isAll = filter.minimumLevel == LogLevel.VERBOSE && filter.exactLevels.isEmpty()
                val isWarnPlus = filter.minimumLevel == LogLevel.WARNING && filter.exactLevels.isEmpty()
                val isErrOnly = filter.exactLevels == setOf(LogLevel.ERROR)
                val nextErrIndex = displayed.indexOfLast { it.entry.level.ordinal >= LogLevel.ERROR.ordinal }
                                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        CompactFilterChip("All", isAll, {
                            filter = filter.copy(minimumLevel = LogLevel.VERBOSE, exactLevels = emptySet())
                        })
                        CompactFilterChip("W+", isWarnPlus, {
                            filter = filter.copy(minimumLevel = LogLevel.WARNING, exactLevels = emptySet())
                        }, tone = LogScopedColors.Warning)
                        CompactFilterChip("Err", isErrOnly, {
                            filter = filter.copy(minimumLevel = LogLevel.VERBOSE, exactLevels = setOf(LogLevel.ERROR))
                        }, tone = LogScopedColors.Danger)
                        if (nextErrIndex >= 0) {
                            Box(
                                modifier = Modifier
                                    .size(width = 34.dp, height = 32.dp)
                                    .clip(RoundedCornerShape(50))
                                    .border(1.dp, LogScopedColors.Danger.copy(alpha = 0.45f), RoundedCornerShape(50))
                                    .clickable {
                                        viewState = viewState.pause()
                                        scope.launch { listState.animateScrollToItem(nextErrIndex) }
                                    }
                                    .semantics { contentDescription = "Jump to latest error" },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Outlined.ArrowDownward,
                                    contentDescription = null,
                                    tint = LogScopedColors.Danger,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    CompactFilterChip(
                        text = if (extraFilterCount > 0) "Filter ($extraFilterCount)" else "Filter",
                        active = extraFilterCount > 0,
                        onClick = { showFilterModal = true },
                        leadingIcon = Icons.Outlined.FilterList,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WarmSearchField(
                        value = filter.query,
                        onValueChange = { filter = filter.copy(query = it) },
                        placeholder = "Filter text",
                        modifier = Modifier.weight(1f),
                    )
                    val copyEnabled = displayed.isNotEmpty()
                    IconButton(
                        enabled = copyEnabled,
                        onClick = {
                            val payload = ClipboardCopyPolicy.packNewest(displayed.map { it.entry.raw })
                            val cm = context.getSystemService(ClipboardManager::class.java)
                            cm?.setPrimaryClip(ClipData.newPlainText("Log Scoped", payload.text))
                            val msg = if (payload.truncated) {
                                "Copied ${formatLineCount(payload.copiedLines.toLong())} of ${formatLineCount(payload.totalLines.toLong())} newest lines"
                            } else {
                                "Copied ${formatLineCount(payload.copiedLines.toLong())} lines"
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .alpha(if (copyEnabled) 1f else 0.38f)
                            .clip(CircleShape)
                            .border(1.dp, LogScopedColors.Border, CircleShape),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy visible lines", tint = LogScopedColors.Text, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        enabled = hasData,
                        onClick = {
                            if (viewState.paused) {
                                val snapshot = repository.entriesFor(targetKey)
                                val seq = repository.bufferStatsFor(targetKey).totalAccepted.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                                userScrolled = false
                                displayed = snapshot
                                viewState = viewState.resume(seq.toLong())
                            } else {
                                viewState = viewState.pause()
                            }
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .alpha(if (hasData) 1f else 0.38f)
                            .clip(CircleShape)
                            .border(1.dp, LogScopedColors.Border, CircleShape),
                    ) {
                        Icon(
                            if (viewState.paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                            contentDescription = if (viewState.paused) "Resume" else "Pause",
                            tint = LogScopedColors.Text,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            if (!isKeyboardOpen) {
                Row(
                    modifier = Modifier.fillMaxWidth().tutorialTarget("saveRecordRow"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WarmButton(
                        text = "Save logs",
                        onClick = { onSaveLogs(targetKey, displayed, filter) },
                        enabled = displayed.isNotEmpty(),
                        critical = true,
                        leadingIcon = Icons.Outlined.Download,
                        modifier = Modifier.weight(1.35f),
                    )
                    if (activeRecording == null) {
                        WarmOutlinedButton(
                            text = "Record",
                            onClick = { onStartRecording(targetKey, filter, displayed) },
                            leadingIcon = Icons.Outlined.FiberManualRecord,
                            tone = LogScopedColors.Accent,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        WarmButton(
                            text = "Stop",
                            onClick = { onStopRecording(targetKey) },
                            critical = true,
                            leadingIcon = Icons.Outlined.Stop,
                            tone = LogScopedColors.Danger,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    if (showFilterModal) {
        var tagQuery by remember(showFilterModal) { mutableStateOf("") }
        val filteredTags = remember(availableTags, tagQuery) {
            val needle = tagQuery.trim()
            if (needle.isEmpty()) availableTags
            else availableTags.filter { it.contains(needle, ignoreCase = true) }
        }
        val tagListState = rememberLazyListState()

        DvnOutlinedDialog(onDismissRequest = { showFilterModal = false }, title = "Filter logs") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("TAG", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp), color = LogScopedColors.Accent)
                Text(
                    if (filter.tag == null) "${availableTags.size} tags" else "Selected: ${filter.tag}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal, letterSpacing = 0.sp),
                    color = LogScopedColors.Faint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            WarmSearchField(
                value = tagQuery,
                onValueChange = { tagQuery = it },
                placeholder = "Search tags",
            )
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 216.dp)
                    .clip(RoundedCornerShape(DvnDimens.RadiusCard))
                    .border(1.dp, LogScopedColors.Border, RoundedCornerShape(DvnDimens.RadiusCard)),
            ) {
                LazyColumn(
                    state = tagListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalFadingEdges(tagListState.canScrollBackward, tagListState.canScrollForward),
                    contentPadding = PaddingValues(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (tagQuery.isBlank()) {
                        item(key = "__all_tags__") {
                            TagOptionRow(
                                label = "All tags",
                                selected = filter.tag == null,
                                onClick = { filter = filter.copy(tag = null) },
                            )
                        }
                    }
                    if (filteredTags.isEmpty()) {
                        item(key = "__empty_tags__") {
                            Text(
                                "No tags match.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = LogScopedColors.Faint,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                            )
                        }
                    } else {
                        items(filteredTags, key = { it }) { tag ->
                            TagOptionRow(
                                label = tag,
                                selected = filter.tag == tag,
                                onClick = { filter = filter.copy(tag = tag) },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            SettingsToggleItem(
                title = "Case sensitive",
                subtitle = "Match exact letter case in search.",
                checked = filter.caseSensitive,
                onCheckedChange = { filter = filter.copy(caseSensitive = it) },
            )
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { filter = LogFilter(); showFilterModal = false }) {
                    Text("Reset", color = LogScopedColors.Muted)
                }
                TextButton(onClick = { showFilterModal = false }) {
                    Text("Done", color = LogScopedColors.Accent, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    pickedEntry?.let { attributed ->
        val entry = attributed.entry
        val lvColor = levelColor(entry.level)
        val sortedPkgs = attributed.packages.sorted()
        val appLabel = when {
            sortedPkgs.isEmpty() -> entry.rawUid
            sortedPkgs.size == 1 -> sortedPkgs.first()
            else -> "${sortedPkgs.first()} +${sortedPkgs.size - 1}"
        }
        DvnOutlinedDialog(onDismissRequest = { pickedEntry = null }, title = entry.tag) {
            Text(
                "LOG DETAILS",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                color = LogScopedColors.Muted,
            )
            Spacer(Modifier.height(8.dp))
            DvnDottedReceiptRow("Time", detailTimeFormat.format(Date(entry.epochSeconds * 1_000L + entry.nanosecond / 1_000_000L)))
            DvnDottedReceiptRow("Level", levelName(entry.level), lvColor)
            DvnDottedReceiptRow("App", appLabel)
            DvnDottedReceiptRow("PID / TID", "${entry.pid} / ${entry.tid}")
            DvnDottedReceiptRow("UID", entry.rawUid)
            Spacer(Modifier.height(10.dp))
            SelectionContainer {
                EvidenceCard(entry.message)
            }
            Spacer(Modifier.height(14.dp))
            WarmButton(
                text = "Copy line",
                onClick = {
                    val cm = context.getSystemService(ClipboardManager::class.java)
                    cm?.setPrimaryClip(ClipData.newPlainText("Log line", entry.raw))
                    Toast.makeText(context, "Copied log line", Toast.LENGTH_SHORT).show()
                    pickedEntry = null
                },
                critical = true,
                leadingIcon = Icons.Outlined.ContentCopy,
            )
            Spacer(Modifier.height(8.dp))
            WarmOutlinedButton(
                text = "Filter tag · ${entry.tag}",
                onClick = {
                    filter = filter.copy(tag = entry.tag)
                    pickedEntry = null
                },
                tone = LogScopedColors.Accent,
            )
            TextButton(onClick = { pickedEntry = null }, modifier = Modifier.fillMaxWidth()) {
                Text("Close", style = MaterialTheme.typography.labelMedium, color = LogScopedColors.Muted)
            }
        }
    }
}

@Composable
private fun TagOptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) LogScopedColors.CardActiveFill else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                letterSpacing = 0.sp,
            ),
            color = if (selected) LogScopedColors.Accent else LogScopedColors.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (selected) {
            Icon(
                Icons.Outlined.Check,
                contentDescription = "Selected",
                tint = LogScopedColors.Accent,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun FeedHeroCard(
    app: AppIdentity?,
    title: String,
    backend: AccessBackend,
    activeRecording: RecordingInfo?,
    bufferStats: FeedBufferStats,
    bufferSizeLimit: Int,
    maxRecordingMiB: Int,
    maxCapBytes: Long,
    nowMillis: Long,
    paused: Boolean,
    pausedForLowBattery: Boolean,
    modifier: Modifier = Modifier,
) {
    val backendLabel = if (backend == AccessBackend.SHIZUKU) "Shizuku" else "ADB"
    val isRec = activeRecording != null
    val shape = RoundedCornerShape(DvnDimens.RadiusCard)
    val hasLogs = bufferStats.lineCount > 0
    val pillColor = when {
        isRec -> LogScopedColors.Danger
        pausedForLowBattery || paused -> LogScopedColors.Warning
        !hasLogs -> LogScopedColors.Info
        else -> LogScopedColors.Success
    }
    val pillText = when {
        isRec -> "Recording"
        pausedForLowBattery -> "Low battery"
        paused -> "Paused"
        !hasLogs -> "Waiting"
        else -> "Live"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = DvnDimens.Gutter, vertical = 4.dp)
            .clip(shape)
            .background(if (isRec) LogScopedColors.CardActiveFill else Color.Transparent)
            .border(if (isRec) 2.dp else 1.dp, if (isRec) LogScopedColors.Accent else LogScopedColors.Border, shape)
            .padding(DvnDimens.CardPad),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (app != null) {
                PackageIcon(app.packageName, app.label)
            } else {
                Box(
                    modifier = Modifier
                        .size(DvnDimens.IconWellSize)
                        .clip(RoundedCornerShape(DvnDimens.RadiusWell))
                        .background(LogScopedColors.Accent.copy(alpha = 0.15f))
                        .border(1.dp, LogScopedColors.Border, RoundedCornerShape(DvnDimens.RadiusWell)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Dehaze, contentDescription = null, tint = LogScopedColors.Accent, modifier = Modifier.size(24.dp))
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (app != null) "UID ${app.uid} · $backendLabel" else "All UIDs · $backendLabel",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 0.sp,
                    ),
                    color = LogScopedColors.Faint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            StatusPill(pillText, pillColor, pulseDot = isRec || (hasLogs && !paused && !pausedForLowBattery))
        }
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    if (isRec) "RECORDING · ${formatElapsed(activeRecording!!.startedAt, nowMillis)}" else "MEMORY",
                    style = MaterialTheme.typography.labelSmall,
                    color = LogScopedColors.Accent,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    if (isRec) "${formatByteSize(activeRecording!!.byteCount)} / $maxRecordingMiB MiB"
                    else "${formatLineCount(bufferStats.lineCount.toLong())} / ${formatLineCount(bufferSizeLimit.toLong())} lines",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                    color = LogScopedColors.Text,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            DvnHollowTube(
                progress = if (isRec) {
                    (activeRecording!!.byteCount.toFloat() / maxCapBytes.coerceAtLeast(1L).toFloat())
                } else {
                    (bufferStats.lineCount.toFloat() / bufferSizeLimit.coerceAtLeast(1).toFloat())
                },
            )
        }
    }
}

@Composable
private fun LogRow(
    attributed: AttributedLogEntry,
    showAppPrefix: Boolean,
    showPidTid: Boolean,
    timeFormat: SimpleDateFormat,
    onClick: () -> Unit,
) {
    val entry = attributed.entry
    val color = levelColor(entry.level)
    val appPrefix = if (showAppPrefix) {
        attributed.packages.sorted().firstOrNull()?.substringAfterLast('.') ?: entry.rawUid
    } else null
    // Avoid screaming SHARED on every UID 1000 Android system row.
    val showSharedBadge = attributed.shared && (entry.uid == null || entry.uid >= 10_000)

    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = DvnDimens.Gutter, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                timeFormat.format(Date(entry.epochSeconds * 1_000L)),
                modifier = Modifier.width(56.dp),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.sp),
                color = LogScopedColors.Faint,
                maxLines = 1,
                softWrap = false,
            )
            Box(
                modifier = Modifier
                    .size(17.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(color.copy(alpha = 0.10f))
                    .border(1.dp, color.copy(alpha = 0.70f), RoundedCornerShape(5.dp))
                    .semantics { contentDescription = levelName(entry.level) },
                contentAlignment = Alignment.Center,
            ) {
                Text(entry.level.letter, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, letterSpacing = 0.sp), color = color)
            }
            Column(Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (appPrefix != null) {
                        Text(
                            "[$appPrefix]",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Normal),
                            color = LogScopedColors.Faint,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Text(
                        entry.tag,
                        modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                        color = LogScopedColors.Accent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (showPidTid) {
                        Text(
                            "[${entry.pid}:${entry.tid}]",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Normal),
                            color = LogScopedColors.Faint,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    if (showSharedBadge) CompactBadge("Shared", LogScopedColors.Warning)
                    if (attributed.truncated) CompactBadge("Truncated", LogScopedColors.Warning)
                }
                Text(
                    entry.message,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal, lineHeight = 15.sp, letterSpacing = 0.sp),
                    color = LogScopedColors.Text,
                )
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = DvnDimens.Gutter),
            thickness = 0.5.dp,
            color = LogScopedColors.Accent.copy(alpha = 0.14f),
        )
    }
}

private fun levelColor(level: LogLevel): Color = when (level) {
    LogLevel.VERBOSE -> LogScopedColors.Faint
    LogLevel.DEBUG -> LogScopedColors.Success
    LogLevel.INFO -> LogScopedColors.Info
    LogLevel.WARNING -> LogScopedColors.Warning
    LogLevel.ERROR, LogLevel.FATAL, LogLevel.ASSERT -> LogScopedColors.Danger
}

private fun levelName(level: LogLevel): String = when (level) {
    LogLevel.VERBOSE -> "Verbose"
    LogLevel.DEBUG -> "Debug"
    LogLevel.INFO -> "Information"
    LogLevel.WARNING -> "Warning"
    LogLevel.ERROR -> "Error"
    LogLevel.FATAL -> "Fatal"
    LogLevel.ASSERT -> "Assertion"
}
