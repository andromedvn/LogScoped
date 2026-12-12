package andromedvn.logscope.ui

import android.content.Context
import androidx.core.content.edit

class AppSettingsStore(
    private val reader: (String, Boolean) -> Boolean,
    private val writer: (String, Boolean) -> Unit,
) {
    constructor(context: Context) : this(
        reader = { key, default ->
            context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE).getBoolean(key, default)
        },
        writer = { key, value ->
            context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE).edit(commit = true) {
                putBoolean(key, value)
            }
        },
    )

    fun includeDeviceInfo(): Boolean = reader(KEY_INCLUDE_DEVICE_INFO, false)

    fun setIncludeDeviceInfo(value: Boolean) = writer(KEY_INCLUDE_DEVICE_INFO, value)

    private companion object {
        const val PREFERENCES_NAME = "app_settings"
        const val KEY_INCLUDE_DEVICE_INFO = "include_device_info_in_zip_exports"
    }
}
