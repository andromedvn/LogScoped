package andromedvn.logscoped.access

import andromedvn.logscoped.logs.LogProcess
import andromedvn.logscoped.logs.LogcatBuffer
import java.io.ByteArrayInputStream
import java.io.InputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ShizukuLogcatExecutorTest {
    private class StubProcess(text: String = "") : LogProcess {
        override val input: InputStream = ByteArrayInputStream(text.toByteArray())
        override val error: InputStream = ByteArrayInputStream(byteArrayOf())
        override fun destroy() = Unit
    }

    private class FakeAccess(var available: Boolean = true, var granted: Boolean = true) : ShizukuAccess {
        override fun isAvailable(): Boolean = available
        override fun hasPermission(): Boolean = granted
    }

    private class FakeLauncher(private val stdout: String = "") : PrivilegedProcessLauncher {
        val commands = mutableListOf<List<String>>()
        override fun launch(command: List<String>): LogProcess {
            commands += command
            return StubProcess(stdout)
        }
    }

    @Test
    fun `refuses unavailable or unauthorized access before launching`() {
        val unavailable = FakeLauncher()
        assertFailsWith<LogAccessException> {
            ShizukuLogcatExecutor(FakeAccess(available = false), unavailable).start()
        }
        assertFailsWith<LogAccessException> {
            ShizukuLogcatExecutor(FakeAccess(granted = false), unavailable).start()
        }
        assertEquals(0, unavailable.commands.size)
    }

    @Test
    fun `launches default full-buffer, exact-cursor, and buffer-info commands`() {
        val launcher = FakeLauncher("main: ring buffer is 4 MiB (1 MiB consumed)")
        val executor = ShizukuLogcatExecutor(FakeAccess(), launcher)
        executor.start()
        executor.startAfter(1796630921, 5670000)
        assertEquals("4 MiB", executor.readBufferInfo())
        assertEquals(
            listOf("logcat", "-v", "uid", "-v", "epoch", "-b", "main", "-b", "system", "-b", "crash"),
            launcher.commands[0],
        )
        assertEquals(
            listOf("logcat", "-v", "uid", "-v", "epoch", "-T", "1796630921.005670000", "-b", "main", "-b", "system", "-b", "crash"),
            launcher.commands[1],
        )
        assertEquals(listOf("logcat", "-g"), launcher.commands[2])
    }

    @Test
    fun `selected buffer whitelist reaches the argv for both start modes`() {
        val launcher = FakeLauncher()
        val executor = ShizukuLogcatExecutor(
            FakeAccess(),
            launcher,
            buffers = { setOf(LogcatBuffer.MAIN, LogcatBuffer.RADIO) },
        )
        executor.start()
        executor.startAfter(100, 5)
        assertEquals(
            listOf("logcat", "-v", "uid", "-v", "epoch", "-b", "main", "-b", "radio"),
            launcher.commands[0],
        )
        assertEquals(
            listOf("logcat", "-v", "uid", "-v", "epoch", "-T", "100.000000005", "-b", "main", "-b", "radio"),
            launcher.commands[1],
        )
    }
}
