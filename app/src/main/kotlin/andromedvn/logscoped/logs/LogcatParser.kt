package andromedvn.logscoped.logs

enum class LogLevel(val letter: String) {
    VERBOSE("V"), DEBUG("D"), INFO("I"), WARNING("W"), ERROR("E"), FATAL("F"), ASSERT("A");

    companion object {
        fun fromLetter(letter: String): LogLevel? = entries.firstOrNull { it.letter == letter }
    }
}

data class LogEntry(
    val epochSeconds: Long,
    val nanosecond: Int,
    val uid: Int?,
    val rawUid: String,
    val pid: Int,
    val tid: Int,
    val level: LogLevel,
    val tag: String,
    val message: String,
    val raw: String,
)

class LogcatParser {
    fun parse(raw: String): LogEntry? {
        val tokens = raw.trim().split(Regex("\\s+"), limit = 6)
        if (tokens.size != 6) return null
        val time = tokens[0].split('.', limit = 2)
        if (time.size != 2) return null
        val seconds = time[0].toLongOrNull() ?: return null
        val fraction = time[1]
        if (fraction.length !in 1..9 || fraction.any { !it.isDigit() }) return null
        val nanos = fraction.padEnd(9, '0').toInt()
        val pid = tokens[2].toIntOrNull() ?: return null
        val tid = tokens[3].toIntOrNull() ?: return null
        val level = LogLevel.fromLetter(tokens[4]) ?: return null
        val colon = tokens[5].indexOf(':')
        if (colon <= 0) return null
        return LogEntry(
            epochSeconds = seconds,
            nanosecond = nanos,
            uid = AndroidUid.parse(tokens[1]),
            rawUid = tokens[1],
            pid = pid,
            tid = tid,
            level = level,
            tag = tokens[5].take(colon),
            message = tokens[5].substring(colon + 1).removePrefix(" "),
            raw = raw,
        )
    }
}

object AndroidUid {
    private val privileged = mapOf("root" to 0, "system" to 1000, "shell" to 2000)

    fun parse(raw: String): Int? {
        raw.toIntOrNull()?.let { return it }
        privileged[raw]?.let { return it }
        val match = Regex("^u([0-9]+)a([0-9]+)$").matchEntire(raw) ?: return null
        val user = match.groupValues[1].toLongOrNull() ?: return null
        val app = match.groupValues[2].toLongOrNull() ?: return null
        if (app > Int.MAX_VALUE - 10_000L) return null
        val maxUser = (Int.MAX_VALUE - 10_000L - app) / 100_000L
        if (user > maxUser) return null
        return (user * 100_000L + 10_000L + app).toInt()
    }
}
