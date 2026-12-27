package andromedvn.logscoped.access

import andromedvn.logscoped.logs.LogcatBuffer
import andromedvn.logscoped.logs.LogcatCommand
import andromedvn.logscoped.logs.LogProcess
import java.io.InputStream

interface AppProcessLauncher {
    fun launch(command: List<String>): LogProcess
}

class AdbLogcatExecutor(
    private val hasReadLogs: () -> Boolean,
    private val launcher: AppProcessLauncher,
    private val buffers: () -> Set<LogcatBuffer> = { LogcatBuffer.DEFAULT_SET },
) : LogcatExecutor {
    override fun start(): LogProcess = launch(LogcatCommand.start(buffers()))

    override fun startAfter(epochSeconds: Long, nanosecond: Int): LogProcess =
        launch(LogcatCommand.startAfter(epochSeconds, nanosecond, buffers()))

    override fun readBufferInfo(): String = runCatching {
        if (!hasReadLogs()) return@runCatching "Unavailable"
        val process = launcher.launch(LogcatCommand.bufferInfo())
        try {
            val text = process.input.bufferedReader().use { it.readText() }
            LogcatCommand.parseBufferSizeSummary(text)
        } finally {
            process.destroy()
        }
    }.getOrDefault("Unavailable")

    private fun launch(command: List<String>): LogProcess {
        if (!hasReadLogs()) throw LogAccessException("READ_LOGS has not been granted")
        return launcher.launch(command)
    }
}

class ProcessBuilderAppProcessLauncher : AppProcessLauncher {
    override fun launch(command: List<String>): LogProcess = JavaLogProcess(ProcessBuilder(command).start())
}

private class JavaLogProcess(private val process: Process) : LogProcess {
    override val input: InputStream get() = process.inputStream
    override val error: InputStream get() = process.errorStream
    override fun destroy() = process.destroy()
}
