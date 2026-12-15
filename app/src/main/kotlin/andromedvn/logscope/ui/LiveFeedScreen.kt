package andromedvn.logscope.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import andromedvn.logscope.access.AccessBackend
import andromedvn.logscope.apps.AppIdentity
import andromedvn.logscope.logs.AttributedLogEntry
import andromedvn.logscope.logs.FeedFilterPolicy
import andromedvn.logscope.logs.FeedViewState
import andromedvn.logscope.logs.LiveLogRepository
import andromedvn.logscope.logs.LogEntry
import andromedvn.logscope.logs.LogFilter
import andromedvn.logscope.logs.LogLevel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class TimeMode { LIVE, LAST_15_MIN, LAST_HOUR }

@Composable
fun LiveFeedScreen(
    app: AppIdentity,
    repository: LiveLogRepository,
    recordingController: andromedvn.logscope.recordings.RecordingController,
    timeMode: TimeMode,
    onTimeModeChange: (TimeMode) -> Unit,
    onStartRecording: (LogFilter) -> Unit,
    onStopRecording: () -> Unit,
    backend: AccessBackend,
    onBack: () -> Unit,
) {
    val packageName = app.packageName
    var filter by remember(packageName) { mutableStateOf(repository.filterFor(packageName)) }
    var displayed by remember(packageName) { mutableStateOf(emptyList<AttributedLogEntry>()) }
    var viewState by remember(packageName) { mutableStateOf(FeedViewState()) }
    var activeRecording by remember(packageName) { mutableStateOf(recordingController.activeRecording()) }
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    LaunchedEffect(packageName, filter) {
        viewState = FeedViewState()
        displayed = emptyList()
        repository.setFilter(packageName, filter)
        while (true) {
            activeRecording = recordingController.activeRecording()
            val snapshot = repository.entriesFor(packageName)
            viewState = viewState.onSnapshot(snapshot.size)
            if (!viewState.paused) displayed = snapshot
            delay(400)
        }
    }
    LaunchedEffect(displayed.size) {
        if (!viewState.paused && displayed.isNotEmpty()) listState.scrollToItem(displayed.lastIndex)
    }

    Column(Modifier.fillMaxSize().background(LogScopeColors.Background).navigationBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            BackIconButton(onBack, "Back to installed apps")
            PackageIcon(app.packageName, app.label)
            Column(Modifier.weight(1f)) {
                Text(app.label, style = MaterialTheme.typography.titleLarge)
                Text("UID ${app.uid} · ${app.packageName}", style = MaterialTheme.typography.labelMedium, color = LogScopeColors.Faint)
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(LogScopeColors.Surface)
                .border(1.dp, LogScopeColors.Border, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                StatusPill(
                    if (viewState.paused) "Paused" else "Live",
                    if (viewState.paused) LogScopeColors.Warning else LogScopeColors.Success,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { clipboard.setText(AnnotatedString(displayed.joinToString("\n") { it.entry.raw })) }) { Text("Copy") }
                    TextButton(onClick = {
                        if (viewState.paused) {
                            val snapshot = repository.entriesFor(packageName)
                            displayed = snapshot
                            viewState = viewState.resume(snapshot.size)
                        } else {
                            viewState = viewState.pause()
                        }
                    }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(if (viewState.paused) "Resume" else "Pause")
                    }
                }
            }
            Text(
                if (viewState.paused) "${viewState.backlog} new lines · capture continues" else "Capture active",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                if (backend == AccessBackend.SHIZUKU) "Shizuku · per-app log buffer" else "ADB session · log buffer",
                style = MaterialTheme.typography.labelMedium,
                color = LogScopeColors.Faint,
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            FilterPill(levelLabel(filter), true) {
                filter = when {
                    filter.exactLevels.isNotEmpty() -> filter.copy(minimumLevel = LogLevel.VERBOSE, exactLevels = emptySet())
                    filter.minimumLevel == LogLevel.VERBOSE -> filter.copy(minimumLevel = LogLevel.INFO)
                    filter.minimumLevel == LogLevel.INFO -> filter.copy(minimumLevel = LogLevel.WARNING)
                    else -> filter.copy(minimumLevel = LogLevel.VERBOSE, exactLevels = setOf(LogLevel.ERROR))
                }
            }
            FilterPill(if (filter.tag == null) "Tag · All" else "Tag · ${filter.tag}", filter.tag != null) {
                filter = FeedFilterPolicy.cycleTag(filter)
            }
            FilterPill(timeLabel(timeMode), timeMode != TimeMode.LIVE) {
                val newMode = when (timeMode) {
                    TimeMode.LIVE -> TimeMode.LAST_15_MIN
                    TimeMode.LAST_15_MIN -> TimeMode.LAST_HOUR
                    TimeMode.LAST_HOUR -> TimeMode.LIVE
                }
                onTimeModeChange(newMode)
                val now = System.currentTimeMillis() / 1_000
                filter = filter.copy(fromEpochSeconds = when (newMode) {
                    TimeMode.LIVE -> null
                    TimeMode.LAST_15_MIN -> now - 900
                    TimeMode.LAST_HOUR -> now - 3_600
                })
            }
            FilterPill(if (filter.caseSensitive) "Aa · exact" else "Aa · ignore", filter.caseSensitive) {
                filter = filter.copy(caseSensitive = !filter.caseSensitive)
            }
        }
        Box(Modifier.padding(horizontal = 12.dp)) {
            WarmSearchField(
                value = filter.query,
                onValueChange = { filter = filter.copy(query = it) },
                placeholder = "Filter this app's text",
            )
        }
        if (displayed.isEmpty()) {
            Column(Modifier.weight(1f).padding(28.dp), verticalArrangement = Arrangement.Center) {
                Text(if (filter == LogFilter()) "No logs yet" else "No matching logs", style = MaterialTheme.typography.headlineMedium)
                Text(
                    if (filter == LogFilter()) "Capture is active. New entries will appear here." else "Capture is active. Nothing in the current buffer matches these filters.",
                    color = LogScopeColors.Muted,
                    modifier = Modifier.padding(top = 9.dp, bottom = 18.dp),
                )
                if (filter != LogFilter()) WarmButton("Clear filters", {
                    filter = LogFilter()
                    onTimeModeChange(TimeMode.LIVE)
                })
            }
        } else {
            SelectionContainer {
                LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth()) {
                    itemsIndexed(displayed) { _, attributed ->
                        LogRow(attributed, timeFormat)
                    }
                }
            }
        }
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (activeRecording == null) {
                WarmButton("Start recording", { onStartRecording(filter) }, modifier = Modifier.weight(1f), leadingDot = true)
            } else {
                WarmOutlinedButton("Stop & save · ${activeRecording!!.byteCount / 1024} KiB", onStopRecording, modifier = Modifier.weight(1f), leadingIcon = Icons.Outlined.Download)
            }
        }
        Text(
            "Live lines stay in memory unless you record an incident.",
            modifier = Modifier.padding(12.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = LogScopeColors.Faint,
        )
    }

}

@Composable
private fun FilterPill(text: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .background(LogScopeColors.Surface)
            .border(1.dp, if (active) LogScopeColors.Accent else LogScopeColors.Accent.copy(alpha = 0.65f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = LogScopeColors.AccentStrong, maxLines = 1)
    }
}

@Composable
private fun LogRow(attributed: AttributedLogEntry, timeFormat: SimpleDateFormat) {
    val entry = attributed.entry
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                timeFormat.format(Date(entry.epochSeconds * 1_000)),
                modifier = Modifier.width(68.dp),
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                color = LogScopeColors.Faint,
                maxLines = 1,
            )
            Text(
                entry.level.letter,
                modifier = Modifier
                    .width(16.dp)
                    .semantics { contentDescription = levelName(entry.level) },
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = levelColor(entry.level),
                maxLines = 1,
            )
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(entry.tag, style = MaterialTheme.typography.labelMedium, color = LogScopeColors.Accent, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (attributed.shared) SmallBadge("Shared UID", LogScopeColors.Warning)
                    if (attributed.truncated) SmallBadge("Truncated", LogScopeColors.Warning)
                }
                Text(entry.message, style = MaterialTheme.typography.labelMedium, color = LogScopeColors.Text)
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 10.dp),
            thickness = 0.5.dp,
            color = LogScopeColors.Border.copy(alpha = 0.35f),
        )
    }
}

private fun levelLabel(filter: LogFilter): String = when {
    filter.exactLevels == setOf(LogLevel.ERROR) -> "Level · Error only"
    filter.minimumLevel == LogLevel.INFO -> "Level · Info+"
    filter.minimumLevel == LogLevel.WARNING -> "Level · Warning+"
    filter.minimumLevel == LogLevel.ERROR -> "Level · Error+"
    else -> "Level · All"
}

private fun timeLabel(mode: TimeMode): String = when (mode) {
    TimeMode.LIVE -> "Time · Live"
    TimeMode.LAST_15_MIN -> "Time · 15 min"
    TimeMode.LAST_HOUR -> "Time · 1 hour"
}

private fun levelColor(level: LogLevel): Color = when (level) {
    LogLevel.VERBOSE -> LogScopeColors.Faint
    LogLevel.DEBUG -> LogScopeColors.Success
    LogLevel.INFO -> LogScopeColors.Info
    LogLevel.WARNING -> LogScopeColors.Warning
    LogLevel.ERROR, LogLevel.FATAL, LogLevel.ASSERT -> LogScopeColors.Danger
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
