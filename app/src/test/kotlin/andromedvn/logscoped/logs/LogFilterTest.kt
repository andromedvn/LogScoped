package andromedvn.logscoped.logs

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LogFilterTest {
    private fun entry(tag: String, level: LogLevel = LogLevel.INFO): LogEntry =
        LogEntry(100, 0, 1000, "u", 10, 10, level, tag, "msg", "raw")

    @Test
    fun `hidden tags are excluded while other tags still match`() {
        val filter = LogFilter(hiddenTags = setOf("Sync", "Kernel"))
        assertFalse(filter.matches(entry("Sync")))
        assertFalse(filter.matches(entry("Kernel")))
        assertTrue(filter.matches(entry("Other")))
    }

    @Test
    fun `hidden tag comparison is case sensitive`() {
        val filter = LogFilter(hiddenTags = setOf("Sync"))
        assertTrue(filter.matches(entry("sync")))
        assertFalse(filter.matches(entry("Sync")))
    }

    @Test
    fun `empty hidden tags is a no-op`() {
        assertTrue(LogFilter(hiddenTags = emptySet()).matches(entry("Sync")))
        assertTrue(LogFilter().matches(entry("Anything")))
    }

    @Test
    fun `hidden tags combine with minimum level`() {
        val filter = LogFilter(minimumLevel = LogLevel.ERROR, hiddenTags = setOf("FatalTag"))
        assertFalse(filter.matches(entry("Normal", LogLevel.INFO)))
        assertFalse(filter.matches(entry("FatalTag", LogLevel.ERROR)))
        assertTrue(filter.matches(entry("Other", LogLevel.ERROR)))
    }
}
