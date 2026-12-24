package andromedvn.logscoped.incidents

import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OfflineIncidentSummaryTest {
    @Test
    fun `returns concrete hint for schema mismatch and null for generic crashes`() {
        val migration = IncidentGroup(
            signature = "java|example.hat|SQLiteException",
            type = IncidentType.JAVA,
            packages = setOf("example.hat"),
            title = "SQLiteException",
            firstSeen = 1_000,
            lastSeen = 2_000,
            occurrenceCount = 7,
            latestExcerpt = "no such column: session_label\nat AppDatabase.migrate(3 -> 4)",
        )
        assertTrue(OfflineIncidentSummary.summarize(migration)?.contains("schema mismatch") == true)
        val anr = migration.copy(type = IncidentType.ANR, latestExcerpt = "Input dispatching timed out")
        assertNull(OfflineIncidentSummary.summarize(anr))
    }
}
