package andromedvn.logscoped.logs

import andromedvn.logscoped.apps.PackageRegistry
import java.nio.charset.StandardCharsets

data class FeedBufferStats(
    val bytes: Int,
    val lineCount: Int,
    val totalAccepted: Long = lineCount.toLong(),
)
data class AttributedLogEntry(
    val entry: LogEntry,
    val packages: Set<String>,
    val truncated: Boolean = false,
) {
    val shared: Boolean get() = packages.size > 1
}

class LiveLogRepository(
    private val registry: PackageRegistry,
    maxLinesPerApp: Int = 2_000,
    private val maxBytesPerApp: Int = 4 * 1024 * 1024,
    private val maxObservedApps: Int = 5,
    private val autoBufferAllApps: Boolean = false,
    private val maxTotalBytes: Int = 16 * 1024 * 1024,
    private val isProtected: (String) -> Boolean = { false },
) {
    init {
        require(maxLinesPerApp > 0 && maxBytesPerApp > 0 && maxObservedApps > 0 && maxTotalBytes > 0)
    }

    private var perAppLineLimit: Int = maxLinesPerApp

    private class BoundedFeed {
        val entries = ArrayDeque<AttributedLogEntry>()
        var bytes: Int = 0
            private set
        var totalAccepted: Long = 0L
            private set

        fun add(value: AttributedLogEntry, maxLines: Int, maxBytes: Int) {
            val capped = value.capToBytes(maxBytes)
            entries.addLast(capped)
            totalAccepted++
            bytes += capped.entry.raw.toByteArray(StandardCharsets.UTF_8).size
            trim(maxLines, maxBytes)
        }

        fun trim(maxLines: Int, maxBytes: Int) {
            while (entries.size > maxLines || bytes > maxBytes) {
                if (entries.isEmpty()) break
                val removed = entries.removeFirst()
                bytes = (bytes - removed.entry.raw.toByteArray(StandardCharsets.UTF_8).size).coerceAtLeast(0)
            }
        }

        fun clear(): List<AttributedLogEntry> {
            val backup = entries.toList()
            entries.clear()
            bytes = 0
            return backup
        }

        fun restore(backup: List<AttributedLogEntry>, maxLines: Int, maxBytes: Int) {
            entries.clear()
            bytes = 0
            backup.forEach { entry ->
                val capped = entry.capToBytes(maxBytes)
                entries.addLast(capped)
                bytes += capped.entry.raw.toByteArray(StandardCharsets.UTF_8).size
            }
            trim(maxLines, maxBytes)
        }
    }

    private val globalFeed = BoundedFeed()
    private val feeds = linkedMapOf<String, BoundedFeed>()
    private val filters = mutableMapOf<String, LogFilter>()
    private var pinnedPackage: String? = null

    /** Keeps [packageName]'s feed exempt from both eviction loops until unpinned. */
    @Synchronized
    fun pin(packageName: String?) {
        pinnedPackage = packageName
    }

    /**
     * Clears the pin only when [packageName] is still the pinned package, so rapid
     * App A -> App B navigation (A's onDispose firing after B's pin) never clears B.
     */
    @Synchronized
    fun unpin(packageName: String) {
        if (pinnedPackage == packageName) pinnedPackage = null
    }

    private fun isEvictable(key: String): Boolean =
        key != pinnedPackage && !isProtected(key)

    @Synchronized
    fun setMaxLinesPerApp(limit: Int) {
        require(limit > 0)
        perAppLineLimit = limit
        val globalLimit = maxOf(limit, 5_000)
        globalFeed.trim(globalLimit, maxBytesPerApp)
        feeds.values.forEach { it.trim(limit, maxBytesPerApp) }
        enforceGlobalRamCap()
    }

    @Synchronized
    fun observe(packageName: String) {
        if (packageName == GLOBAL_KEY) return
        if (packageName !in feeds) feeds[packageName] = BoundedFeed()
        touch(packageName)
        evictOldestBeyondAppCap()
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
        globalFeed.add(
            AttributedLogEntry(entry, packages),
            maxLines = maxOf(perAppLineLimit, 5_000),
            maxBytes = maxBytesPerApp,
        )
        if (packages.isEmpty()) return
        for (packageName in packages) {
            val target = feeds[packageName] ?: if (autoBufferAllApps) {
                BoundedFeed().also {
                    feeds[packageName] = it
                    evictOldestBeyondAppCap()
                }
            } else {
                null
            }
            target?.add(AttributedLogEntry(entry, packages), perAppLineLimit, maxBytesPerApp)
        }
        if (autoBufferAllApps) enforceGlobalRamCap()
    }

    @Synchronized
    fun entriesFor(packageName: String): List<AttributedLogEntry> {
        val feed = if (packageName == GLOBAL_KEY) {
            globalFeed
        } else {
            observe(packageName)
            feeds[packageName]
        }
        val filter = filters[packageName] ?: LogFilter()
        return feed?.entries?.filter { filter.matches(it.entry) }.orEmpty()
    }

    @Synchronized
    fun tagsFor(packageName: String): List<String> {
        val feed = if (packageName == GLOBAL_KEY) {
            globalFeed
        } else {
            observe(packageName)
            feeds[packageName]
        }
        return feed?.entries?.map { it.entry.tag }?.distinct()?.sorted().orEmpty()
    }

    @Synchronized
    fun bufferStatsFor(packageName: String): FeedBufferStats {
        val feed = if (packageName == GLOBAL_KEY) {
            globalFeed
        } else {
            observe(packageName)
            feeds[packageName]
        }
        return FeedBufferStats(
            bytes = feed?.bytes ?: 0,
            lineCount = feed?.entries?.size ?: 0,
            totalAccepted = feed?.totalAccepted ?: 0L,
        )
    }

    @Synchronized
    fun bufferedBytesFor(packageName: String): Int = bufferStatsFor(packageName).bytes

    @Synchronized
    fun bufferedLineCounts(): Map<String, Int> =
        feeds.mapValues { (_, feed) -> feed.entries.size }.filterValues { it > 0 }

    @Synchronized
    fun observedAppCount(): Int = feeds.size

    @Synchronized
    fun clearBuffer(packageName: String): List<AttributedLogEntry> =
        if (packageName == GLOBAL_KEY) globalFeed.clear() else feeds[packageName]?.clear().orEmpty()

    @Synchronized
    fun restoreBuffer(packageName: String, backup: List<AttributedLogEntry>) {
        if (packageName == GLOBAL_KEY) {
            globalFeed.restore(backup, maxOf(perAppLineLimit, 5_000), maxBytesPerApp)
        } else {
            observe(packageName)
            feeds[packageName]?.restore(backup, perAppLineLimit, maxBytesPerApp)
        }
    }

    /** Drops the oldest evictable feed when over [maxObservedApps]; never drops pinned or protected feeds. */
    private fun evictOldestBeyondAppCap() {
        while (feeds.size > maxObservedApps) {
            val victim = feeds.keys.firstOrNull { isEvictable(it) } ?: return
            feeds.remove(victim)
        }
    }

    private fun enforceGlobalRamCap() {
        var total = globalFeed.bytes + feeds.values.sumOf { it.bytes }
        while (total > maxTotalBytes && feeds.size > 1) {
            val victim = feeds.keys.firstOrNull { isEvictable(it) } ?: return
            val removed = feeds.remove(victim) ?: break
            total -= removed.bytes
        }
    }

    private fun touch(packageName: String) {
        val feed = feeds.remove(packageName) ?: return
        feeds[packageName] = feed
    }

    companion object {
        const val GLOBAL_KEY = "*"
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
