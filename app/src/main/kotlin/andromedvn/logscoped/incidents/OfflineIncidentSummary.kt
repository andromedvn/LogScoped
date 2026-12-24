package andromedvn.logscoped.incidents

/** Returns a note only when a concrete known pattern matches; otherwise null. */
object OfflineIncidentSummary {
    fun summarize(group: IncidentGroup): String? = when {
        group.latestExcerpt.contains("no such column", ignoreCase = true) ->
            "Database schema mismatch: create required columns before querying or indexing them, then test the upgrade path."
        else -> null
    }
}
