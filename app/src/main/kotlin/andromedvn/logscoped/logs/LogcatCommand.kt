package andromedvn.logscoped.logs

/** Whitelist of buffers logcat may read, with their adb cli names and UI labels. */
enum class LogcatBuffer(val cliName: String, val label: String) {
    MAIN("main", "Main"),
    SYSTEM("system", "System"),
    CRASH("crash", "Crash"),
    EVENTS("events", "Events"),
    RADIO("radio", "Radio"),
    ;

    companion object {
        /** Default whitelist when no explicit selection is persisted: MAIN + SYSTEM + CRASH. */
        val DEFAULT_SET: Set<LogcatBuffer> = setOf(MAIN, SYSTEM, CRASH)
    }
}

object LogcatCommand {
    // No -T 1 so existing system log buffer entries load immediately on connect.
    // Without explicit -b flags logcat itself reads main, system, and crash.
    fun start(): List<String> = base()

    /** Default buffers used when no explicit whitelist is chosen: MAIN + SYSTEM + CRASH. */
    val DEFAULT_BUFFERS: Set<LogcatBuffer> = setOf(LogcatBuffer.MAIN, LogcatBuffer.SYSTEM, LogcatBuffer.CRASH)

    /** Start logcat with a validated buffer whitelist: one `-b <cliName>` per buffer. */
    fun start(buffers: Set<LogcatBuffer>): List<String> = base() + bufferArgs(buffers)

    fun startAfter(epochSeconds: Long, nanosecond: Int): List<String> {
        require(epochSeconds >= 0) { "Epoch seconds must be non-negative" }
        require(nanosecond in 0..999_999_999) { "Nanoseconds must be normalized" }
        return base() + listOf("-T", "$epochSeconds.${nanosecond.toString().padStart(9, '0')}")
    }

    fun startAfter(epochSeconds: Long, nanosecond: Int, buffers: Set<LogcatBuffer>): List<String> =
        startAfter(epochSeconds, nanosecond) + bufferArgs(buffers)

    fun bufferInfo(): List<String> = listOf("logcat", "-g")

    fun parseBufferSizeSummary(raw: String): String {
        val lines = raw.lineSequence().map(String::trim).filter(String::isNotBlank).toList()
        if (lines.isEmpty()) return "Unavailable"
        val mainLine = lines.firstOrNull { it.startsWith("main:", ignoreCase = true) } ?: lines.first()
        val match = Regex("ring buffer is\\s+([0-9.]+\\s*[KMG]?i?B)", RegexOption.IGNORE_CASE).find(mainLine)
        return match?.groupValues?.get(1)?.trim() ?: "Unavailable"
    }

    private fun base(): List<String> = listOf("logcat", "-v", "uid", "-v", "epoch")

    private val BUFFER_ORDER = listOf(LogcatBuffer.MAIN, LogcatBuffer.SYSTEM, LogcatBuffer.CRASH, LogcatBuffer.EVENTS, LogcatBuffer.RADIO)

    /** Map persisted buffer names (case-insensitive cliName or enum name) to the whitelist. Falls back to MAIN+SYSTEM+CRASH when empty. */
    fun parseBuffers(raw: Set<String>): Set<LogcatBuffer> {
        val matched = BUFFER_ORDER.filter { buffer ->
            raw.any { name ->
                name.equals(buffer.cliName, ignoreCase = true) || name.equals(buffer.name, ignoreCase = true)
            }
        }
        return if (matched.isEmpty()) DEFAULT_BUFFERS else matched.toSet()
    }

    private fun bufferArgs(buffers: Set<LogcatBuffer>): List<String> =
        BUFFER_ORDER.filter { it in buffers }.flatMap { buffer -> listOf("-b", buffer.cliName) }
}
