package andromedvn.logscoped.ui

import andromedvn.logscoped.logs.AttributedLogEntry
import andromedvn.logscoped.logs.LogEntry
import andromedvn.logscoped.logs.LogLevel
import andromedvn.logscoped.utils.FilterPreset
import andromedvn.logscoped.utils.NoiseKind
import andromedvn.logscoped.utils.NoiseNotice
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FeedSupportTest {

    private fun entry(tag: String, message: String, level: LogLevel = LogLevel.INFO): AttributedLogEntry =
        AttributedLogEntry(
            entry = LogEntry(
                epochSeconds = 0,
                nanosecond = 0,
                uid = 0,
                rawUid = "-",
                pid = 100,
                tid = 200,
                level = level,
                tag = tag,
                message = message,
                raw = "",
            ),
            packages = emptySet(),
            truncated = false,
        )

    @Test
    fun `presetToLogFilter maps valid levels directly`() {
        val preset = FilterPreset(
            name = "errors",
            minimumLevel = "ERROR",
            exactLevels = listOf("WARNING", "FATAL"),
            tag = "Auth",
            hiddenTags = listOf("Debug"),
            query = "retry",
            caseSensitive = false,
        )
        val filter = presetToLogFilter(preset)
        assertEquals(LogLevel.ERROR, filter.minimumLevel)
        assertEquals(setOf(LogLevel.WARNING, LogLevel.FATAL), filter.exactLevels)
        assertEquals("Auth", filter.tag)
        assertEquals(setOf("Debug"), filter.hiddenTags)
        assertEquals("retry", filter.query)
        assertEquals(false, filter.caseSensitive)
    }

    @Test
    fun `presetToLogFilter falls back to VERBOSE on unknown minimum level`() {
        val preset = FilterPreset(
            name = "bad",
            minimumLevel = "BOGUS",
            exactLevels = emptyList(),
            tag = null,
            hiddenTags = emptyList(),
            query = "",
            caseSensitive = true,
        )
        val filter = presetToLogFilter(preset)
        assertEquals(LogLevel.VERBOSE, filter.minimumLevel)
        assertEquals(true, filter.caseSensitive)
    }

    @Test
    fun `presetToLogFilter ignores unknown exact levels`() {
        val preset = FilterPreset(
            name = "mixed",
            minimumLevel = "INFO",
            exactLevels = listOf("INFO", "NOT_A_LEVEL", "DEBUG"),
            tag = null,
            hiddenTags = emptyList(),
            query = "",
            caseSensitive = false,
        )
        val filter = presetToLogFilter(preset)
        assertEquals(setOf(LogLevel.INFO, LogLevel.DEBUG), filter.exactLevels)
    }

    @Test
    fun `nthMatchIndex finds 1-based matching entry index`() {
        val entries = listOf(
            entry("A", "hello world"),
            entry("B", "goodbye world"),
            entry("C", "hello again"),
        )
        assertEquals(0, nthMatchIndex(entries, "hello", caseSensitive = false, n = 1))
        assertEquals(2, nthMatchIndex(entries, "hello", caseSensitive = false, n = 2))
        assertNull(nthMatchIndex(entries, "hello", caseSensitive = false, n = 3))
    }

    @Test
    fun `nthMatchIndex respects case sensitivity`() {
        val entries = listOf(entry("A", "Hello World"))
        assertEquals(0, nthMatchIndex(entries, "hello", caseSensitive = false, n = 1))
        assertNull(nthMatchIndex(entries, "hello", caseSensitive = true, n = 1))
    }

    @Test
    fun `nthMatchIndex matches tag when message does not`() {
        val entries = listOf(entry("AuthStart", "login attempt"))
        assertEquals(0, nthMatchIndex(entries, "auth", caseSensitive = false, n = 1))
        assertNull(nthMatchIndex(entries, "zzz", caseSensitive = false, n = 1))
    }

    @Test
    fun `nthMatchIndex returns null for blank query`() {
        val entries = listOf(entry("A", "something"))
        assertNull(nthMatchIndex(entries, "", caseSensitive = false, n = 1))
        assertNull(nthMatchIndex(entries, "   ", caseSensitive = false, n = 1))
    }

    @Test
    fun `prioritizeNotice puts repeating error first`() {
        val repeating = NoiseNotice(tag = "Auth", count = 25, kind = NoiseKind.REPEATING_ERROR)
        val strict = NoiseNotice(tag = "StrictMode", count = 5, kind = NoiseKind.STRICT_MODE)
        assertEquals(repeating, prioritizeNotice(listOf(strict, repeating)))
    }

    @Test
    fun `prioritizeNotice falls back to any notice`() {
        val strict = NoiseNotice(tag = "StrictMode", count = 5, kind = NoiseKind.STRICT_MODE)
        assertEquals(strict, prioritizeNotice(listOf(strict)))
    }

    @Test
    fun `prioritizeNotice returns null for empty list`() {
        assertNull(prioritizeNotice(emptyList()))
    }

    @Test
    fun `prioritizeNotice does not crash on empty list`() {
        prioritizeNotice(emptyList()) // should not throw
    }

    @Test
    fun `buildFeedRows inserts PID dividers so lastIndex grows past displayed lastIndex`() {
        val app = andromedvn.logscoped.apps.AppIdentity("app.a", 10_001)
        val line = { pid: Int ->
            AttributedLogEntry(
                entry = LogEntry(0, 0, 10_001, "u0a10001", pid, pid, LogLevel.INFO, "T", "m", "raw"),
                packages = setOf("app.a"),
            )
        }
        val displayed = listOf(line(100), line(100), line(200), line(300))
        val rows = buildFeedRows(displayed, app)
        assertEquals(6, rows.size) // 4 lines + 2 dividers
        assertTrue(rows.lastIndex >= displayed.lastIndex)
        assertEquals(5, rows.lastIndex)
        assertEquals(displayed.lastIndex, rows.filterIsInstance<FeedRow.Line>().lastIndex)
        // Live logs (app == null) never inserts dividers.
        assertEquals(displayed.size, buildFeedRows(displayed, null).size)
    }
}
