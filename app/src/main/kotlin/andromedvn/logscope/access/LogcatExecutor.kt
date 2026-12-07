package andromedvn.logscope.access

import andromedvn.logscope.logs.LogcatCommand
import andromedvn.logscope.logs.LogProcess

class LogAccessException(message: String) : IllegalStateException(message)

interface LogcatExecutor {
    fun start(): LogProcess
    fun startAfter(epochSeconds: Long, nanosecond: Int): LogProcess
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
) : LogcatExecutor {
    override fun start(): LogProcess = launch(LogcatCommand.start())

    override fun startAfter(epochSeconds: Long, nanosecond: Int): LogProcess =
        launch(LogcatCommand.startAfter(epochSeconds, nanosecond))

    private fun launch(command: List<String>): LogProcess {
        if (!access.isAvailable()) throw LogAccessException("Shizuku is not running")
        if (!access.hasPermission()) throw LogAccessException("Shizuku permission is required")
        return launcher.launch(command)
    }
}
