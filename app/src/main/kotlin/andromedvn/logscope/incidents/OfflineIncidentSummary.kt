package andromedvn.logscope.incidents

object OfflineIncidentSummary {
    fun summarize(group: IncidentGroup): String = when {
        group.type == IncidentType.ANR ->
            "The app stopped responding. Inspect main thread work around the normalized reason and reproduce with the same input sequence."
        group.type == IncidentType.NATIVE ->
            "This is a native crash. Compare the signal and first application frame, then check native library and ABI versions."
        group.latestExcerpt.contains("no such column", ignoreCase = true) ->
            "The database schema does not match the migration. Check migration order: create required columns before querying or indexing them, then reproduce the upgrade from the previous schema."
        else ->
            "This is a recurring Java failure. Reproduce it from the first application frame in the normalized signature and compare first/last-seen app versions."
    }
}
