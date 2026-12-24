package andromedvn.logscoped.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FormattersTest {
    @Test
    fun `formats recording and buffer sizes in compact units`() {
        assertEquals("0 B", formatByteSize(0))
        assertEquals("1,023 B", formatByteSize(1_023))
        assertEquals("1 KiB", formatByteSize(1_024))
        assertEquals("174 KiB", formatByteSize(178_176))
        assertEquals("1.0 MiB", formatByteSize(1_048_576))
        assertEquals("64.0 MiB", formatByteSize(64 * 1_048_576))
        assertFailsWith<IllegalArgumentException> { formatByteSize(-1) }
    }

    @Test
    fun `formats line counts with grouping`() {
        assertEquals("1,638", formatLineCount(1_638))
        assertEquals("0", formatLineCount(0))
        assertFailsWith<IllegalArgumentException> { formatLineCount(-1) }
    }

    @Test
    fun `formats elapsed recording duration cleanly`() {
        assertEquals("00:00", formatElapsed(1_000L, 1_000L))
        assertEquals("04:12", formatElapsed(0L, 252_000L))
        assertEquals("1:04:12", formatElapsed(0L, 3_852_000L))
    }
}
