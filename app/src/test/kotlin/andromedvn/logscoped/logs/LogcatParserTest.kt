package andromedvn.logscoped.logs

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class LogcatParserTest {
    private val parser = LogcatParser()

    @Test
    fun `parses the device-validated shell UID and epoch shape`() {
        val raw = "1796630921.567 shell 16564 16564 I LogScopedProbe: SVC_LS_1796630921186"
        val entry = assertNotNull(parser.parse(raw))

        assertEquals(1796630921L, entry.epochSeconds)
        assertEquals(567000000, entry.nanosecond)
        assertEquals(2000, entry.uid)
        assertEquals("shell", entry.rawUid)
        assertEquals(16564, entry.pid)
        assertEquals(16564, entry.tid)
        assertEquals(LogLevel.INFO, entry.level)
        assertEquals("LogScopedProbe", entry.tag)
        assertEquals("SVC_LS_1796630921186", entry.message)
        assertEquals(raw, entry.raw)
    }

    @Test
    fun `normalizes short fractions and preserves empty messages and colons`() {
        val entry = assertNotNull(parser.parse("1770000000.1 10241 1 2 W Tag: hello:world"))
        assertEquals(100000000, entry.nanosecond)
        assertEquals("hello:world", entry.message)
        assertEquals("", assertNotNull(parser.parse("1770000000.1 10241 1 2 I Tag: ")).message)
    }

    @Test
    fun `rejects malformed records instead of guessing`() {
        assertNull(parser.parse(""))
        assertNull(parser.parse("1770000000. 10241 1 1 I Tag: value"))
        assertNull(parser.parse("1770000000.1234567890 10241 1 1 I Tag: value"))
        assertNull(parser.parse("1770000000.1 10241 1 1 Z Tag: value"))
        assertNull(parser.parse("1770000000.1 10241 1 1 I NoColon"))
    }
}
