package andromedvn.logscoped.access

import andromedvn.logscoped.logs.LogEntry
import andromedvn.logscoped.logs.LogProcess
import andromedvn.logscoped.logs.LogStreamHandle
import java.io.ByteArrayInputStream
import java.io.InputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LogCaptureControllerTest {
    private class StubProcess : LogProcess {
        override val input: InputStream = ByteArrayInputStream(byteArrayOf())
        override val error: InputStream = ByteArrayInputStream(byteArrayOf())
        override fun destroy() = Unit
    }

    private class FakeFactory(private val completeOnStart: Boolean = false) : LogStreamFactory {
        lateinit var stream: FakeStream
        var lastOnEntry: ((LogEntry) -> Unit)? = null
        override fun create(
            process: LogProcess,
            onEntry: (LogEntry) -> Unit,
            onError: (String) -> Unit,
            onComplete: () -> Unit,
        ): LogStreamHandle {
            lastOnEntry = onEntry
            stream = FakeStream(onError, onComplete, completeOnStart)
            return stream
        }
    }

    private class FakeStream(
        val onError: (String) -> Unit,
        val onComplete: () -> Unit,
        private val completeOnStart: Boolean,
    ) : LogStreamHandle {
        var started = false
        var closed = false
        override fun start() {
            started = true
            if (completeOnStart) onComplete()
        }
        override fun close() { closed = true }
    }

    @Test
    fun `starts stops and reports an unexpected stream failure`() {
        val states = mutableListOf<CaptureState>()
        val factory = FakeFactory()
        val controller = LogCaptureController(ShizukuLogcatExecutor(
            object : ShizukuAccess {
                override fun isAvailable() = true
                override fun hasPermission() = true
            },
            object : PrivilegedProcessLauncher {
                override fun launch(command: List<String>) = StubProcess()
            },
        ), factory) { states += it }

        controller.start {}
        assertEquals(listOf(CaptureState.STARTING, CaptureState.RUNNING), states)
        assertTrue(factory.stream.started)
        factory.stream.onError("binder died")
        assertEquals(CaptureState.ERROR, states.last())
        controller.stop()
        assertEquals(listOf(CaptureState.STOPPING, CaptureState.STOPPED), states.takeLast(2))
        assertTrue(factory.stream.closed)
        factory.stream.onComplete()
        assertEquals(CaptureState.STOPPED, states.last())
    }

    @Test
    fun `reports access failure without entering running state`() {
        val states = mutableListOf<CaptureState>()
        val controller = LogCaptureController(ShizukuLogcatExecutor(
            object : ShizukuAccess {
                override fun isAvailable() = false
                override fun hasPermission() = false
            },
            object : PrivilegedProcessLauncher {
                override fun launch(command: List<String>) = error("must not launch")
            },
        ), FakeFactory()) { states += it }

        controller.start {}
        assertEquals(listOf(CaptureState.STARTING, CaptureState.ERROR), states)
    }

    private class RecordingExecutor : LogcatExecutor {
        val calls = mutableListOf<String>()
        override fun start(): LogProcess {
            calls += "start"
            return StubProcess()
        }
        override fun startAfter(epochSeconds: Long, nanosecond: Int): LogProcess {
            calls += "startAfter($epochSeconds,$nanosecond)"
            return StubProcess()
        }
    }

    private fun entry(epochSeconds: Long, nanosecond: Int) = LogEntry(
        epochSeconds = epochSeconds,
        nanosecond = nanosecond,
        uid = null,
        rawUid = "-",
        pid = 1,
        tid = 1,
        level = andromedvn.logscoped.logs.LogLevel.INFO,
        tag = "Tag",
        message = "message",
        raw = "raw",
    )

    @Test
    fun `first start reads from now and retry reconnects resume after the last seen line`() {
        val executor = RecordingExecutor()
        val factory = FakeFactory()
        val controller = LogCaptureController(executor, factory) {}

        controller.start {}
        assertEquals(listOf("start"), executor.calls)

        factory.lastOnEntry?.invoke(entry(1_800_000_100L, 250))
        factory.lastOnEntry?.invoke(entry(1_800_000_105L, 900))
        controller.stop()
        controller.start {}
        assertEquals(listOf("start", "startAfter(1800000105,900)"), executor.calls)
    }

    @Test
    fun `out-of-order timestamps never rewind the reconnect cursor`() {
        val executor = RecordingExecutor()
        val factory = FakeFactory()
        val controller = LogCaptureController(executor, factory) {}

        controller.start {}
        // Merged buffers interleave: a late main-buffer line trails a crash-buffer line.
        factory.lastOnEntry?.invoke(entry(1_800_000_105L, 900))
        factory.lastOnEntry?.invoke(entry(1_800_000_104L, 500))
        factory.lastOnEntry?.invoke(entry(1_800_000_105L, 100))
        controller.stop()
        controller.start {}
        assertEquals(listOf("start", "startAfter(1800000105,900)"), executor.calls)
    }

    @Test
    fun `epoch zero advances the cursor and startAfter accepts it cleanly`() {
        val executor = RecordingExecutor()
        val factory = FakeFactory()
        val controller = LogCaptureController(executor, factory) {}

        controller.start {}
        factory.lastOnEntry?.invoke(entry(0L, 0))
        controller.stop()
        controller.start {}
        assertEquals(listOf("start", "startAfter(0,0)"), executor.calls)
    }

    @Test
    fun `does not overwrite an immediate EOF error with running state`() {
        val states = mutableListOf<CaptureState>()
        val controller = LogCaptureController(ShizukuLogcatExecutor(
            object : ShizukuAccess {
                override fun isAvailable() = true
                override fun hasPermission() = true
            },
            object : PrivilegedProcessLauncher {
                override fun launch(command: List<String>) = StubProcess()
            },
        ), FakeFactory(completeOnStart = true)) { states += it }

        controller.start {}
        assertEquals(CaptureState.ERROR, states.last())
        assertTrue(CaptureState.RUNNING !in states)
    }
}
