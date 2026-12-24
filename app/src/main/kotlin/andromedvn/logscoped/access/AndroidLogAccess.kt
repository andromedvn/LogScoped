package andromedvn.logscoped.access

import android.content.Context
import android.content.pm.PackageManager
import andromedvn.logscoped.logs.LogProcess
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess
import java.io.InputStream

internal fun hasShizukuPermission(
    isAvailable: () -> Boolean,
    checkPermission: () -> Int,
    grantedValue: Int,
): Boolean {
    if (!isAvailable()) return false
    return try {
        checkPermission() == grantedValue
    } catch (_: IllegalStateException) {
        false
    }
}

class AndroidShizukuAccess : ShizukuAccess {
    override fun isAvailable(): Boolean = Shizuku.pingBinder() && !Shizuku.isPreV11()
    override fun hasPermission(): Boolean = hasShizukuPermission(
        isAvailable = ::isAvailable,
        checkPermission = Shizuku::checkSelfPermission,
        grantedValue = PackageManager.PERMISSION_GRANTED,
    )
}

class ShizukuDirectProcessLauncher : PrivilegedProcessLauncher {
    override fun launch(command: List<String>): LogProcess {
        // Device-validated on API 13. This private API is deprecated and isolated
        // here so a future Shizuku migration has one compatibility boundary.
        val method = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java,
        )
        method.isAccessible = true
        val process = method.invoke(null, command.toTypedArray(), null, null) as ShizukuRemoteProcess
        return ShizukuRemoteLogProcess(process)
    }
}

private class ShizukuRemoteLogProcess(private val process: ShizukuRemoteProcess) : LogProcess {
    override val input: InputStream get() = process.inputStream
    override val error: InputStream get() = process.errorStream
    override fun destroy() = process.destroy()
}

fun Context.hasReadLogs(): Boolean =
    checkCallingOrSelfPermission("android.permission.READ_LOGS") == PackageManager.PERMISSION_GRANTED
