package andromedvn.logscoped.access

import andromedvn.logscoped.logs.LogProcess
import andromedvn.logscoped.logs.LogcatBuffer
import java.io.ByteArrayInputStream
import java.io.InputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AdbLogcatExecutorTest {
    private class StubProcess : LogProcess {
        override val input: InputStream = ByteArrayInputStream(byteArrayOf())
        override val error: InputStream = ByteArrayInputStream(byteArrayOf())
        override fun destroy() = Unit
    }

    private class FakeLauncher : AppProcessLauncher {
        val commands = mutableListOf<List<String>>()
        override fun launch(command: List<String>): LogProcess {
            commands += command
            return StubProcess()
        }
    }

    @Test
    fun `requires the actual READ_LOGS grant before starting an app process`() {
        val launcher = FakeLauncher()
        assertFailsWith<LogAccessException> {
            AdbLogcatExecutor({ false }, launcher).start()
        }
        assertEquals(0, launcher.commands.size)

        AdbLogcatExecutor({ true }, launcher).startAfter(100, 5)
        assertEquals(
            listOf("logcat", "-v", "uid", "-v", "epoch", "-T", "100.000000005", "-b", "main", "-b", "system", "-b", "crash"),
            launcher.commands[0],
        )
    }

    @Test
    fun `selected buffer whitelist reaches the argv`() {
        val launcher = FakeLauncher()
        AdbLogcatExecutor({ true }, launcher, buffers = { setOf(LogcatBuffer.EVENTS) }).start()
        assertEquals(
            listOf("logcat", "-v", "uid", "-v", "epoch", "-b", "events"),
            launcher.commands.single(),
        )
    }
}
