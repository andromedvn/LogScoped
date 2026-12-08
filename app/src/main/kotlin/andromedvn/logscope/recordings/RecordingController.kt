package andromedvn.logscope.recordings

import andromedvn.logscope.apps.PackageRegistry
import andromedvn.logscope.logs.LogEntry
import andromedvn.logscope.logs.LogFilter
import java.nio.charset.StandardCharsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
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
)

class RecordingController(
    private val registry: PackageRegistry,
    private val directory: Path,
    private val now: () -> Long,
    private val maxDurationMillis: Long = 30 * 60 * 1_000,
    private val maxBytes: Long = 64 * 1024 * 1024,
) {
    private data class Active(var info: RecordingInfo, val partialPath: Path)
    private var active: Active? = null
    var stateListener: ((RecordingInfo?) -> Unit)? = null

    @Synchronized
    fun start(packageName: String, filter: LogFilter): RecordingInfo {
        check(active == null) { "A recording is already active" }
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
        )
        active = Active(info, partial)
        writeMetadata(info)
        stateListener?.invoke(info)
        return info
    }

    @Synchronized
    fun accept(entry: LogEntry) {
        val current = active ?: return
        val info = current.info
        if (info.packageName !in registry.packagesForUid(entry.uid ?: return)) return
        if (!info.filter.matches(entry)) return
        val remaining = maxBytes - info.byteCount
        if (remaining <= 0) {
            finish("size-limit")
            return
        }
        val raw = if (remaining < (entry.raw + "\n").toByteArray(StandardCharsets.UTF_8).size) {
            utf8WithMarker(entry.raw, remaining.toInt())
        } else {
            entry.raw + "\n"
        }
        val bytes = raw.toByteArray(StandardCharsets.UTF_8)
        Files.write(current.partialPath, bytes, java.nio.file.StandardOpenOption.APPEND)
        current.info = info.copy(lineCount = info.lineCount + 1, byteCount = info.byteCount + bytes.size)
        stateListener?.invoke(current.info)
        if (current.info.byteCount >= maxBytes) finish("size-limit")
        else if (now() - info.startedAt >= maxDurationMillis) finish("duration-limit")
    }

    @Synchronized
    fun stop(): RecordingInfo = finish("completed")

    @Synchronized
    fun activeRecording(): RecordingInfo? = active?.info

    private fun finish(reason: String): RecordingInfo {
        val current = active ?: return requireNotNull(activeRecording())
        active = null
        move(current.partialPath, current.info.path)
        val state = if (reason == "completed") RecordingState.SAVED else RecordingState.PARTIAL
        val info = current.info.copy(
            endedAt = now(),
            state = state,
            reason = reason,
        )
        writeMetadata(info)
        stateListener?.invoke(info)
        return info
    }


    @Synchronized
    fun recoverInterrupted(): List<RecordingInfo> {
        if (!Files.exists(directory)) return emptyList()
        return Files.list(directory).use { paths ->
            paths.filter { it.fileName.toString().endsWith(".part") }.iterator().asSequence().toList().map { partial ->
                val id = partial.fileName.toString().removeSuffix(".part")
                val path = directory.resolve("$id.log")
                val previous = runCatching { readMetadata(directory.resolve("$id.meta")) }.getOrNull()
                val info = RecordingInfo(
                    id = id,
                    packageName = previous?.packageName ?: "unknown",
                    filter = previous?.filter ?: LogFilter(),
                    startedAt = previous?.startedAt ?: Files.getLastModifiedTime(partial).toMillis(),
                    endedAt = now(),
                    lineCount = Files.readAllLines(partial, StandardCharsets.UTF_8).size.toLong(),
                    byteCount = Files.size(partial),
                    path = path,
                    state = RecordingState.PARTIAL,
                    reason = "interrupted",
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
        if (active?.info?.id == id) finish("completed")
        Files.deleteIfExists(directory.resolve("$id.log"))
        Files.deleteIfExists(directory.resolve("$id.meta"))
        Files.deleteIfExists(directory.resolve("$id.part"))
    }

    private fun reconcileWithFile(info: RecordingInfo): RecordingInfo {
        active?.info?.takeIf { it.id == info.id }?.let { return it }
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
                minimumLevel = values["minimumLevel"]?.let { enumValueOf<andromedvn.logscope.logs.LogLevel>(it) } ?: andromedvn.logscope.logs.LogLevel.VERBOSE,
                exactLevels = values["exactLevels"]?.takeIf { it.isNotBlank() }?.split(',')?.map { enumValueOf<andromedvn.logscope.logs.LogLevel>(it) }?.toSet().orEmpty(),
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
            "state\t${info.state}",
            "reason	${info.reason}",
            "minimumLevel	${info.filter.minimumLevel}",
            "exactLevels	${info.filter.exactLevels.joinToString(",") { it.name }}",
            "tag	${info.filter.tag.orEmpty()}",
            "query	${info.filter.query}",
            "caseSensitive	${info.filter.caseSensitive}",
            "fromEpochSeconds	${info.filter.fromEpochSeconds ?: ""}",
            "untilEpochSeconds	${info.filter.untilEpochSeconds ?: ""}",
        )
        val metadata = info.path.resolveSibling(info.path.fileName.toString().removeSuffix(".log") + ".meta")
        Files.write(metadata, lines, StandardCharsets.UTF_8)
    }
}
