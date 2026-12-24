package andromedvn.logscoped.logs

import andromedvn.logscoped.apps.AppIdentity
import andromedvn.logscoped.apps.PackageRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LiveLogRepositoryTest {
    private fun entry(uid: Int?, message: String, level: LogLevel = LogLevel.INFO, tag: String = "Tag", seconds: Long = 1770000000) =
        LogEntry(seconds, 0, uid, uid?.toString() ?: "unknown", 10, 10, level, tag, message, message)

    private fun repository(): LiveLogRepository {
        val registry = PackageRegistry().apply {
            replaceAll(listOf(
                AppIdentity("example.hat", 10241),
                AppIdentity("example.chrome", 10158),
                AppIdentity("example.shared.one", 10555),
                AppIdentity("example.shared.two", 10555),
            ))
        }
        return LiveLogRepository(registry)
    }

    @Test
    fun `isolates per-app feeds and exposes shared attribution on both feeds`() {
        val repository = repository()
        listOf("example.hat", "example.chrome", "example.shared.one", "example.shared.two").forEach(repository::observe)
        repository.accept(entry(10241, "hat"))
        repository.accept(entry(10158, "chrome"))
        repository.accept(entry(10555, "shared"))
        repository.accept(entry(19999, "unknown"))

        assertEquals(listOf("hat"), repository.entriesFor("example.hat").map { it.entry.message })
        assertEquals(listOf("chrome"), repository.entriesFor("example.chrome").map { it.entry.message })
        val sharedOne = repository.entriesFor("example.shared.one")
        val sharedTwo = repository.entriesFor("example.shared.two")
        assertEquals(listOf("shared"), sharedOne.map { it.entry.message })
        assertEquals(listOf("shared"), sharedTwo.map { it.entry.message })
        assertEquals(setOf("example.shared.one", "example.shared.two"), sharedOne.single().packages)
        assertTrue(sharedOne.single().shared)
        assertTrue(repository.entriesFor("example.hat").none { it.entry.message == "unknown" })
    }

    @Test
    fun `composes level tag text and time filters and retains them per app`() {
        val repository = repository()
        repository.observe("example.hat")
        repository.setFilter("example.hat", LogFilter(
            minimumLevel = LogLevel.WARNING,
            exactLevels = setOf(LogLevel.WARNING, LogLevel.ERROR),
            tag = "Sync",
            query = "migration",
            caseSensitive = false,
            fromEpochSeconds = 100,
            untilEpochSeconds = 200,
        ))
        repository.accept(entry(10241, "migration info", LogLevel.INFO, "Sync", 150))
        repository.accept(entry(10241, "migration old", LogLevel.WARNING, "Sync", 50))
        repository.accept(entry(10241, "migration other", LogLevel.WARNING, "Other", 150))
        repository.accept(entry(10241, "Migration failed", LogLevel.ERROR, "Sync", 150))
        repository.accept(entry(10241, "migration late", LogLevel.ERROR, "Sync", 250))
        repository.accept(entry(10241, "MIGRATION upper", LogLevel.WARNING, "Sync", 150))

        assertEquals(listOf("Migration failed", "MIGRATION upper"), repository.entriesFor("example.hat").map { it.entry.message })
        repository.setFilter("example.hat", LogFilter(query = "MIGRATION", caseSensitive = true))
        assertEquals(listOf("MIGRATION upper"), repository.entriesFor("example.hat").map { it.entry.message })
        assertEquals(listOf("MIGRATION upper"), repository.entriesFor("example.hat").map { it.entry.message })
    }

    @Test
    fun `bounds lines bytes and observed apps without retaining stale buffers`() {
        val registry = PackageRegistry().apply {
            replaceAll(listOf(
                AppIdentity("example.hat", 10241),
                AppIdentity("example.chrome", 10158),
                AppIdentity("example.shared.one", 10555),
            ))
        }
        val lines = LiveLogRepository(registry, maxLinesPerApp = 3, maxBytesPerApp = 1_000, maxObservedApps = 2)
        lines.observe("example.hat")
        repeat(4) { lines.accept(entry(10241, "line-$it")) }
        assertEquals(listOf("line-1", "line-2", "line-3"), lines.entriesFor("example.hat").map { it.entry.message })
        lines.accept(entry(10241, "x".repeat(2_000)))
        assertTrue(lines.bufferedBytesFor("example.hat") <= 1_000)
        assertTrue(lines.entriesFor("example.hat").last().truncated)
        lines.observe("example.chrome")
        lines.accept(entry(10158, "chrome"))
        lines.observe("example.shared.one")
        lines.accept(entry(10555, "shared"))
        assertEquals(listOf("shared"), lines.entriesFor("example.shared.one").map { it.entry.message })
        assertTrue(lines.entriesFor("example.hat").isEmpty())
    }

    @Test
    fun `filter can be restored when a feed screen is recreated`() {
        val repository = LiveLogRepository(PackageRegistry())
        val filter = LogFilter(minimumLevel = LogLevel.WARNING, tag = "Sync", query = "migration", caseSensitive = true)
        repository.setFilter("example.hat", filter)
        assertEquals(filter, repository.filterFor("example.hat"))
        assertEquals(LogFilter(), repository.filterFor("unseen.package"))
    }

    @Test
    fun `tag choices include the complete buffer while a tag filter is active`() {
        val repository = repository()
        repository.observe("example.hat")
        repository.accept(entry(10241, "sync line", tag = "Sync"))
        repository.accept(entry(10241, "runtime line", tag = "AndroidRuntime"))
        repository.accept(entry(10241, "other line", tag = "Other"))
        repository.setFilter("example.hat", LogFilter(tag = "Sync"))
        assertEquals(listOf("sync line"), repository.entriesFor("example.hat").map { it.entry.message })
        assertEquals(listOf("AndroidRuntime", "Other", "Sync"), repository.tagsFor("example.hat"))
    }

    @Test
    fun `buffer stats remain unfiltered when the visible feed is filtered`() {
        val repository = repository()
        repository.observe("example.hat")
        repository.accept(entry(10241, "first line", tag = "Sync"))
        repository.accept(entry(10241, "second line", tag = "Other"))
        repository.setFilter("example.hat", LogFilter(tag = "NoMatch"))
        val stats = repository.bufferStatsFor("example.hat")
        assertEquals(2, stats.lineCount)
        assertEquals(21, stats.bytes)
        assertEquals(0, repository.entriesFor("example.hat").size)
        assertEquals(stats.bytes, repository.bufferedBytesFor("example.hat"))
    }

    @Test
    fun `global stream captures unmapped UIDs and totalAccepted keeps incrementing after eviction`() {
        val registry = PackageRegistry().apply { replaceAll(listOf(AppIdentity("example.hat", 10241))) }
        val repo = LiveLogRepository(registry, maxLinesPerApp = 3, autoBufferAllApps = true)
        repeat(8) { repo.accept(entry(10241, "line-$it")) }
        repo.accept(entry(null, "system-line"))
        assertEquals(3, repo.bufferStatsFor("example.hat").lineCount)
        assertEquals(8L, repo.bufferStatsFor("example.hat").totalAccepted)
        assertEquals(9, repo.entriesFor(LiveLogRepository.GLOBAL_KEY).size)
        assertEquals(mapOf("example.hat" to 3), repo.bufferedLineCounts())
    }

    @Test
    fun `clearBuffer and restoreBuffer round-trip visible lines`() {
        val repository = repository()
        repository.observe("example.hat")
        repository.accept(entry(10241, "keep"))
        val backup = repository.clearBuffer("example.hat")
        assertEquals(0, repository.entriesFor("example.hat").size)
        repository.restoreBuffer("example.hat", backup)
        assertEquals(listOf("keep"), repository.entriesFor("example.hat").map { it.entry.message })
    }
}
