package andromedvn.logscope.access

import andromedvn.logscope.logs.LogEntry
import andromedvn.logscope.logs.LogProcess
import andromedvn.logscope.logs.LogStreamDecoder
import andromedvn.logscope.logs.LogStreamHandle
import andromedvn.logscope.logs.LogcatParser
import andromedvn.logscope.logs.LogcatStream

interface LogStreamFactory {
    fun create(
        process: LogProcess,
        onEntry: (LogEntry) -> Unit,
        onError: (String) -> Unit,
        onComplete: () -> Unit,
    ): LogStreamHandle
}

object DefaultLogStreamFactory : LogStreamFactory {
    override fun create(
        process: LogProcess,
        onEntry: (LogEntry) -> Unit,
        onError: (String) -> Unit,
        onComplete: () -> Unit,
    ): LogStreamHandle = LogcatStream(
        process = process,
        decoder = LogStreamDecoder(LogcatParser()),
        onEntry = onEntry,
        onError = onError,
        onComplete = onComplete,
    )
}

enum class CaptureState { IDLE, STARTING, RUNNING, STOPPING, STOPPED, ERROR }

class LogCaptureController(
    private val executor: LogcatExecutor,
    private val streamFactory: LogStreamFactory,
    private val onState: (CaptureState) -> Unit,
) {
    private var state = CaptureState.IDLE
    private var stream: LogStreamHandle? = null

    @Synchronized
    fun start(onEntry: (LogEntry) -> Unit) {
        if (state == CaptureState.STARTING || state == CaptureState.RUNNING) return
        transition(CaptureState.STARTING)
        try {
            val process = executor.start()
            stream = streamFactory.create(
                process = process,
                onEntry = onEntry,
                onError = { transition(CaptureState.ERROR) },
                onComplete = {
                    if (state != CaptureState.STOPPING && state != CaptureState.STOPPED) {
                        transition(CaptureState.ERROR)
                    }
                },
            )
            stream?.start()
            if (state == CaptureState.STARTING) transition(CaptureState.RUNNING)
        } catch (_: Throwable) {
            transition(CaptureState.ERROR)
        }
    }

    @Synchronized
    fun stop() {
        if (state == CaptureState.IDLE || state == CaptureState.STOPPED) return
        transition(CaptureState.STOPPING)
        stream?.close()
        stream = null
        transition(CaptureState.STOPPED)
    }

    private fun transition(next: CaptureState) {
        state = next
        onState(next)
    }
}
