package andromedvn.logscope.incidents

import kotlin.test.Test
import kotlin.test.assertTrue

class OfflineIncidentSummaryTest {
    @Test
    fun `uses incident evidence without requiring AI`() {
        val migration = IncidentGroup(
            signature = "java|example.hat|SQLiteException",
            type = IncidentType.JAVA,
            packages = setOf("example.hat"),
            title = "SQLiteException",
            firstSeen = 1_000,
            lastSeen = 2_000,
            occurrenceCount = 7,
            latestExcerpt = "no such column: session_label\nat AppDatabase.migrate(3 → 4)",
        )
        assertTrue(OfflineIncidentSummary.summarize(migration).contains("migration"))
        val anr = migration.copy(type = IncidentType.ANR, signature = "anr|example.hat|main thread")
        assertTrue(OfflineIncidentSummary.summarize(anr).contains("main thread"))
    }
}
