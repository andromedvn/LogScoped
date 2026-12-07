package andromedvn.logscope.access

import andromedvn.logscope.logs.LogProcess
import java.io.ByteArrayInputStream
import java.io.InputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ShizukuLogcatExecutorTest {
    private class StubProcess : LogProcess {
        override val input: InputStream = ByteArrayInputStream(byteArrayOf())
        override val error: InputStream = ByteArrayInputStream(byteArrayOf())
        override fun destroy() = Unit
    }

    private class FakeAccess(var available: Boolean = true, var granted: Boolean = true) : ShizukuAccess {
        override fun isAvailable(): Boolean = available
        override fun hasPermission(): Boolean = granted
    }

    private class FakeLauncher : PrivilegedProcessLauncher {
        val commands = mutableListOf<List<String>>()
        override fun launch(command: List<String>): LogProcess {
            commands += command
            return StubProcess()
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
    fun `launches structured default and exact-cursor commands`() {
        val launcher = FakeLauncher()
        val executor = ShizukuLogcatExecutor(FakeAccess(), launcher)
        executor.start()
        executor.startAfter(1796630921, 5670000)
        assertEquals(listOf("logcat", "-v", "uid", "-v", "epoch", "-T", "1"), launcher.commands[0])
        assertEquals(listOf("logcat", "-v", "uid", "-v", "epoch", "-T", "1796630921.005670000"), launcher.commands[1])
    }
}
