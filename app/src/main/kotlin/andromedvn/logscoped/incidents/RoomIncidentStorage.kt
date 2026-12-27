package andromedvn.logscoped.incidents

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.UUID

@Entity(tableName = "incident_groups")
data class IncidentGroupEntity(
    @PrimaryKey val signature: String,
    val type: String,
    val packages: String,
    val title: String,
    val firstSeen: Long,
    val lastSeen: Long,
    val occurrenceCount: Int,
    @ColumnInfo(defaultValue = "") val appLabel: String = "",
    @ColumnInfo(defaultValue = "") val appVersion: String = "",
    @ColumnInfo(defaultValue = "") val firstSeenVersion: String = "",
)

@Entity(
    tableName = "incident_occurrences",
    foreignKeys = [ForeignKey(
        entity = IncidentGroupEntity::class,
        parentColumns = ["signature"],
        childColumns = ["groupSignature"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("groupSignature")],
)
data class IncidentOccurrenceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val groupSignature: String,
    val startedAt: Long,
    val pid: Int,
    val excerptPath: String,
)

@Dao
abstract class IncidentDao {
    @Query("SELECT * FROM incident_groups WHERE signature = :signature")
    abstract fun getGroup(signature: String): IncidentGroupEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract fun insertGroup(group: IncidentGroupEntity)
    @Update
    abstract fun updateGroup(group: IncidentGroupEntity)
    @Query("SELECT * FROM incident_groups ORDER BY lastSeen DESC")
    abstract fun listGroups(): List<IncidentGroupEntity>
    @Insert
    abstract fun insertOccurrence(occurrence: IncidentOccurrenceEntity): Long
    @Query("SELECT * FROM incident_occurrences WHERE groupSignature = :signature ORDER BY startedAt DESC LIMIT 1")
    abstract fun latestOccurrence(signature: String): IncidentOccurrenceEntity?
    @Query("SELECT excerptPath FROM incident_occurrences WHERE groupSignature = :signature")
    abstract fun occurrencePaths(signature: String): List<String>
    @Query("SELECT excerptPath FROM incident_occurrences")
    abstract fun allOccurrencePaths(): List<String>
    @Query("SELECT COUNT(*) FROM incident_groups")
    abstract fun countGroups(): Int
    @Query("SELECT COUNT(*) FROM incident_occurrences WHERE groupSignature = :signature")
    abstract fun countOccurrences(signature: String): Int
    @Query("SELECT * FROM incident_occurrences WHERE groupSignature = :signature ORDER BY startedAt ASC, id ASC LIMIT :limit")
    abstract fun oldestOccurrences(signature: String, limit: Int): List<IncidentOccurrenceEntity>
    @Query("SELECT * FROM incident_occurrences ORDER BY startedAt ASC, id ASC LIMIT :limit")
    abstract fun oldestOccurrencesOverall(limit: Int): List<IncidentOccurrenceEntity>
    @Query("DELETE FROM incident_occurrences WHERE id = :id")
    abstract fun deleteOccurrenceById(id: Long)
    @Query("DELETE FROM incident_occurrences WHERE groupSignature = :signature")
    abstract fun deleteOccurrences(signature: String)
    @Query("DELETE FROM incident_groups WHERE signature = :signature")
    abstract fun deleteGroupBySignature(signature: String)
    @Query("DELETE FROM incident_occurrences")
    abstract fun deleteAllOccurrences()
    @Query("DELETE FROM incident_groups")
    abstract fun deleteAllGroups()

    @Transaction
    open fun upsertOccurrence(group: IncidentGroupEntity, occurrence: IncidentOccurrenceEntity) {
        val existing = getGroup(group.signature)
        if (existing == null) {
            insertGroup(group)
        } else {
            val preservedLabel = if (group.appLabel.isBlank()) existing.appLabel else group.appLabel
            val preservedVersion = if (group.appVersion.isBlank()) existing.appVersion else group.appVersion
            val firstSeenVersion = if (existing.firstSeenVersion.isNotBlank()) existing.firstSeenVersion else group.firstSeenVersion
            updateGroup(group.copy(
                firstSeen = minOf(existing.firstSeen, group.firstSeen),
                lastSeen = maxOf(existing.lastSeen, group.lastSeen),
                occurrenceCount = existing.occurrenceCount + 1,
                appLabel = preservedLabel,
                appVersion = preservedVersion,
                firstSeenVersion = firstSeenVersion,
            ))
        }
        insertOccurrence(occurrence)
    }

    @Transaction
    open fun deleteGroup(signature: String) {
        deleteOccurrences(signature)
        deleteGroupBySignature(signature)
    }

    @Transaction
    open fun deleteAll() {
        deleteAllOccurrences()
        deleteAllGroups()
    }
}

data class IncidentGroup(
    val signature: String,
    val type: IncidentType,
    val packages: Set<String>,
    val title: String,
    val firstSeen: Long,
    val lastSeen: Long,
    val occurrenceCount: Int,
    val latestExcerpt: String,
    val appLabel: String = "",
    val appVersion: String = "",
    val firstSeenVersion: String = "",
)

interface IncidentStorage {
    fun saveOccurrence(record: IncidentOccurrenceRecord)
    fun listGroups(): List<IncidentGroup>
    fun getGroup(signature: String): IncidentGroup?
    fun deleteGroup(signature: String)
    fun deleteAll()
    fun groupCount(): Int = listGroups().size
    fun totalBytesUsed(): Long = 0L
}

class RoomIncidentStorage(
    private val dao: IncidentDao,
    private val filesDir: Path,
    private val appLabelProvider: (packageName: String) -> Pair<String, String>? = { null },
    private val onError: (message: String, error: Throwable) -> Unit = { _, _ -> },
) : IncidentStorage {

    override fun saveOccurrence(record: IncidentOccurrenceRecord) {
        val directory = filesDir.resolve("occurrences")
        Files.createDirectories(directory)
        val path = directory.resolve("${UUID.randomUUID()}.log")
        Files.write(path, record.excerpt.toByteArray(StandardCharsets.UTF_8))
        try {
            val (incomingLabel, incomingVersion) = record.packages.firstOrNull()?.let { pkg ->
                appLabelProvider(pkg) ?: Pair("", "")
            } ?: Pair("", "")
            dao.upsertOccurrence(
                IncidentGroupEntity(
                    signature = record.signature,
                    type = record.type.name,
                    packages = record.packages.sorted().joinToString("|"),
                    title = record.title,
                    firstSeen = record.startedAt,
                    lastSeen = record.lastSeen,
                    occurrenceCount = 1,
                    appLabel = incomingLabel,
                    appVersion = incomingVersion,
                    firstSeenVersion = incomingVersion,
                ),
                IncidentOccurrenceEntity(
                    groupSignature = record.signature,
                    startedAt = record.startedAt,
                    pid = record.pid,
                    excerptPath = path.toString(),
                ),
            )
        } catch (error: Throwable) {
            Files.deleteIfExists(path)
            throw error
        }
        pruneGroupOccurrences(record.signature)
        pruneOldestGroups()
        pruneExcerptBudget()
    }

    override fun listGroups(): List<IncidentGroup> = dao.listGroups().map(::readGroup)

    override fun groupCount(): Int = dao.countGroups()

    override fun getGroup(signature: String): IncidentGroup? = dao.getGroup(signature)?.let(::readGroup)

    override fun deleteGroup(signature: String) {
        val paths = dao.occurrencePaths(signature)
        dao.deleteGroup(signature)
        paths.forEach { Files.deleteIfExists(Paths.get(it)) }
    }

    override fun deleteAll() {
        val paths = dao.allOccurrencePaths()
        dao.deleteAll()
        paths.forEach { Files.deleteIfExists(Paths.get(it)) }
        filesDir.resolve("occurrences").takeIf { Files.exists(it) }?.let { directory ->
            Files.list(directory).use { stream -> stream.forEach { Files.deleteIfExists(it) } }
        }
    }

    override fun totalBytesUsed(): Long {
        val directory = filesDir.resolve("occurrences")
        if (!Files.exists(directory)) return 0L
        return runCatching {
            Files.list(directory).use { stream ->
                stream.filter { Files.isRegularFile(it) }.mapToLong { Files.size(it) }.sum()
            }
        }.onFailure { onError("Incident storage size scan failed", it) }.getOrDefault(0L)
    }

    private fun readGroup(entity: IncidentGroupEntity): IncidentGroup {
        val latest = dao.latestOccurrence(entity.signature)
        val excerpt = latest?.excerptPath?.takeIf { Files.exists(Paths.get(it)) }?.let {
            String(Files.readAllBytes(Paths.get(it)), StandardCharsets.UTF_8)
        }.orEmpty()
        return IncidentGroup(
            signature = entity.signature,
            type = IncidentType.valueOf(entity.type),
            packages = entity.packages.split('|').filterTo(linkedSetOf()) { it.isNotBlank() },
            title = entity.title,
            firstSeen = entity.firstSeen,
            lastSeen = entity.lastSeen,
            occurrenceCount = entity.occurrenceCount,
            latestExcerpt = excerpt,
            appLabel = entity.appLabel,
            appVersion = entity.appVersion,
            firstSeenVersion = entity.firstSeenVersion,
        )
    }

    private fun pruneGroupOccurrences(signature: String) {
        val overflow = dao.countOccurrences(signature) - MAX_OCCURRENCES_PER_GROUP
        if (overflow <= 0) return
        dao.oldestOccurrences(signature, overflow).forEach { occurrence ->
            dao.deleteOccurrenceById(occurrence.id)
            Files.deleteIfExists(Paths.get(occurrence.excerptPath))
        }
    }

    private fun pruneOldestGroups() {
        val groups = dao.listGroups()
        if (groups.size <= MAX_GROUPS) return
        groups.drop(MAX_GROUPS).forEach { group ->
            val paths = dao.occurrencePaths(group.signature)
            dao.deleteGroup(group.signature)
            paths.forEach { Files.deleteIfExists(Paths.get(it)) }
        }
    }

    private fun pruneExcerptBudget() {
        var guard = 0
        while (totalBytesUsed() > MAX_TOTAL_BYTES && guard < PRUNE_LOOP_GUARD) {
            guard += 1
            val oldest = dao.oldestOccurrencesOverall(1)
            if (oldest.isEmpty()) break
            val occurrence = oldest.first()
            dao.deleteOccurrenceById(occurrence.id)
            Files.deleteIfExists(Paths.get(occurrence.excerptPath))
        }
    }

    companion object {
        const val MAX_OCCURRENCES_PER_GROUP = 10
        const val MAX_GROUPS = 100
        const val MAX_TOTAL_BYTES = 16L * 1024L * 1024L
        private const val PRUNE_LOOP_GUARD = 10_000
    }
}
