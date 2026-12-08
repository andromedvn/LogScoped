package andromedvn.logscope.logs

import andromedvn.logscope.apps.PackageRegistry
import java.nio.charset.StandardCharsets

data class LogFilter(
    val minimumLevel: LogLevel = LogLevel.VERBOSE,
    val exactLevels: Set<LogLevel> = emptySet(),
    val tag: String? = null,
    val query: String = "",
    val caseSensitive: Boolean = false,
    val fromEpochSeconds: Long? = null,
    val untilEpochSeconds: Long? = null,
) {
    fun matches(entry: LogEntry): Boolean {
        if (entry.level.ordinal < minimumLevel.ordinal) return false
        if (exactLevels.isNotEmpty() && entry.level !in exactLevels) return false
        if (tag != null && entry.tag != tag) return false
        if (!entry.message.contains(query, ignoreCase = !caseSensitive)) return false
        if (fromEpochSeconds != null && entry.epochSeconds < fromEpochSeconds) return false
        if (untilEpochSeconds != null && entry.epochSeconds > untilEpochSeconds) return false
        return true
    }
}

data class AttributedLogEntry(
    val entry: LogEntry,
    val packages: Set<String>,
    val truncated: Boolean = false,
) {
    val shared: Boolean get() = packages.size > 1
}

class LiveLogRepository(
    private val registry: PackageRegistry,
    private val maxLinesPerApp: Int = 2_000,
    private val maxBytesPerApp: Int = 4 * 1024 * 1024,
    private val maxObservedApps: Int = 5,
) {
    init {
        require(maxLinesPerApp > 0 && maxBytesPerApp > 0 && maxObservedApps > 0)
    }

    private class BoundedFeed {
        val entries = ArrayDeque<AttributedLogEntry>()
        var bytes: Int = 0
            private set

        fun add(value: AttributedLogEntry, maxLines: Int, maxBytes: Int) {
            val capped = value.capToBytes(maxBytes)
            entries.addLast(capped)
            bytes += capped.entry.raw.toByteArray(StandardCharsets.UTF_8).size
            while (entries.size > maxLines || bytes > maxBytes) {
                val removed = entries.removeFirst()
                bytes -= removed.entry.raw.toByteArray(StandardCharsets.UTF_8).size
            }
        }
    }

    private val feeds = linkedMapOf<String, BoundedFeed>()
    private val filters = mutableMapOf<String, LogFilter>()

    @Synchronized
    fun observe(packageName: String) {
        if (packageName !in feeds) feeds[packageName] = BoundedFeed()
        touch(packageName)
        if (feeds.size > maxObservedApps) feeds.remove(feeds.keys.first())
    }

    @Synchronized
    fun setFilter(packageName: String, filter: LogFilter) {
        observe(packageName)
        filters[packageName] = filter
    }

    @Synchronized
    fun filterFor(packageName: String): LogFilter = filters[packageName] ?: LogFilter()

    @Synchronized
    fun accept(entry: LogEntry) {
        val packages = entry.uid?.let(registry::packagesForUid).orEmpty()
        if (packages.isEmpty()) return
        for (packageName in packages) {
            feeds[packageName]?.add(AttributedLogEntry(entry, packages), maxLinesPerApp, maxBytesPerApp)
        }
    }

    @Synchronized
    fun entriesFor(packageName: String): List<AttributedLogEntry> {
        observe(packageName)
        val filter = filters[packageName] ?: LogFilter()
        return feeds[packageName]?.entries?.filter { filter.matches(it.entry) }.orEmpty()
    }

    @Synchronized
    fun bufferedBytesFor(packageName: String): Int {
        observe(packageName)
        return feeds[packageName]?.bytes ?: 0
    }

    private fun touch(packageName: String) {
        val feed = feeds.remove(packageName) ?: return
        feeds[packageName] = feed
    }

    companion object {
        private const val TRUNCATION_MARKER = "[TRUNCATED]"

        private fun AttributedLogEntry.capToBytes(maxBytes: Int): AttributedLogEntry {
            val rawBytes = entry.raw.toByteArray(StandardCharsets.UTF_8).size
            val messageBytes = entry.message.toByteArray(StandardCharsets.UTF_8).size
            if (rawBytes <= maxBytes && messageBytes <= maxBytes) return this
            return copy(
                entry = entry.copy(
                    raw = utf8WithMarker(entry.raw, maxBytes),
                    message = utf8WithMarker(entry.message, maxBytes),
                ),
                truncated = true,
            )
        }

        private fun utf8WithMarker(value: String, maxBytes: Int): String {
            if (value.toByteArray(StandardCharsets.UTF_8).size <= maxBytes) return value
            val markerBytes = TRUNCATION_MARKER.toByteArray(StandardCharsets.UTF_8).size
            if (maxBytes <= markerBytes) return TRUNCATION_MARKER.take(maxBytes)
            return utf8Prefix(value, maxBytes - markerBytes) + TRUNCATION_MARKER
        }

        private fun utf8Prefix(value: String, maxBytes: Int): String {
            val output = StringBuilder()
            var bytes = 0
            for (codePoint in value.codePoints().toArray()) {
                val text = String(Character.toChars(codePoint))
                val size = text.toByteArray(StandardCharsets.UTF_8).size
                if (bytes + size > maxBytes) break
                output.append(text)
                bytes += size
            }
            return output.toString()
        }
    }
}
