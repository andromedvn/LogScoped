package andromedvn.logscoped.logs

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class LogStreamDecoderTest {
    @Test
    fun `joins indented continuations and flushes the final record at EOF`() {
        val decoder = LogStreamDecoder(LogcatParser())
        val first = "1770000000.100 10241 10 20 E AndroidRuntime: FATAL EXCEPTION: main"
        val second = "1770000000.200 10241 11 21 I HAT: next"

        assertNull(decoder.accept(first))
        assertNull(decoder.accept("    at example.hat.AppDatabase.migrate(AppDatabase.kt:42)"))
        val completed = assertNotNull(decoder.accept(second))
        assertEquals("FATAL EXCEPTION: main\n    at example.hat.AppDatabase.migrate(AppDatabase.kt:42)", completed.message)
        assertEquals(2, completed.raw.lines().size)
        assertEquals("next", assertNotNull(decoder.flush()).message)
        assertNull(decoder.flush())
    }
}
