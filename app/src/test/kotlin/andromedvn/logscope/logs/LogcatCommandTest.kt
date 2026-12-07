package andromedvn.logscope.logs

import kotlin.test.Test
import kotlin.test.assertEquals

class LogcatCommandTest {
    @Test
    fun `starts at the current tail by default and formats an exact epoch cursor`() {
        assertEquals(
            listOf("logcat", "-v", "uid", "-v", "epoch", "-T", "1"),
            LogcatCommand.start(),
        )
        assertEquals(
            listOf("logcat", "-v", "uid", "-v", "epoch", "-T", "1796630921.005670000"),
            LogcatCommand.startAfter(epochSeconds = 1796630921, nanosecond = 5670000),
        )
    }
}
