package andromedvn.logscoped.incidents

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

class RoomIncidentStorageTest {
    @TempDir
    lateinit var temp: Path

    private fun record(time: Long, excerpt: String, signature: String = "java|example.hat|SQLiteException") = IncidentOccurrenceRecord(
        type = IncidentType.JAVA,
        packages = setOf("example.hat"),
        signature = signature,
        title = "SQLiteException",
        startedAt = time,
        lastSeen = time + 10,
        pid = 77,
        excerpt = excerpt,
    )

    private class FakeDao : IncidentDao() {
        val groups = mutableMapOf<String, IncidentGroupEntity>()
        val occurrences = mutableListOf<IncidentOccurrenceEntity>()
        override fun getGroup(signature: String) = groups[signature]
        override fun insertGroup(group: IncidentGroupEntity) { groups[group.signature] = group }
        override fun updateGroup(group: IncidentGroupEntity) { groups[group.signature] = group }
        override fun listGroups(): List<IncidentGroupEntity> = groups.values.sortedByDescending { it.lastSeen }
        override fun insertOccurrence(occurrence: IncidentOccurrenceEntity): Long {
            val id = (occurrences.maxOfOrNull { it.id } ?: 0) + 1
            occurrences += occurrence.copy(id = id)
            return id
        }
        override fun latestOccurrence(signature: String) = occurrences.filter { it.groupSignature == signature }.maxByOrNull { it.startedAt }
        override fun occurrencePaths(signature: String) = occurrences.filter { it.groupSignature == signature }.map { it.excerptPath }
        override fun allOccurrencePaths() = occurrences.map { it.excerptPath }
        override fun deleteOccurrences(signature: String) { occurrences.removeAll { it.groupSignature == signature } }
        override fun deleteGroupBySignature(signature: String) { groups.remove(signature) }
        override fun deleteAllOccurrences() { occurrences.clear() }
        override fun deleteAllGroups() { groups.clear() }
    }

    @Test
    fun `merges recurrence and deletes both database rows and excerpt files`() {
        val dao = FakeDao()
        val storage = RoomIncidentStorage(dao, temp)
        val signature = "java|example.hat|SQLiteException"
        storage.saveOccurrence(record(1_000, "first", signature))
        storage.saveOccurrence(record(2_000, "second", signature))

        val group = storage.getGroup(signature)!!
        assertEquals(2, group.occurrenceCount)
        assertEquals(1_000, group.firstSeen)
        assertEquals(2_010, group.lastSeen)
        assertTrue(group.latestExcerpt.contains("second"))
        assertTrue(Files.list(temp.resolve("occurrences")).use { it.count() == 2L })

        storage.deleteGroup(signature)
        assertNull(storage.getGroup(signature))
        assertTrue(!Files.exists(temp.resolve("occurrences")) || Files.list(temp.resolve("occurrences")).use { it.count() == 0L })
    }

    @Test
    fun `delete all clears every group and private excerpt`() {
        val dao = FakeDao()
        val storage = RoomIncidentStorage(dao, temp)
        storage.saveOccurrence(record(1_000, "one", "one"))
        storage.saveOccurrence(record(2_000, "two", "two"))
        storage.deleteAll()
        assertTrue(storage.listGroups().isEmpty())
        assertTrue(dao.occurrences.isEmpty())
        assertTrue(!Files.exists(temp.resolve("occurrences")) || Files.list(temp.resolve("occurrences")).use { it.count() == 0L })
    }
}
