package andromedvn.logscoped.incidents

import andromedvn.logscoped.apps.PackageRegistry
import andromedvn.logscoped.logs.LogEntry
import java.nio.charset.StandardCharsets

enum class IncidentType { JAVA, NATIVE, ANR }

data class IncidentOccurrenceRecord(
    val type: IncidentType,
    val packages: Set<String>,
    val signature: String,
    val title: String,
    val startedAt: Long,
    val lastSeen: Long,
    val pid: Int,
    val excerpt: String,
    val truncated: Boolean = false,
)

class IncidentDetector(
    private val registry: PackageRegistry,
    private val staleTimeoutSeconds: Long = 5L,
    private val contextCapacity: Int = 100,
    private val onOccurrence: (IncidentOccurrenceRecord) -> Unit = {},
) {
    private data class OpenJava(
        val startedAt: Long,
        val pid: Int,
        val uid: Int?,
        val lines: MutableList<String>,
        var lastSeen: Long,
        var processPackage: String? = null,
        var exceptionClass: String = "Unknown exception",
        var applicationFrame: String = "unknown-frame",
    )

    private data class OpenNative(
        val startedAt: Long,
        val pid: Int,
        val uid: Int?,
        val lines: MutableList<String>,
        var lastSeen: Long,
        var processPackage: String? = null,
        var signal: String = "unknown-signal",
    )

    private data class OpenAnr(
        val startedAt: Long,
        val pid: Int,
        val lines: MutableList<String>,
        var lastSeen: Long,
        val processPackage: String,
        val reason: String,
    )

    private val openJava = mutableMapOf<Int, OpenJava>()
    private val openNative = mutableMapOf<Int, OpenNative>()
    private var openAnr: OpenAnr? = null
    private val emitted = mutableListOf<IncidentOccurrenceRecord>()
    private val emittedKeys = linkedSetOf<String>()
    private var latestTime = 0L
    private val contextLines = ArrayDeque<Pair<Long, String>>()
    private var contextBytes = 0L

    fun observeContext(entry: LogEntry) {
        val line = entry.raw
        val lineBytes = line.toByteArray(StandardCharsets.UTF_8).size + 1
        contextLines.addLast(entry.epochSeconds to line)
        contextBytes += lineBytes
        while (contextLines.size > contextCapacity || contextBytes > MAX_CONTEXT_BYTES) {
            val (_, oldestLine) = contextLines.removeFirst()
            contextBytes -= oldestLine.toByteArray(StandardCharsets.UTF_8).size + 1
        }
    }

    fun accept(line: LogEntry) {
        latestTime = maxOf(latestTime, line.epochSeconds)
        closeStale(line.epochSeconds)
        val current = openJava[line.pid]
        if (line.tag == "AndroidRuntime" && line.message.startsWith("FATAL EXCEPTION: ")) {
            if (current?.startedAt == line.epochSeconds && current.lines.firstOrNull() == line.message) return
            closeJava(line.pid)
            openJava[line.pid] = OpenJava(line.epochSeconds, line.pid, line.uid, mutableListOf(line.message), line.epochSeconds)
            return
        }
        if (line.tag == "ActivityManager" && line.message.startsWith("ANR in ")) {
            if (openAnr?.startedAt == line.epochSeconds && openAnr?.lines?.firstOrNull() == line.message) return
            closeAnr()
            val processPackage = line.message.removePrefix("ANR in ").substringBefore(" (").trim()
            val reason = line.message.substringAfter(" (", "").removeSuffix(")").ifBlank { "unspecified" }
            openAnr = OpenAnr(line.epochSeconds, line.pid, mutableListOf(line.message), line.epochSeconds, processPackage, reason)
            return
        }
        if (line.tag == "DEBUG" && line.message.startsWith("*** ")) {
            val existing = openNative[line.pid]
            if (existing?.startedAt == line.epochSeconds && existing.lines.firstOrNull() == line.message) return
            closeNative(line.pid)
            openNative[line.pid] = OpenNative(line.epochSeconds, line.pid, line.uid, mutableListOf(line.message), line.epochSeconds)
            return
        }
        val anr = openAnr
        if (anr != null && anr.pid == line.pid && line.tag == "ActivityManager") {
            anr.lines += line.message
            anr.lastSeen = line.epochSeconds
            return
        }
        val native = openNative[line.pid]
        if (native != null && line.tag == "DEBUG") {
            native.lines += line.message
            native.lastSeen = line.epochSeconds
            if (line.message.contains(">>> ") && line.message.contains(" <<<")) {
                native.processPackage = line.message.substringAfter(">>> ").substringBefore(" <<<").trim()
            } else if (line.message.startsWith("signal ")) {
                native.signal = line.message.substringBefore(", code")
            }
            return
        }
        if (current != null && line.tag == "AndroidRuntime") {
            current.lines += line.message
            current.lastSeen = line.epochSeconds
            if (line.message.startsWith("Process: ")) {
                current.processPackage = line.message.removePrefix("Process: ").substringBefore(',').trim()
            } else if (line.message.contains("Exception") && !line.message.trim().startsWith("at ")) {
                current.exceptionClass = line.message.substringBefore(':').trim()
            } else if (line.message.trim().startsWith("at ") && current.applicationFrame == "unknown-frame") {
                current.applicationFrame = line.message.trim().removePrefix("at ").substringBefore('(')
            }
        }
    }

    fun flush(): List<IncidentOccurrenceRecord> {
        openJava.keys.toList().forEach(::closeJava)
        openNative.keys.toList().forEach(::closeNative)
        closeAnr()
        return emitted.toList()
    }

    fun snapshot(): List<IncidentOccurrenceRecord> {
        closeStale(latestTime)
        return emitted.toList()
    }

    private fun closeStale(now: Long) {
        openJava.values.filter { now - it.lastSeen > staleTimeoutSeconds }.map { it.pid }.forEach(::closeJava)
        openNative.values.filter { now - it.lastSeen > staleTimeoutSeconds }.map { it.pid }.forEach(::closeNative)
        openAnr?.let { if (now - it.lastSeen > staleTimeoutSeconds) closeAnr() }
    }

    private fun closeJava(pid: Int) {
        val current = openJava.remove(pid) ?: return
        val packages = attributedPackages(current.uid, current.processPackage)
        val signature = "java|${packages.sorted().joinToString(",")}|${current.exceptionClass}|${current.applicationFrame}"
        val (excerpt, truncated) = buildExcerptWithContext(current.lines)
        emit(IncidentOccurrenceRecord(
            type = IncidentType.JAVA,
            packages = packages,
            signature = signature,
            title = current.exceptionClass.substringAfterLast('.'),
            startedAt = current.startedAt,
            lastSeen = current.lastSeen,
            pid = current.pid,
            excerpt = excerpt,
            truncated = truncated,
        ))
    }

    private fun closeNative(pid: Int) {
        val current = openNative.remove(pid) ?: return
        val packages = attributedPackages(current.uid, current.processPackage)
        val signature = "native|${packages.sorted().joinToString(",")}|${current.signal}"
        val (excerpt, truncated) = buildExcerptWithContext(current.lines)
        emit(IncidentOccurrenceRecord(
            type = IncidentType.NATIVE,
            packages = packages,
            signature = signature,
            title = current.signal,
            startedAt = current.startedAt,
            lastSeen = current.lastSeen,
            pid = current.pid,
            excerpt = excerpt,
            truncated = truncated,
        ))
    }

    private fun closeAnr() {
        val current = openAnr ?: return
        openAnr = null
        val normalizedReason = current.reason
            .replace(Regex("0x[0-9a-fA-F]+"), "#")
            .replace(Regex("\\b\\d+\\b"), "#")
            .replace(Regex("\\s+"), " ")
            .trim()
        val signature = "anr|${current.processPackage}|$normalizedReason"
        val (excerpt, truncated) = buildExcerptWithContext(current.lines)
        emit(IncidentOccurrenceRecord(
            type = IncidentType.ANR,
            packages = setOf(current.processPackage),
            signature = signature,
            title = "ANR in ${current.processPackage}",
            startedAt = current.startedAt,
            lastSeen = current.lastSeen,
            pid = current.pid,
            excerpt = excerpt,
            truncated = truncated,
        ))
    }

    private fun boundedExcerpt(lines: List<String>): Pair<String, Boolean> {
        val marker = "[TRUNCATED]"
        val originalBytes = lines.sumOf { it.toByteArray(StandardCharsets.UTF_8).size + 1 }
        if (lines.size < 128 && originalBytes <= 65_536) return lines.joinToString("\n") to false
        val output = StringBuilder()
        var outputLines = 0
        for (line in lines) {
            if (outputLines >= 127) break
            val used = output.toString().toByteArray(StandardCharsets.UTF_8).size
            val separator = if (output.isEmpty()) 0 else 1
            val remaining = 65_536 - marker.toByteArray(StandardCharsets.UTF_8).size - 1 - used - separator
            if (remaining <= 0) break
            if (output.isNotEmpty()) output.append('\n')
            if (line.toByteArray(StandardCharsets.UTF_8).size <= remaining) {
                output.append(line)
            } else {
                output.append(utf8Prefix(line, remaining))
                break
            }
            outputLines++
        }
        output.append('\n').append(marker)
        return output.toString() to true
    }

    private fun buildExcerptWithContext(crashLines: List<String>): Pair<String, Boolean> {
        val (crashExcerpt, crashTruncated) = boundedExcerpt(crashLines)
        if (contextLines.isEmpty()) return crashExcerpt to crashTruncated

        val contextSnapshot = contextLines.toList()
        val crashBytes = crashExcerpt.toByteArray(StandardCharsets.UTF_8).size

        val separator = "--- CRASH ---\\n"
        val separatorBytes = separator.toByteArray(StandardCharsets.UTF_8).size

        val approxHeaderBytes = 60
        val availableForContext = 65_536 - approxHeaderBytes - separatorBytes - crashBytes
        if (availableForContext <= 0) return crashExcerpt to crashTruncated

        val selectedLines = mutableListOf<String>()
        var used = 0L
        for (i in contextSnapshot.indices.reversed()) {
            val (_, line) = contextSnapshot[i]
            val lineBytes = line.toByteArray(StandardCharsets.UTF_8).size + 1
            if (used + lineBytes > availableForContext) break
            selectedLines.add(0, line)
            used += lineBytes
        }

        if (selectedLines.isEmpty()) return crashExcerpt to crashTruncated

        val header = "--- PRECEDING LOGS (${selectedLines.size} lines) ---\n"

        val output = StringBuilder()
        output.append(header)
        selectedLines.forEach { output.append(it).append('\n') }
        output.append(separator)
        output.append(crashExcerpt)

        val result = output.toString()
        if (result.toByteArray(StandardCharsets.UTF_8).size > 65_536) {
            return crashExcerpt to crashTruncated
        }
        return result to true
    }

    private fun utf8Prefix(value: String, maxBytes: Int): String {
        val result = StringBuilder()
        var bytes = 0
        for (codePoint in value.codePoints().toArray()) {
            val text = String(Character.toChars(codePoint))
            val size = text.toByteArray(StandardCharsets.UTF_8).size
            if (bytes + size > maxBytes) break
            result.append(text)
            bytes += size
        }
        return result.toString()
    }

    private fun attributedPackages(uid: Int?, processPackage: String?): Set<String> {
        val fromUid = uid?.let(registry::packagesForUid).orEmpty()
        if (processPackage == null) return fromUid
        if (fromUid.isEmpty()) return setOf(processPackage)
        if (processPackage in fromUid) return setOf(processPackage)
        return fromUid + processPackage
    }

    private fun emit(record: IncidentOccurrenceRecord) {
        // Normalize whitespace and cap lengths so a hostile app cannot bloat the
        // signature index or the title with enormous class names or signals.
        val signature = record.signature.replace(WHITESPACE, " ").trim().take(256)
        val title = record.title.replace(WHITESPACE, " ").trim().take(120)
        val bounded = record.copy(signature = signature, title = title)
        val dedupeKey = "${bounded.signature}|${bounded.startedAt}|${bounded.pid}"
        if (!emittedKeys.add(dedupeKey)) return
        while (emittedKeys.size > 500) emittedKeys.remove(emittedKeys.first())
        emitted += bounded
        onOccurrence(bounded)
    }

    private companion object {
        val WHITESPACE = Regex("\\s+")
        const val MAX_CONTEXT_BYTES = 65_536L
    }
}
