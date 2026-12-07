package andromedvn.logscope.access

import andromedvn.logscope.logs.LogcatCommand
import andromedvn.logscope.logs.LogProcess
import java.io.InputStream

interface AppProcessLauncher {
    fun launch(command: List<String>): LogProcess
}

class AdbLogcatExecutor(
    private val hasReadLogs: () -> Boolean,
    private val launcher: AppProcessLauncher,
) : LogcatExecutor {
    override fun start(): LogProcess = launch(LogcatCommand.start())

    override fun startAfter(epochSeconds: Long, nanosecond: Int): LogProcess =
        launch(LogcatCommand.startAfter(epochSeconds, nanosecond))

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
