package andromedvn.logscoped.access

import andromedvn.logscoped.logs.LogcatBuffer
import andromedvn.logscoped.logs.LogcatCommand
import andromedvn.logscoped.logs.LogProcess

class LogAccessException(message: String) : IllegalStateException(message)

interface LogcatExecutor {
    fun start(): LogProcess
    fun startAfter(epochSeconds: Long, nanosecond: Int): LogProcess
    fun readBufferInfo(): String = "Unavailable"
}

interface PrivilegedProcessLauncher {
    fun launch(command: List<String>): LogProcess
}

interface ShizukuAccess {
    fun isAvailable(): Boolean
    fun hasPermission(): Boolean
}

class ShizukuLogcatExecutor(
    private val access: ShizukuAccess,
    private val launcher: PrivilegedProcessLauncher,
    private val buffers: () -> Set<LogcatBuffer> = { LogcatBuffer.DEFAULT_SET },
) : LogcatExecutor {
    override fun start(): LogProcess = launch(LogcatCommand.start(buffers()))

    override fun startAfter(epochSeconds: Long, nanosecond: Int): LogProcess =
        launch(LogcatCommand.startAfter(epochSeconds, nanosecond, buffers()))

    override fun readBufferInfo(): String = runCatching {
        if (!access.isAvailable() || !access.hasPermission()) return@runCatching "Unavailable"
        val process = launcher.launch(LogcatCommand.bufferInfo())
        try {
            val text = process.input.bufferedReader().use { it.readText() }
            LogcatCommand.parseBufferSizeSummary(text)
        } finally {
            process.destroy()
        }
    }.getOrDefault("Unavailable")

    private fun launch(command: List<String>): LogProcess {
        if (!access.isAvailable()) throw LogAccessException("Shizuku is not running")
        if (!access.hasPermission()) throw LogAccessException("Shizuku permission is required")
        return launcher.launch(command)
    }
}
