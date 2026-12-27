package andromedvn.logscoped.recordings

import andromedvn.logscoped.logs.LogFilter
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import java.util.zip.ZipInputStream

/**
 * Imports external log files (.log, .txt, .zip) into [RecordingController].
 *
 * All guards are in-memory: nothing is ever written to disk using an entry name, so zip-slip is
 * impossible by construction. Entry names are still validated and rejected when they contain
 * `..` segments or are absolute.
 */
class RecordingImporter(
    private val controller: RecordingController,
    private val filesDir: Path,
    private val now: () -> Long,
    private val maxImportBytes: Long = MAX_IMPORT_BYTES,
    private val maxZipEntries: Int = MAX_ZIP_ENTRIES,
) {
    companion object {
        const val MAX_IMPORT_BYTES = 64L * 1024 * 1024
        const val MAX_ZIP_ENTRIES = 16
    }

    fun importBytes(bytes: ByteArray, suggestedName: String): RecordingInfo {
        if (bytes.isEmpty()) throw IllegalArgumentException("Cannot import empty input")
        if (bytes.size > maxImportBytes) {
            throw IllegalArgumentException("Input exceeds import cap of $maxImportBytes bytes: ${bytes.size}")
        }
        return controller.importRecording(bytes, suggestedName)
    }

    fun importZip(bytes: ByteArray, suggestedName: String): RecordingInfo {
        if (bytes.isEmpty()) throw IllegalArgumentException("Cannot import empty zip input")
        val entries = mutableListOf<Pair<String, ByteArray>>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var count = 0
            var uncompressed = 0L
            while (true) {
                val entry = zip.nextEntry ?: break
                count++
                if (count > maxZipEntries) {
                    throw IllegalArgumentException("Too many zip entries: $count > $maxZipEntries")
                }
                validateEntryName(entry.name)
                val content = zip.readBytes()
                uncompressed += content.size
                if (uncompressed > maxImportBytes) {
                    throw IllegalArgumentException(
                        "Zip uncompressed size exceeds import cap of $maxImportBytes bytes",
                    )
                }
                entries += entry.name to content
            }
        }
        val chosen = selectEntry(entries)
            ?: throw IllegalArgumentException("No usable .log or .txt entry in zip")
        return importBytes(chosen.second, suggestedName)
    }

    fun importStream(input: InputStream, suggestedName: String, isZip: Boolean): RecordingInfo {
        val bytes = input.readBytes()
        return if (isZip) importZip(bytes, suggestedName) else importBytes(bytes, suggestedName)
    }

    private fun validateEntryName(name: String) {
        if (name.isBlank()) {
            throw IllegalArgumentException("Zip entry has a blank name")
        }
        val normalized = name.replace("\\", "/")
        if (normalized.startsWith("/")) {
            throw IllegalArgumentException("Zip entry has an absolute path: $name")
        }
        if (normalized.split('/').any { it == ".." }) {
            throw IllegalArgumentException("Zip entry contains a path-traversal segment: $name")
        }
    }

    private fun selectEntry(entries: List<Pair<String, ByteArray>>): Pair<String, ByteArray>? {
        val segmentOf = { entry: Pair<String, ByteArray> ->
            entry.first.replace("\\", "/").substringAfterLast('/')
        }
        return entries.firstOrNull { segmentOf(it) == "recording.log" }
            ?: entries.firstOrNull { segmentOf(it) == "excerpt.log" }
            ?: entries.firstOrNull { segmentOf(it).endsWith(".log") || segmentOf(it).endsWith(".txt") }
    }
}
