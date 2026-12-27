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
        override fun countGroups(): Int = groups.size
        override fun insertOccurrence(occurrence: IncidentOccurrenceEntity): Long {
            val id = (occurrences.maxOfOrNull { it.id } ?: 0) + 1
            occurrences += occurrence.copy(id = id)
            return id
        }
        override fun latestOccurrence(signature: String) = occurrences.filter { it.groupSignature == signature }.maxByOrNull { it.startedAt }
        override fun occurrencePaths(signature: String) = occurrences.filter { it.groupSignature == signature }.map { it.excerptPath }
        override fun allOccurrencePaths() = occurrences.map { it.excerptPath }
        override fun countOccurrences(signature: String) = occurrences.count { it.groupSignature == signature }
        override fun oldestOccurrences(signature: String, limit: Int) =
            occurrences.filter { it.groupSignature == signature }.sortedWith(compareBy({ it.startedAt }, { it.id })).take(limit)
        override fun oldestOccurrencesOverall(limit: Int) =
            occurrences.sortedWith(compareBy({ it.startedAt }, { it.id })).take(limit)
        override fun deleteOccurrenceById(id: Long) { occurrences.removeAll { it.id == id } }
        override fun deleteOccurrences(signature: String) { occurrences.removeAll { it.groupSignature == signature } }
        override fun deleteGroupBySignature(signature: String) { groups.remove(signature) }
        override fun deleteAllOccurrences() { occurrences.clear() }
        override fun deleteAllGroups() { groups.clear() }
    }

    @Test
    fun `groupCount counts groups via the dao without reading any excerpt`() {
        val dao = FakeDao()
        val storage = RoomIncidentStorage(dao, temp)
        assertEquals(0, storage.groupCount())
        storage.saveOccurrence(record(1_000, "one", "one"))
        storage.saveOccurrence(record(2_000, "two", "two"))
        storage.saveOccurrence(record(3_000, "again", "one"))
        assertEquals(2, storage.groupCount())
        assertEquals(2, dao.countGroups())
    }

    @Test
    fun `totalBytesUsed treats a missing directory as zero bytes`() {
        val storage = RoomIncidentStorage(
            dao = FakeDao(),
            filesDir = temp.resolve("missing-root").resolve("nope"),
            onError = { _, _ -> },
        )
        assertEquals(0L, storage.totalBytesUsed())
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
    fun `keeps only the newest ten occurrences per group and deletes their excerpt files`() {
        val dao = FakeDao()
        val storage = RoomIncidentStorage(dao, temp)
        val signature = "java|example.hat|SQLiteException"
        repeat(12) { index -> storage.saveOccurrence(record(index * 1_000L, "excerpt $index", signature)) }

        assertEquals(10, dao.occurrences.count { it.groupSignature == signature })
        val remaining = dao.occurrences.map { it.startedAt }.sorted()
        assertEquals((2L..11L).map { it * 1_000L }, remaining)
        assertTrue(Files.list(temp.resolve("occurrences")).use { it.count() == 10L })
        assertTrue(dao.occurrences.all { Files.exists(java.nio.file.Paths.get(it.excerptPath)) })
    }

    @Test
    fun `pruning survives an excerpt file that is already gone`() {
        val dao = FakeDao()
        val storage = RoomIncidentStorage(dao, temp)
        val signature = "java|example.hat|SQLiteException"
        repeat(11) { index -> storage.saveOccurrence(record(index * 1_000L, "excerpt $index", signature)) }
        java.nio.file.Paths.get(dao.occurrences.first().excerptPath).toFile().delete()

        storage.saveOccurrence(record(20_000L, "excerpt 20", signature))

        assertEquals(10, dao.occurrences.count { it.groupSignature == signature })
    }

    @Test
    fun `keeps at most one hundred groups and evicts the oldest by last seen`() {
        val dao = FakeDao()
        val storage = RoomIncidentStorage(dao, temp)
        repeat(101) { index ->
            storage.saveOccurrence(record(index * 1_000L, "excerpt $index", signature = "group-$index"))
        }

        assertEquals(100, dao.groups.size)
        assertTrue("group-0" !in dao.groups)
        assertTrue("group-1" in dao.groups)
        assertTrue("group-100" in dao.groups)
        assertEquals(100L, Files.list(temp.resolve("occurrences")).use { it.count() })
    }

    @Test
    fun `prunes oldest excerpts until the total byte budget is back under the cap`() {
        val dao = FakeDao()
        val storage = RoomIncidentStorage(dao, temp)
        val big = "x".repeat(9 * 1_024 * 1_024)
        storage.saveOccurrence(record(1_000L, big, signature = "big-one"))
        assertTrue(storage.totalBytesUsed() <= RoomIncidentStorage.MAX_TOTAL_BYTES)

        storage.saveOccurrence(record(2_000L, big, signature = "big-two"))

        assertEquals(1, dao.occurrences.size)
        assertEquals("big-two", dao.occurrences.single().groupSignature)
        assertTrue(storage.totalBytesUsed() <= RoomIncidentStorage.MAX_TOTAL_BYTES)
        assertEquals(0, dao.occurrences.count { it.groupSignature == "big-one" })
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
