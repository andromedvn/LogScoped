package andromedvn.logscoped.logs

import kotlin.test.Test
import kotlin.test.assertEquals

class LogcatCommandTest {
    @Test
    fun `drains existing system buffer by default and formats exact cursor and buffer info commands`() {
        assertEquals(listOf("logcat", "-v", "uid", "-v", "epoch"), LogcatCommand.start())
        assertEquals(
            listOf("logcat", "-v", "uid", "-v", "epoch", "-T", "1796630921.005670000"),
            LogcatCommand.startAfter(epochSeconds = 1796630921, nanosecond = 5670000),
        )
        assertEquals(listOf("logcat", "-g"), LogcatCommand.bufferInfo())
        assertEquals(
            "256 KiB",
            LogcatCommand.parseBufferSizeSummary("main: ring buffer is 256 KiB (120 KiB consumed), max entry is 5120 B"),
        )
        assertEquals("Unavailable", LogcatCommand.parseBufferSizeSummary(""))
    }
}
