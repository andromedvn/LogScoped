package andromedvn.logscoped.logs

object LogcatCommand {
    // No -T 1 so existing system log buffer entries load immediately on connect.
    fun start(): List<String> = base()

    fun startAfter(epochSeconds: Long, nanosecond: Int): List<String> {
        require(epochSeconds >= 0) { "Epoch seconds must be non-negative" }
        require(nanosecond in 0..999_999_999) { "Nanoseconds must be normalized" }
        return base() + listOf("-T", "$epochSeconds.${nanosecond.toString().padStart(9, '0')}")
    }

    fun bufferInfo(): List<String> = listOf("logcat", "-g")

    fun parseBufferSizeSummary(raw: String): String {
        val lines = raw.lineSequence().map(String::trim).filter(String::isNotBlank).toList()
        if (lines.isEmpty()) return "Unavailable"
        val mainLine = lines.firstOrNull { it.startsWith("main:", ignoreCase = true) } ?: lines.first()
        val match = Regex("ring buffer is\\s+([0-9.]+\\s*[KMG]?i?B)", RegexOption.IGNORE_CASE).find(mainLine)
        return match?.groupValues?.get(1)?.trim() ?: "Unavailable"
    }

    private fun base(): List<String> = listOf("logcat", "-v", "uid", "-v", "epoch")
}
