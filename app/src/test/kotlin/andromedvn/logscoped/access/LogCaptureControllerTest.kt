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
        override fun create(
            process: LogProcess,
            onEntry: (LogEntry) -> Unit,
            onError: (String) -> Unit,
            onComplete: () -> Unit,
        ): LogStreamHandle {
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
