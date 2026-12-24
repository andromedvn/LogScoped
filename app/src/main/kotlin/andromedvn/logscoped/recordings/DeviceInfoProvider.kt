package andromedvn.logscoped.recordings

import android.content.Context
import android.os.Build
import andromedvn.logscoped.BuildConfig

class DeviceInfoProvider(private val context: Context) {
    fun summary(): String = buildString {
        appendLine("Manufacturer: ${Build.MANUFACTURER}")
        appendLine("Model: ${Build.MODEL}")
        appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        append("Log Scoped: ${BuildConfig.VERSION_NAME}")
    }
}
