package andromedvn.logscoped.ui

import andromedvn.logscoped.apps.AppIdentity
import andromedvn.logscoped.logs.AttributedLogEntry
import andromedvn.logscoped.logs.LogFilter
import andromedvn.logscoped.logs.LogLevel
import andromedvn.logscoped.utils.FilterPreset
import andromedvn.logscoped.utils.NoiseKind
import andromedvn.logscoped.utils.NoiseNotice
import andromedvn.logscoped.utils.PidChangeTracker

/** A single renderable row in the live feed: a log line or a PID-change divider. */
internal sealed interface FeedRow {
    data class Line(val attributed: AttributedLogEntry) : FeedRow
    data class PidDivider(val text: String) : FeedRow
}

/**
 * Builds the renderable row list: one row per log line, plus a PID divider before a line whose
 * PID differs from the recent history of the same package (App feeds only). A fresh tracker per
 * call keeps recomposition pure, so keystrokes or resume cycles never spawn duplicate dividers.
 */
internal fun buildFeedRows(displayed: List<AttributedLogEntry>, app: AppIdentity?): List<FeedRow> {
    val tracker = PidChangeTracker()
    val rows = ArrayList<FeedRow>()
    for (attributed in displayed) {
        val entry = attributed.entry
        val pkg = attributed.packages.sorted().firstOrNull()
        if (app != null && pkg != null) {
            tracker.observe(pkg, entry.pid)?.let { rows.add(FeedRow.PidDivider(it)) }
        }
        rows.add(FeedRow.Line(attributed))
    }
    return rows
}

/** Stable identity of a notice used for session dismissal ("x" button). */
internal fun NoiseNotice.noticeKey(): String = "${kind.name}|$tag"

/** Converts a persisted [FilterPreset] into a [LogFilter], safely parsing level strings. */
fun presetToLogFilter(preset: FilterPreset): LogFilter {
    val minimumLevel = LogLevel.entries.firstOrNull { it.name == preset.minimumLevel } ?: LogLevel.VERBOSE
    val exactLevels = preset.exactLevels
        .filterIsInstance<String>()
        .mapNotNull { levelName ->
            LogLevel.entries.firstOrNull { it.name == levelName }
        }
        .toSet()
    return LogFilter(
        minimumLevel = minimumLevel,
        exactLevels = exactLevels,
        tag = preset.tag,
        hiddenTags = preset.hiddenTags.toSet(),
        query = preset.query,
        caseSensitive = preset.caseSensitive,
    )
}

/** Returns the index of the nth entry (1-based) whose message or tag matches [query]. */
fun nthMatchIndex(
    entries: List<AttributedLogEntry>,
    query: String,
    caseSensitive: Boolean,
    n: Int,
): Int? {
    if (query.isBlank() || n < 1) return null
    var count = 0
    for ((i, entry) in entries.withIndex()) {
        val msg = entry.entry.message
        val tag = entry.entry.tag
        val matches = if (caseSensitive) {
            msg.contains(query) || tag.contains(query)
        } else {
            msg.contains(query, ignoreCase = true) || tag.contains(query, ignoreCase = true)
        }
        if (matches) {
            count++
            if (count == n) return i
        }
    }
    return null
}

/** Prioritizes a repeating-error notice over a StrictMode notice; returns the first notice. */
fun prioritizeNotice(notices: List<NoiseNotice>): NoiseNotice? =
    notices.firstOrNull { it.kind == NoiseKind.REPEATING_ERROR } ?: notices.firstOrNull()
