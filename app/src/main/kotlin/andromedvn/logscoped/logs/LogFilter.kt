package andromedvn.logscoped.logs

data class LogFilter(
    val minimumLevel: LogLevel = LogLevel.VERBOSE,
    val exactLevels: Set<LogLevel> = emptySet(),
    val tag: String? = null,
    val query: String = "",
    val caseSensitive: Boolean = false,
    val fromEpochSeconds: Long? = null,
    val untilEpochSeconds: Long? = null,
    val hiddenTags: Set<String> = emptySet(),
) {
    fun matches(entry: LogEntry): Boolean {
        if (entry.level.ordinal < minimumLevel.ordinal) return false
        if (exactLevels.isNotEmpty() && entry.level !in exactLevels) return false
        if (tag != null && entry.tag != tag) return false
        if (hiddenTags.isNotEmpty() && entry.tag in hiddenTags) return false
        if (query.isNotEmpty() &&
            !entry.message.contains(query, ignoreCase = !caseSensitive) &&
            !entry.tag.contains(query, ignoreCase = !caseSensitive)
        ) return false
        if (fromEpochSeconds != null && entry.epochSeconds < fromEpochSeconds) return false
        if (untilEpochSeconds != null && entry.epochSeconds > untilEpochSeconds) return false
        return true
    }
}
