package andromedvn.logscoped.access

enum class AccessBackend(val preference: String) {
    SHIZUKU("shizuku"), ADB("adb");

    companion object {
        fun fromPreference(value: String?): AccessBackend =
            entries.firstOrNull { it.preference == value } ?: SHIZUKU
    }
}
