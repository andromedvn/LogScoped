package andromedvn.logscope.recordings

import android.content.Context
import android.os.Build

class DeviceInfoProvider(private val context: Context) {
    @Suppress("DEPRECATION")
    fun summary(): String {
        val app = context.packageManager.getPackageInfo(context.packageName, 0)
        return buildString {
            appendLine("Manufacturer: ${Build.MANUFACTURER}")
            appendLine("Model: ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            append("Log Scoped: ${app.versionName}")
        }
    }
}
