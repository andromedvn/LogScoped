package andromedvn.logscoped.access

import andromedvn.logscoped.logs.LogEntry
import andromedvn.logscoped.logs.LogProcess
import andromedvn.logscoped.logs.LogStreamDecoder
import andromedvn.logscoped.logs.LogStreamHandle
import andromedvn.logscoped.logs.LogcatParser
import andromedvn.logscoped.logs.LogcatStream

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
    private var lastSeenEpochSeconds = -1L
    private var lastSeenNanosecond = 0

    @Synchronized
    fun start(onEntry: (LogEntry) -> Unit) {
        if (state == CaptureState.STARTING || state == CaptureState.RUNNING) return
        transition(CaptureState.STARTING)
        try {
            // First start reads from now; retry reconnects resume right after the latest
            // timestamp already delivered so a binder restart cannot redump duplicates.
            // The cursor is the running MAX so slightly out-of-order lines across merged
            // buffers can never rewind it past still-queued output.
            val seen = lastSeenEpochSeconds
            val process = if (seen >= 0L) executor.startAfter(seen, lastSeenNanosecond) else executor.start()
            stream = streamFactory.create(
                process = process,
                onEntry = { entry ->
                    if (entry.epochSeconds > lastSeenEpochSeconds ||
                        (entry.epochSeconds == lastSeenEpochSeconds && entry.nanosecond > lastSeenNanosecond)
                    ) {
                        lastSeenEpochSeconds = entry.epochSeconds
                        lastSeenNanosecond = entry.nanosecond
                    }
                    onEntry(entry)
                },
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
