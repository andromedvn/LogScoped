package andromedvn.logscoped.recordings

import andromedvn.logscoped.apps.PackageRegistry
import andromedvn.logscoped.logs.LogEntry
import andromedvn.logscoped.logs.LogFilter
import andromedvn.logscoped.logs.LogcatParser
import andromedvn.logscoped.logs.LogLevel
import java.nio.charset.StandardCharsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.util.UUID

enum class RecordingState { RECORDING, SAVED, PARTIAL, FAILED }

data class RecordingInfo(
    val id: String,
    val packageName: String,
    val filter: LogFilter,
    val startedAt: Long,
    val endedAt: Long?,
    val lineCount: Long,
    val byteCount: Long,
    val path: Path,
    val state: RecordingState,
    val reason: String,
    val displayName: String = "",
    /** Severity tallies; -1 means unknown (legacy .meta files written before these existed). */
    val errorCount: Int = -1,
    val warningCount: Int = -1,
)

class RecordingController(
    private val registry: PackageRegistry,
    private val directory: Path,
    private val now: () -> Long,
    private val maxDurationMillis: Long = 0,
    maxBytes: Long = 64L * 1024L * 1024L,
) {
    init {
        require(maxBytes > 0L)
    }

    var maxBytesLimit: Long = maxBytes
        private set

    fun setMaxBytes(limitBytes: Long) {
        require(limitBytes > 0L)
        maxBytesLimit = limitBytes
    }

    private data class Active(var info: RecordingInfo, val partialPath: Path)
    private val active = mutableMapOf<String, Active>()
    var stateListener: ((RecordingInfo?) -> Unit)? = null

    @Synchronized
    fun start(
        packageName: String,
        filter: LogFilter,
        initialEntries: List<LogEntry> = emptyList(),
    ): RecordingInfo {
        check(active.values.none { it.info.packageName == packageName }) {
            "A recording is already active for $packageName"
        }
        Files.createDirectories(directory)
        val id = UUID.randomUUID().toString()
        val partial = directory.resolve("$id.part")
        Files.write(partial, byteArrayOf())
        val info = RecordingInfo(
            id = id,
            packageName = packageName,
            filter = filter,
            startedAt = now(),
            endedAt = null,
            lineCount = 0,
            byteCount = 0,
            path = directory.resolve("$id.log"),
            state = RecordingState.RECORDING,
            reason = "recording",
            errorCount = 0,
            warningCount = 0,
        )
        val entry = Active(info, partial)
        active[id] = entry
        writeMetadata(info)
        initialEntries.forEach { seed ->
            if (active.containsKey(id)) writeMatchingEntry(entry, seed)
        }
        stateListener?.invoke(active[id]?.info ?: info)
        return active[id]?.info ?: listRecordings().first { it.id == id }
    }

    @Synchronized
    fun saveSnapshot(
        packageName: String,
        entries: List<LogEntry>,
        filter: LogFilter,
    ): RecordingInfo {
        Files.createDirectories(directory)
        val id = UUID.randomUUID().toString()
        val path = directory.resolve("$id.log")
        val matching = entries.filter { filter.matches(it) && matchesPackage(packageName, it) }
        val output = StringBuilder()
        var totalBytes = 0L
        var lines = 0L
        var errors = 0
        var warnings = 0
        var hitLimit = false
        for (item in matching) {
            val line = item.raw + "\n"
            val lineBytes = line.toByteArray(StandardCharsets.UTF_8).size
            val remaining = maxBytesLimit - totalBytes
            if (remaining <= 0L) {
                hitLimit = true
                break
            }
            if (lineBytes > remaining) {
                val truncated = utf8WithMarker(item.raw, remaining.toInt())
                output.append(truncated)
                totalBytes += truncated.toByteArray(StandardCharsets.UTF_8).size
                lines++
                if (countsAsError(item.level)) errors++
                if (item.level == LogLevel.WARNING) warnings++
                hitLimit = true
                break
            }
            output.append(line)
            totalBytes += lineBytes
            lines++
            if (countsAsError(item.level)) errors++
            if (item.level == LogLevel.WARNING) warnings++
        }
        val bytes = output.toString().toByteArray(StandardCharsets.UTF_8)
        Files.write(path, bytes)
        val timestamp = now()
        val info = RecordingInfo(
            id = id,
            packageName = packageName,
            filter = filter,
            startedAt = timestamp,
            endedAt = timestamp,
            lineCount = lines,
            byteCount = bytes.size.toLong(),
            path = path,
            state = if (hitLimit) RecordingState.PARTIAL else RecordingState.SAVED,
            reason = if (hitLimit) "size-limit" else "snapshot",
            errorCount = errors,
            warningCount = warnings,
        )
        writeMetadata(info)
        stateListener?.invoke(info)
        return info
    }

    @Synchronized
    fun accept(entry: LogEntry) {
        val packages = entry.uid?.let(registry::packagesForUid).orEmpty()
        active.values.toList().forEach { current ->
            val info = current.info
            if (info.packageName == ALL_PACKAGES || info.packageName in packages) {
                writeMatchingEntry(current, entry)
            }
        }
    }

    private fun writeMatchingEntry(current: Active, entry: LogEntry) {
        val info = current.info
        if (!info.filter.matches(entry)) return
        val remaining = maxBytesLimit - info.byteCount
        if (remaining <= 0) {
            finish(info.id, "size-limit")
            return
        }
        val lineWithBreak = entry.raw + "\n"
        val raw = if (remaining < lineWithBreak.toByteArray(StandardCharsets.UTF_8).size) {
            utf8WithMarker(entry.raw, remaining.toInt())
        } else {
            lineWithBreak
        }
        val bytes = raw.toByteArray(StandardCharsets.UTF_8)
        Files.write(current.partialPath, bytes, StandardOpenOption.APPEND)
        current.info = info.copy(
            lineCount = info.lineCount + 1,
            byteCount = info.byteCount + bytes.size,
            errorCount = info.errorCount + if (countsAsError(entry.level)) 1 else 0,
            warningCount = info.warningCount + if (entry.level == LogLevel.WARNING) 1 else 0,
        )
        stateListener?.invoke(current.info)
        if (current.info.byteCount >= maxBytesLimit) finish(info.id, "size-limit")
        else if (maxDurationMillis > 0 && now() - info.startedAt >= maxDurationMillis) finish(info.id, "duration-limit")
    }

    private fun matchesPackage(packageName: String, entry: LogEntry): Boolean {
        if (packageName == ALL_PACKAGES) return true
        val packages = entry.uid?.let(registry::packagesForUid).orEmpty()
        return packageName in packages
    }

    @Synchronized
    fun stop(): RecordingInfo {
        val current = active.values.sortedByDescending { it.info.startedAt }.firstOrNull()
        return finish(requireNotNull(current?.info?.id) { "No recording is active" }, "completed")
    }

    @Synchronized
    fun stop(packageName: String): RecordingInfo {
        val current = active.values.firstOrNull { it.info.packageName == packageName }
        return finish(requireNotNull(current?.info?.id) { "No recording is active for $packageName" }, "completed")
    }

    @Synchronized
    fun stopAll(): List<RecordingInfo> {
        val saved = mutableListOf<RecordingInfo>()
        var failure: Exception? = null
        activeRecordings().forEach { info ->
            try {
                saved += finish(info.id, "completed")
            } catch (error: Exception) {
                val first = failure
                if (first == null) failure = error else first.addSuppressed(error)
            }
        }
        failure?.let { throw it }
        return saved
    }

    @Synchronized
    fun activeRecording(): RecordingInfo? = activeRecordings().firstOrNull()

    @Synchronized
    fun activeRecording(packageName: String): RecordingInfo? =
        active.values.firstOrNull { it.info.packageName == packageName }?.info

    @Synchronized
    fun activeRecordings(): List<RecordingInfo> = active.values
        .sortedWith(compareByDescending<Active> { it.info.startedAt }.thenByDescending { it.info.id })
        .map { it.info }

    @Synchronized
    fun recoverInterrupted(): List<RecordingInfo> {
        if (!Files.exists(directory)) return emptyList()
        return Files.list(directory).use { paths ->
            paths.filter { it.fileName.toString().endsWith(".part") }.iterator().asSequence().toList().map { partial ->
                val id = partial.fileName.toString().removeSuffix(".part")
                val path = directory.resolve("$id.log")
                val previous = runCatching { readMetadata(directory.resolve("$id.meta")) }.getOrNull()
                val recovered = Files.readAllLines(partial, StandardCharsets.UTF_8)
                val parser = LogcatParser()
                var errors = 0
                var warnings = 0
                for (line in recovered) {
                    val parsed = parser.parse(line) ?: continue
                    if (countsAsError(parsed.level)) errors++
                    if (parsed.level == LogLevel.WARNING) warnings++
                }
                val info = RecordingInfo(
                    id = id,
                    packageName = previous?.packageName ?: "unknown",
                    filter = previous?.filter ?: LogFilter(),
                    startedAt = previous?.startedAt ?: Files.getLastModifiedTime(partial).toMillis(),
                    endedAt = now(),
                    lineCount = recovered.size.toLong(),
                    byteCount = Files.size(partial),
                    path = path,
                    state = RecordingState.PARTIAL,
                    reason = "interrupted",
                    errorCount = errors,
                    warningCount = warnings,
                )
                move(partial, path)
                writeMetadata(info)
                info
            }
        }
    }

    @Synchronized
    fun listRecordings(): List<RecordingInfo> {
        if (!Files.exists(directory)) return emptyList()
        return Files.list(directory).use { paths ->
            paths.filter { it.fileName.toString().endsWith(".meta") }.iterator().asSequence().toList().mapNotNull { path ->
                runCatching { readMetadata(path) }.getOrNull()
            }.map(::reconcileWithFile).sortedByDescending { it.startedAt }
        }
    }

    @Synchronized
    fun deleteRecording(id: String) {
        if (active.containsKey(id)) finish(id, "completed")
        Files.deleteIfExists(directory.resolve("$id.log"))
        Files.deleteIfExists(directory.resolve("$id.meta"))
        Files.deleteIfExists(directory.resolve("$id.part"))
    }

    @Synchronized
    fun deleteAll() {
        active.keys.toList().forEach { id -> runCatching { finish(id, "completed") } }
        if (!Files.exists(directory)) return
        Files.list(directory).use { stream ->
            stream.forEach { Files.deleteIfExists(it) }
        }
    }

    @Synchronized
    fun totalBytesUsed(): Long {
        if (!Files.exists(directory)) return 0L
        return runCatching {
            Files.list(directory).use { stream ->
                stream.filter { Files.isRegularFile(it) }.mapToLong { Files.size(it) }.sum()
            }
        }.getOrDefault(0L)
    }

    /**
     * Renames a saved recording. [newName] is sanitized (control characters and newlines removed,
     * trimmed, capped at 80 characters). Throws [IllegalArgumentException] when no recording with
     * [id] exists.
     */
    @Synchronized
    fun renameRecording(id: String, newName: String): RecordingInfo {
        val displayName = sanitizeDisplayName(newName)
        val info = listRecordings().firstOrNull { it.id == id }
            ?: throw IllegalArgumentException("Unknown recording id: $id")
        val updated = info.copy(displayName = displayName)
        writeMetadata(updated)
        active[id]?.let { active[id] = Active(updated, it.partialPath) }
        stateListener?.invoke(updated)
        return updated
    }

    /**
     * Backfills error/warning tallies for a legacy recording whose `.meta` predates the
     * severity counters (both are -1). Counts E/F/A and W lines once and persists the
     * result, so later UI reads stay instant. Skips active recordings and files above
     * [maxBackfillBytes]. Returns the updated info, or null when nothing was backfilled.
     */
    @Synchronized
    fun backfillSeverityCounts(id: String, maxBackfillBytes: Long = 4L * 1024L * 1024L): RecordingInfo? {
        val info = listRecordings().firstOrNull { it.id == id } ?: return null
        if (info.errorCount != -1 || info.warningCount != -1) return null
        if (info.state == RecordingState.RECORDING || active.containsKey(id)) return null
        if (info.byteCount > maxBackfillBytes) return null
        val path = directory.resolve("${info.id}.log")
        if (!Files.exists(path)) return null
        val parser = LogcatParser()
        var errors = 0
        var warnings = 0
        Files.readAllLines(path, StandardCharsets.UTF_8).forEach { line ->
            val parsed = parser.parse(line) ?: return@forEach
            if (countsAsError(parsed.level)) errors++
            if (parsed.level == LogLevel.WARNING) warnings++
        }
        val updated = info.copy(errorCount = errors, warningCount = warnings)
        writeMetadata(updated)
        stateListener?.invoke(updated)
        return updated
    }

    /**
     * Appends `marker` followed by a newline to every active recording whose package matches
     * [packageName] (or to all active recordings when [packageName] is [ALL_PACKAGES]).
     * Writes go to the active `.part` file. Skips recordings that have no remaining byte budget.
     * Returns the number of recordings the marker was appended to.
     */
    @Synchronized
    fun appendMarkerLine(packageName: String, marker: String): Int {
        val markerLine = marker + "\n"
        val markerBytes = markerLine.toByteArray(StandardCharsets.UTF_8)
        var appended = 0
        active.values.toList().forEach { current ->
            val info = current.info
            // A bookmark belongs to every active recording, whatever its filter.
            if (packageName != ALL_PACKAGES && info.packageName != packageName && info.packageName != ALL_PACKAGES) return@forEach
            val remaining = maxBytesLimit - info.byteCount
            if (remaining <= 0L) return@forEach // skipped: no byte budget left
            val capacity = remaining.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            val bytes = if (markerBytes.size > capacity) {
                utf8WithMarker(marker, capacity).toByteArray(StandardCharsets.UTF_8)
            } else {
                markerBytes
            }
            Files.write(current.partialPath, bytes, StandardOpenOption.APPEND)
            current.info = info.copy(lineCount = info.lineCount + 1, byteCount = info.byteCount + bytes.size)
            stateListener?.invoke(current.info)
            appended++
        }
        return appended
    }

    /**
     * Imports raw log bytes as a new saved recording under a UUID-based file name.
     * [displayName] is sanitized the same way as in [renameRecording].
     */
    @Synchronized
    fun importRecording(bytes: ByteArray, displayName: String): RecordingInfo {
        if (bytes.isEmpty()) throw IllegalArgumentException("Cannot import an empty recording")
        if (bytes.size > maxBytesLimit) {
            throw IllegalArgumentException("Imported recording exceeds byte limit: ${bytes.size} > $maxBytesLimit")
        }
        Files.createDirectories(directory)
        val id = UUID.randomUUID().toString()
        val path = directory.resolve("$id.log")
        Files.write(path, bytes)
        val text = String(bytes, StandardCharsets.UTF_8)
        val parts = text.split('\n')
        var lines = parts.size
        while (lines > 0 && parts[lines - 1].isEmpty()) lines--
        val parser = LogcatParser()
        var errors = 0
        var warnings = 0
        for (index in 0 until lines) {
            val parsed = parser.parse(parts[index]) ?: continue
            if (countsAsError(parsed.level)) errors++
            if (parsed.level == LogLevel.WARNING) warnings++
        }
        val timestamp = now()
        val info = RecordingInfo(
            id = id,
            packageName = "",
            filter = LogFilter(),
            startedAt = timestamp,
            endedAt = timestamp,
            lineCount = lines.toLong(),
            byteCount = bytes.size.toLong(),
            path = path,
            state = RecordingState.SAVED,
            reason = "imported",
            displayName = sanitizeDisplayName(displayName),
            errorCount = errors,
            warningCount = warnings,
        )
        writeMetadata(info)
        stateListener?.invoke(info)
        return info
    }

    private fun finish(id: String, reason: String): RecordingInfo {
        val current = requireNotNull(active[id]) { "No recording is active for $id" }
        if (Files.exists(current.partialPath)) {
            move(current.partialPath, current.info.path)
        } else {
            check(Files.exists(current.info.path)) { "Recording files are missing for $id" }
        }
        val state = if (reason == "completed") RecordingState.SAVED else RecordingState.PARTIAL
        val info = current.info.copy(
            endedAt = now(),
            state = state,
            reason = reason,
        )
        writeMetadata(info)
        active.remove(id)
        stateListener?.invoke(info)
        return info
    }

    private fun reconcileWithFile(info: RecordingInfo): RecordingInfo {
        active[info.id]?.info?.let { return it }
        if (info.state == RecordingState.RECORDING || !Files.exists(info.path)) return info
        val actualBytes = Files.size(info.path)
        if (actualBytes == info.byteCount) return info
        return info.copy(byteCount = actualBytes).also(::writeMetadata)
    }

    private fun readMetadata(path: Path): RecordingInfo {
        val values = Files.readAllLines(path, StandardCharsets.UTF_8).mapNotNull { line ->
            val columns = line.split('\t', limit = 2)
            if (columns.size == 2) columns[0] to columns[1] else null
        }.toMap()
        val id = values.getValue("id")
        return RecordingInfo(
            id = id,
            packageName = values.getValue("package"),
            filter = LogFilter(
                minimumLevel = values["minimumLevel"]?.let { enumValueOf<LogLevel>(it) } ?: LogLevel.VERBOSE,
                exactLevels = values["exactLevels"]?.takeIf { it.isNotBlank() }?.split(',')?.map { enumValueOf<LogLevel>(it) }?.toSet().orEmpty(),
                tag = values["tag"]?.ifBlank { null },
                query = values["query"].orEmpty(),
                caseSensitive = values["caseSensitive"]?.toBoolean() ?: false,
                fromEpochSeconds = values["fromEpochSeconds"]?.toLongOrNull(),
                untilEpochSeconds = values["untilEpochSeconds"]?.toLongOrNull(),
            ),
            startedAt = values.getValue("startedAt").toLong(),
            endedAt = values["endedAt"]?.toLongOrNull(),
            lineCount = values.getValue("lines").toLong(),
            byteCount = values.getValue("bytes").toLong(),
            path = directory.resolve("$id.log"),
            state = RecordingState.valueOf(values.getValue("state")),
            reason = values.getValue("reason"),
            displayName = values["displayName"].orEmpty(),
            errorCount = values["errorCount"]?.toIntOrNull() ?: -1,
            warningCount = values["warningCount"]?.toIntOrNull() ?: -1,
        )
    }

    private fun move(source: Path, target: Path) {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun utf8WithMarker(value: String, maxBytes: Int): String {
        val marker = "[TRUNCATED]"
        if (maxBytes <= marker.length) return marker.take(maxBytes)
        val prefix = StringBuilder()
        var bytes = 0
        for (codePoint in value.codePoints().toArray()) {
            val text = String(Character.toChars(codePoint))
            val size = text.toByteArray(StandardCharsets.UTF_8).size
            if (bytes + size > maxBytes - marker.toByteArray(StandardCharsets.UTF_8).size) break
            prefix.append(text)
            bytes += size
        }
        return prefix.toString() + marker
    }

    private fun writeMetadata(info: RecordingInfo) {
        val lines = listOf(
            "version=1",
            "id\t${info.id}",
            "package\t${info.packageName}",
            "startedAt\t${info.startedAt}",
            "endedAt\t${info.endedAt}",
            "lines\t${info.lineCount}",
            "bytes\t${info.byteCount}",
            "errorCount\t${info.errorCount}",
            "warningCount\t${info.warningCount}",
            "state\t${info.state}",
            "reason\t${info.reason}",
            "displayName\t${info.displayName}",
            "minimumLevel\t${info.filter.minimumLevel}",
            "exactLevels\t${info.filter.exactLevels.joinToString(",") { it.name }}",
            "tag\t${info.filter.tag.orEmpty()}",
            "query\t${info.filter.query}",
            "caseSensitive\t${info.filter.caseSensitive}",
            "fromEpochSeconds\t${info.filter.fromEpochSeconds ?: ""}",
            "untilEpochSeconds\t${info.filter.untilEpochSeconds ?: ""}",
        )
        val metadata = info.path.resolveSibling(info.path.fileName.toString().removeSuffix(".log") + ".meta")
        Files.write(metadata, lines, StandardCharsets.UTF_8)
    }

    private fun sanitizeDisplayName(value: String): String {
        val cleaned = value
            .replace('\r', ' ')
            .replace('\n', ' ')
            .replace('\t', ' ')
            .filter { it >= ' ' && it != '\u007F' }
            .replace(Regex(" {2,}"), " ")
            .trim()
        return cleaned.take(80)
    }

    companion object {
        const val ALL_PACKAGES = "*"
    }
}

private fun countsAsError(level: LogLevel): Boolean =
    level == LogLevel.ERROR || level == LogLevel.FATAL || level == LogLevel.ASSERT
