package andromedvn.logscoped.logs

import java.io.InputStream
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

interface LogStreamHandle {
    fun start()
    fun close()
}

interface LogProcess {
    val input: InputStream
    val error: InputStream
    fun destroy()
}

class LogcatStream(
    private val process: LogProcess,
    private val decoder: LogStreamDecoder = LogStreamDecoder(LogcatParser()),
    private val onEntry: (LogEntry) -> Unit,
    private val onError: (String) -> Unit,
    private val onComplete: () -> Unit,
) : LogStreamHandle {
    private val workers = Executors.newFixedThreadPool(2)
    private val started = AtomicBoolean()
    private val closed = AtomicBoolean()
    private val completed = AtomicBoolean()

    override fun start() {
        check(started.compareAndSet(false, true)) { "Stream can only be started once" }
        val stderr = workers.submit<java.io.IOException?> {
            try {
                drainErrors()
                null
            } catch (error: java.io.IOException) {
                error
            }
        }
        workers.execute {
            try {
                process.input.bufferedReader().use { reader ->
                    while (!closed.get()) {
                        val raw = reader.readLine() ?: break
                        if (raw.length > MAX_RAW_LINE) {
                            decoder.accept(raw.take(MAX_RAW_LINE))
                        } else {
                            decoder.accept(raw)
                        }?.let(onEntry)
                    }
                }
                decoder.flush()?.let(onEntry)
                val failure = stderr.get(2, TimeUnit.SECONDS)
                if (failure != null) onError(failure.message ?: failure::class.java.simpleName)
            } catch (error: Throwable) {
                if (!closed.get()) onError(error.message ?: error::class.java.simpleName)
            } finally {
                if (completed.compareAndSet(false, true)) onComplete()
            }
        }
    }

    private fun drainErrors() {
        process.error.bufferedReader().use { reader ->
            val content = StringBuilder()
            while (!closed.get()) {
                val line = reader.readLine() ?: break
                if (content.length < MAX_STDERR) content.appendLine(line.take(MAX_RAW_LINE))
            }
            if (content.isNotBlank()) onError(content.toString().trimEnd())
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        process.destroy()
        workers.shutdownNow()
    }

    companion object {
        private const val MAX_RAW_LINE = 16 * 1024
        private const val MAX_STDERR = 16 * 1024
    }
}
