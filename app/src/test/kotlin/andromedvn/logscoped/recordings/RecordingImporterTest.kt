package andromedvn.logscoped.recordings

import andromedvn.logscoped.apps.AppIdentity
import andromedvn.logscoped.apps.PackageRegistry
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

class RecordingImporterTest {
    @TempDir
    lateinit var temp: java.nio.file.Path

    private fun registry() = PackageRegistry().apply {
        replaceAll(listOf(AppIdentity("example.hat", 10241)))
    }

    private fun now() = 1_700_000_000L

    private fun importer(
        maxBytes: Long = RecordingImporter.MAX_IMPORT_BYTES,
        maxEntries: Int = RecordingImporter.MAX_ZIP_ENTRIES,
    ): RecordingImporter {
        val controller = RecordingController(
            registry = registry(),
            directory = temp.resolve("recordings"),
            now = { now() },
            maxBytes = maxBytes,
        )
        return RecordingImporter(controller, temp.resolve("recordings"), { now() }, maxBytes, maxEntries)
    }

    private fun fixture(
        maxBytes: Long = RecordingImporter.MAX_IMPORT_BYTES,
        maxEntries: Int = RecordingImporter.MAX_ZIP_ENTRIES,
    ): Pair<RecordingController, RecordingImporter> {
        val controller = RecordingController(
            registry = registry(),
            directory = temp.resolve("recordings"),
            now = { now() },
            maxBytes = maxBytes,
        )
        return controller to RecordingImporter(controller, temp.resolve("recordings"), { now() }, maxBytes, maxEntries)
    }

    private fun zipOf(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name, content) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    @Test
    fun `importBytes stores bytes as a saved recording`() {
        val (controller, importer) = fixture()
        val bytes = "line one\nline two\n".toByteArray(StandardCharsets.UTF_8)

        val info = importer.importBytes(bytes, "My Import")

        assertEquals("My Import", info.displayName)
        assertEquals(2, info.lineCount)
        assertEquals(bytes.size.toLong(), info.byteCount)
        assertEquals(RecordingState.SAVED, info.state)
        assertEquals("imported", info.reason)
        assertTrue(bytes.contentEquals(Files.readAllBytes(info.path)))
        assertEquals(1, controller.listRecordings().size)
    }

    @Test
    fun `importBytes rejects empty input`() {
        val importer = importer()
        assertFailsWith<IllegalArgumentException> { importer.importBytes(byteArrayOf(), "x") }
    }

    @Test
    fun `importBytes rejects input over the cap`() {
        val importer = importer(maxBytes = 100)
        val oversized = ByteArray(101) { 65 }
        assertFailsWith<IllegalArgumentException> { importer.importBytes(oversized, "x") }
    }

    @Test
    fun `importZip prefers recording dot log then excerpt dot log then first text entry`() {
        val importer = importer()
        val zip = zipOf(
            "other.txt" to "txt content\n".toByteArray(StandardCharsets.UTF_8),
            "recording.log" to "log content\n".toByteArray(StandardCharsets.UTF_8),
            "excerpt.log" to "excerpt\n".toByteArray(StandardCharsets.UTF_8),
        )

        val info = importer.importZip(zip, "Zipped")

        assertEquals("log content\n", String(Files.readAllBytes(info.path), StandardCharsets.UTF_8))
        assertEquals(1, info.lineCount)
        assertEquals("Zipped", info.displayName)
    }

    @Test
    fun `importZip falls back to excerpt dot log when recording dot log is absent`() {
        val importer = importer()
        val zip = zipOf(
            "notes.txt" to "notes\n".toByteArray(StandardCharsets.UTF_8),
            "excerpt.log" to "excerpt\n".toByteArray(StandardCharsets.UTF_8),
        )

        val info = importer.importZip(zip, "Zipped")

        assertEquals("excerpt\n", String(Files.readAllBytes(info.path), StandardCharsets.UTF_8))
    }

    @Test
    fun `importZip rejects more than 16 entries`() {
        val importer = importer()
        val entries = (1..17).map { i ->
            "file$i.txt" to ("content$i\n".toByteArray(StandardCharsets.UTF_8))
        }
        val zip = zipOf(*entries.toTypedArray())
        assertFailsWith<IllegalArgumentException> { importer.importZip(zip, "x") }
    }

    @Test
    fun `importZip rejects zip slip entry names`() {
        val importer = importer()
        val zip = zipOf(
            "../../evil.log" to "bad\n".toByteArray(StandardCharsets.UTF_8),
            "recording.log" to "good\n".toByteArray(StandardCharsets.UTF_8),
        )
        assertFailsWith<IllegalArgumentException> { importer.importZip(zip, "x") }

        val absolute = zipOf("/etc/evil.log" to "bad\n".toByteArray(StandardCharsets.UTF_8))
        assertFailsWith<IllegalArgumentException> { importer.importZip(absolute, "x") }
    }

    @Test
    fun `importZip rejects uncompressed size bomb while compressed small`() {
        val importer = importer(maxBytes = 100)
        val bomb = ByteArray(1000) { 0 } // highly compressible: small on disk, large when read
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("small.zip"))
            zip.write(bomb)
            zip.closeEntry()
        }
        assertFailsWith<IllegalArgumentException> { importer.importZip(out.toByteArray(), "x") }
    }

    @Test
    fun `importZip rejects no usable entry and empty input`() {
        val importer = importer()
        val noLog = zipOf("readme.md" to "hello\n".toByteArray(StandardCharsets.UTF_8))
        assertFailsWith<IllegalArgumentException> { importer.importZip(noLog, "x") }
        assertFailsWith<IllegalArgumentException> { importer.importZip(byteArrayOf(), "x") }
    }

    @Test
    fun `importStream handles plain and zip streams`() {
        val importer = importer()
        val plain = "stream line\n".toByteArray(StandardCharsets.UTF_8)
        val plainInfo = importer.importStream(ByteArrayInputStream(plain), "s", isZip = false)
        assertEquals(1, plainInfo.lineCount)
        assertEquals("stream line\n", String(Files.readAllBytes(plainInfo.path), StandardCharsets.UTF_8))

        val zip = zipOf("recording.log" to "zipped stream\n".toByteArray(StandardCharsets.UTF_8))
        val zipInfo = importer.importStream(ByteArrayInputStream(zip), "s", isZip = true)
        assertEquals(1, zipInfo.lineCount)
        assertEquals("zipped stream\n", String(Files.readAllBytes(zipInfo.path), StandardCharsets.UTF_8))
    }
}
