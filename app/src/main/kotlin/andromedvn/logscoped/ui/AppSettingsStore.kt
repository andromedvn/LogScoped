package andromedvn.logscoped.ui

import android.content.Context
import andromedvn.logscoped.access.AccessBackend
import androidx.core.content.edit

class AppSettingsStore(
    private val reader: (String, Boolean) -> Boolean,
    private val writer: (String, Boolean) -> Unit,
    private val stringReader: (String, String) -> String = { _, default -> default },
    private val stringWriter: (String, String) -> Unit = { _, _ -> },
    private val intReader: (String, Int) -> Int = { _, default -> default },
    private val intWriter: (String, Int) -> Unit = { _, _ -> },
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
        stringReader = { key, default ->
            context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE).getString(key, default) ?: default
        },
        stringWriter = { key, value ->
            context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE).edit(commit = true) {
                putString(key, value)
            }
        },
        intReader = { key, default ->
            context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE).getInt(key, default)
        },
        intWriter = { key, value ->
            context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE).edit(commit = true) {
                putInt(key, value)
            }
        },
    )

    fun includeDeviceInfo(): Boolean = reader(KEY_INCLUDE_DEVICE_INFO, false)
    fun setIncludeDeviceInfo(value: Boolean) = writer(KEY_INCLUDE_DEVICE_INFO, value)

    fun accentId(): String = stringReader(KEY_ACCENT_ID, DEFAULT_SEED_HEX)
    fun setAccentId(value: String) = stringWriter(KEY_ACCENT_ID, value)

    fun seedHex(): String {
        val raw = stringReader(KEY_SEED_HEX, DEFAULT_SEED_HEX)
        return parseHexColor(raw)?.let(::formatHexColor) ?: DEFAULT_SEED_HEX
    }

    fun setSeedHex(value: String) {
        val normalized = parseHexColor(value)?.let(::formatHexColor) ?: return
        stringWriter(KEY_SEED_HEX, normalized)
    }

    fun themeMode(): String = stringReader(KEY_THEME_MODE, MODE_STATIC)
    fun setThemeMode(value: String) {
        if (value == MODE_STATIC || value == MODE_DYNAMIC) stringWriter(KEY_THEME_MODE, value)
    }

    fun backgroundMode(): String = stringReader(KEY_BACKGROUND_MODE, BG_ALWAYS_ON)
    fun setBackgroundMode(value: String) {
        if (value == BG_ALWAYS_ON || value == BG_WHILE_OPEN) stringWriter(KEY_BACKGROUND_MODE, value)
    }

    fun accessBackend(): String = stringReader(KEY_ACCESS_BACKEND, AccessBackend.SHIZUKU.preference)

    fun setAccessBackend(value: String) {
        if (value == AccessBackend.SHIZUKU.preference || value == AccessBackend.ADB.preference) {
            stringWriter(KEY_ACCESS_BACKEND, value)
        }
    }

    fun pauseOnLowBattery(): Boolean = reader(KEY_PAUSE_LOW_BATTERY, true)
    fun setPauseOnLowBattery(value: Boolean) = writer(KEY_PAUSE_LOW_BATTERY, value)

    fun bufferSize(): Int {
        val raw = intReader(KEY_BUFFER_SIZE, 2_000)
        return if (raw in BUFFER_SIZE_OPTIONS) raw else 2_000
    }

    fun setBufferSize(value: Int) {
        if (value in BUFFER_SIZE_OPTIONS) intWriter(KEY_BUFFER_SIZE, value)
    }

    fun maxRecordingMiB(): Int {
        val raw = intReader(KEY_MAX_RECORDING_MIB, 64)
        return if (raw in RECORDING_CAP_OPTIONS_MIB) raw else 64
    }

    fun setMaxRecordingMiB(value: Int) {
        if (value in RECORDING_CAP_OPTIONS_MIB) intWriter(KEY_MAX_RECORDING_MIB, value)
    }

    fun crashNotifications(): Boolean = reader(KEY_CRASH_NOTIFICATIONS, true)
    fun setCrashNotifications(value: Boolean) = writer(KEY_CRASH_NOTIFICATIONS, value)

    fun hasSeenOnboarding(): Boolean = reader(KEY_SEEN_ONBOARDING, false)
    fun setHasSeenOnboarding(value: Boolean) = writer(KEY_SEEN_ONBOARDING, value)

    fun hasSeenTour(): Boolean = reader(KEY_SEEN_TOUR, false)
    fun setHasSeenTour(value: Boolean) = writer(KEY_SEEN_TOUR, value)

    fun showPidTid(): Boolean = reader(KEY_SHOW_PID_TID, false)
    fun setShowPidTid(value: Boolean) = writer(KEY_SHOW_PID_TID, value)

    fun verboseDiagnostics(): Boolean = reader(KEY_VERBOSE_DIAGNOSTICS, false)
    fun setVerboseDiagnostics(value: Boolean) = writer(KEY_VERBOSE_DIAGNOSTICS, value)

    companion object {
        const val PREFERENCES_NAME = "app_settings"
        const val MODE_STATIC = "static"
        const val MODE_DYNAMIC = "dynamic"
        const val BG_ALWAYS_ON = "always_on"
        const val BG_WHILE_OPEN = "while_open"
        const val DEFAULT_SEED_HEX = "#FF8000"
        val BUFFER_SIZE_OPTIONS = listOf(1_000, 2_000, 5_000)
        val RECORDING_CAP_OPTIONS_MIB = listOf(32, 64, 128, 256)

        private const val KEY_INCLUDE_DEVICE_INFO = "include_device_info_in_zip_exports"
        private const val KEY_ACCENT_ID = "accent_id"
        private const val KEY_SEED_HEX = "seed_hex"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_BACKGROUND_MODE = "background_mode"
        private const val KEY_ACCESS_BACKEND = "access_backend"
        private const val KEY_PAUSE_LOW_BATTERY = "pause_on_low_battery"
        private const val KEY_BUFFER_SIZE = "buffer_size_lines"
        private const val KEY_MAX_RECORDING_MIB = "max_recording_mib"
        private const val KEY_CRASH_NOTIFICATIONS = "crash_notifications"
        private const val KEY_SEEN_ONBOARDING = "has_seen_onboarding"
        private const val KEY_SEEN_TOUR = "has_seen_tour"
        private const val KEY_SHOW_PID_TID = "show_pid_tid"
        private const val KEY_VERBOSE_DIAGNOSTICS = "verbose_diagnostics"
    }
}
