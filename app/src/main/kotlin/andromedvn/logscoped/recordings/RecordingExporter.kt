package andromedvn.logscoped.recordings

import andromedvn.logscoped.incidents.IncidentGroup
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object RecordingExporter {
    fun exportRecording(recording: RecordingInfo, output: OutputStream, redactor: ((String) -> String)? = null) {
        if (redactor == null) {
            Files.newInputStream(recording.path).use { it.copyTo(output) }
            return
        }
        Files.newBufferedReader(recording.path, StandardCharsets.UTF_8).use { reader ->
            reader.lineSequence().forEach { line ->
                output.write((redactor(line) + "\n").toByteArray(StandardCharsets.UTF_8))
            }
        }
    }

    fun exportZip(
        recording: RecordingInfo?,
        incident: IncidentGroup?,
        deviceInfo: String?,
        output: OutputStream,
        redactor: ((String) -> String)? = null,
    ) {
        require(recording != null || incident != null) { "Nothing to export" }
        ZipOutputStream(output).use { zip ->
            val manifest = buildString {
                append("{\"formatVersion\":1")
                append(",\"includeDeviceInfo\":${deviceInfo != null}")
                recording?.let {
                    append(",\"recording\":{\"id\":${json(it.id)},\"packageName\":${json(it.packageName)},\"state\":${json(it.state.name)},\"reason\":${json(it.reason)},\"lineCount\":${it.lineCount},\"byteCount\":${it.byteCount}}")
                }
                incident?.let {
                    append(",\"incident\":{\"type\":${json(it.type.name)},\"signature\":${json(it.signature)},\"occurrenceCount\":${it.occurrenceCount}}")
                }
                append('}')
            }
            writeEntry(zip, "manifest.json", manifest)
            recording?.let {
                writeEntry(zip, "recording.log", redactFile(it.path, redactor))
                val metadata = it.path.resolveSibling("${it.id}.meta")
                if (Files.exists(metadata)) writeEntry(zip, "recording.meta", Files.readAllBytes(metadata).toString(StandardCharsets.UTF_8))
            }
            incident?.let {
                val json = "{\"type\":${json(it.type.name)},\"packages\":${json(it.packages.joinToString("|"))},\"title\":${json(it.title)},\"signature\":${json(it.signature)},\"firstSeen\":${it.firstSeen},\"lastSeen\":${it.lastSeen},\"occurrenceCount\":${it.occurrenceCount}}"
                writeEntry(zip, "incident.json", json)
                writeEntry(zip, "excerpt.log", redactText(it.latestExcerpt, redactor))
            }
            deviceInfo?.let { writeEntry(zip, "device.txt", it) }
        }
    }

    private fun redactFile(path: java.nio.file.Path, redactor: ((String) -> String)?): String {
        if (redactor == null) return Files.readAllBytes(path).toString(StandardCharsets.UTF_8)
        return Files.newBufferedReader(path, StandardCharsets.UTF_8).use { reader ->
            reader.lineSequence().joinToString("\n") { line -> redactor(line) }
        }
    }

    private fun redactText(content: String, redactor: ((String) -> String)?): String {
        if (redactor == null) return content
        return content.lineSequence().joinToString("\n") { line -> redactor(line) }
    }

    private fun writeEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(StandardCharsets.UTF_8))
        zip.closeEntry()
    }

    private fun writeEntry(zip: ZipOutputStream, name: String, content: ByteArray) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content)
        zip.closeEntry()
    }

    private fun json(value: String): String = buildString {
        append('"')
        value.forEach { char ->
            when (char) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (char.code < 0x20) {
                    append(String.format(java.util.Locale.ROOT, "\\u%04x", char.code))
                } else {
                    append(char)
                }
            }
        }
        append('"')
    }
}
