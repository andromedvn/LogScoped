package andromedvn.logscoped.recordings

import andromedvn.logscoped.apps.AppIdentity
import andromedvn.logscoped.apps.PackageRegistry
import andromedvn.logscoped.incidents.IncidentGroup
import andromedvn.logscoped.incidents.IncidentType
import andromedvn.logscoped.logs.LogFilter
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

class RecordingExporterTest {
    @TempDir
    lateinit var temp: Path

    @Test
    fun `exports plain logs and a versioned ZIP with optional device info`() {
        val registry = PackageRegistry().apply { replaceAll(listOf(AppIdentity("example.hat", 10241))) }
        val controller = RecordingController(registry, temp, now = { 1_000 })
        controller.start("example.hat", LogFilter())
        controller.accept(andromedvn.logscoped.logs.LogEntry(100, 0, 10241, "10241", 1, 1, andromedvn.logscoped.logs.LogLevel.INFO, "Tag", "keep", "keep"))
        val recording = controller.stop()
        val incident = IncidentGroup(
            signature = "java|example.hat|SQLiteException",
            type = IncidentType.JAVA,
            packages = setOf("example.hat"),
            title = "SQLiteException",
            firstSeen = 1_000,
            lastSeen = 2_000,
            occurrenceCount = 7,
            latestExcerpt = "stack line",
        )
        val plain = ByteArrayOutputStream()
        RecordingExporter.exportRecording(recording, plain)
        assertEquals("keep", plain.toString(Charsets.UTF_8).trim())

        val zipped = ByteArrayOutputStream()
        RecordingExporter.exportZip(recording, incident, "Test device\nAndroid 13", zipped)
        val entries = linkedMapOf<String, String>()
        ZipInputStream(zipped.toByteArray().inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
            }
        }
        assertEquals(setOf("manifest.json", "recording.log", "recording.meta", "incident.json", "excerpt.log", "device.txt"), entries.keys)
        assertTrue(entries.getValue("manifest.json").contains("\"formatVersion\":1"))
        assertTrue(entries.getValue("manifest.json").contains("\"includeDeviceInfo\":true"))
        assertTrue(entries.getValue("recording.log").contains("keep"))
        assertTrue(entries.getValue("incident.json").contains("\"occurrenceCount\":7"))
        assertTrue(entries.getValue("excerpt.log").contains("stack line"))
        assertTrue(entries.getValue("device.txt").contains("Android 13"))
    }

    @Test
    fun `escapes control characters in incident fields inside exported JSON`() {
        val incident = IncidentGroup(
            signature = "java\u0000|example.hat\u0007|SQLite\u000CException",
            type = IncidentType.JAVA,
            packages = setOf("example.hat"),
            title = "Bad\u0000Title\bHere",
            firstSeen = 1_000,
            lastSeen = 2_000,
            occurrenceCount = 1,
            latestExcerpt = "stack line",
        )
        val zipped = ByteArrayOutputStream()
        RecordingExporter.exportZip(null, incident, null, zipped)
        val entries = linkedMapOf<String, String>()
        ZipInputStream(zipped.toByteArray().inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
            }
        }
        val manifest = entries.getValue("manifest.json")
        val incidentJson = entries.getValue("incident.json")
        for (raw in listOf('\u0000', '\u0007', '\u000C', '\b')) {
            assertTrue(!manifest.contains(raw), "manifest.json contains raw control char U+${raw.code.toString(16)}")
            assertTrue(!incidentJson.contains(raw), "incident.json contains raw control char U+${raw.code.toString(16)}")
        }
        assertTrue(manifest.contains("\\u0000"))
        assertTrue(incidentJson.contains("\\u0007"))
        assertTrue(incidentJson.contains("\\b"))
        assertTrue(incidentJson.contains("\\f"))
    }
}
