package andromedvn.logscoped.logs

class LogStreamDecoder(private val parser: LogcatParser) {
    private var pending: LogEntry? = null

    fun accept(raw: String): LogEntry? {
        val parsed = parser.parse(raw)
        if (parsed != null) {
            val completed = pending
            pending = parsed
            return completed
        }
        val current = pending
        if (current != null && raw.isNotBlank() && raw.first().isWhitespace()) {
            pending = current.copy(
                message = current.message + "\n" + raw,
                raw = current.raw + "\n" + raw,
            )
        }
        return null
    }

    fun flush(): LogEntry? {
        val completed = pending
        pending = null
        return completed
    }
}
