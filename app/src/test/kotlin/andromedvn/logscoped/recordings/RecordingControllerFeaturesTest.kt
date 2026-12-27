package andromedvn.logscoped.recordings

import andromedvn.logscoped.apps.AppIdentity
import andromedvn.logscoped.apps.PackageRegistry
import andromedvn.logscoped.logs.LogEntry
import andromedvn.logscoped.logs.LogFilter
import andromedvn.logscoped.logs.LogLevel
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

class RecordingControllerFeaturesTest {
    @TempDir
    lateinit var temp: java.nio.file.Path

    private fun entry(uid: Int, message: String, tag: String = "Sync", seconds: Long = 100): LogEntry =
        LogEntry(seconds, 0, uid, uid.toString(), 10, 10, LogLevel.INFO, tag, message, message)

    private fun registry() = PackageRegistry().apply {
        replaceAll(listOf(AppIdentity("example.hat", 10241), AppIdentity("example.chrome", 10158)))
    }

    @Test
    fun `saveSnapshot recording has empty display name by default`() {
        val controller = RecordingController(registry(), temp, now = { 1_000 })
        val snap = controller.saveSnapshot(
            packageName = "example.hat",
            entries = listOf(entry(10241, "snap")),
            filter = LogFilter(),
        )
        assertEquals("", snap.displayName)
    }

    @Test
    fun `displayName round trips through metadata via rename`() {
        val controller = RecordingController(registry(), temp, now = { 1_000 })
        val snap = controller.saveSnapshot(
            packageName = "example.hat",
            entries = listOf(entry(10241, "snap")),
            filter = LogFilter(),
        )
        val renamed = controller.renameRecording(snap.id, "  My Log\nName\t\u0000 ")
        assertEquals("My Log Name", renamed.displayName)

        val listed = controller.listRecordings().single { it.id == snap.id }
        assertEquals("My Log Name", listed.displayName)

        val meta = Files.readAllLines(temp.resolve("${snap.id}.meta"), StandardCharsets.UTF_8)
        assertTrue(meta.any { it.startsWith("displayName\t") })
    }

    @Test
    fun `rename caps display name at 80 characters`() {
        val controller = RecordingController(registry(), temp, now = { 1_000 })
        val snap = controller.saveSnapshot(
            packageName = "example.hat",
            entries = listOf(entry(10241, "snap")),
            filter = LogFilter(),
        )
        val renamed = controller.renameRecording(snap.id, "x".repeat(200))
        assertEquals(80, renamed.displayName.length)
        assertEquals("x".repeat(80), renamed.displayName)
    }

    @Test
    fun `rename throws for unknown id`() {
        val controller = RecordingController(registry(), temp, now = { 1_000 })
        val snap = controller.saveSnapshot(
            packageName = "example.hat",
            entries = listOf(entry(10241, "snap")),
            filter = LogFilter(),
        )
        assertFailsWith<IllegalArgumentException> { controller.renameRecording("missing-id", "x") }
        assertEquals(snap.displayName, controller.listRecordings().single { it.id == snap.id }.displayName)
    }

    @Test
    fun `rename of active recording updates the active session too`() {
        val controller = RecordingController(registry(), temp, now = { 1_000 })
        controller.start("example.hat", LogFilter())
        controller.accept(entry(10241, "keep"))
        val active = controller.activeRecording("example.hat")!!
        val renamed = controller.renameRecording(active.id, "active name")
        assertEquals("active name", controller.activeRecording("example.hat")?.displayName)
        assertEquals("active name", renamed.displayName)
    }

    @Test
    fun `old meta file without displayName still loads`() {
        val id = "old-recording-id"
        Files.createDirectories(temp)
        Files.write(temp.resolve("$id.log"), listOf("line one", "line two"), Charsets.UTF_8)
        Files.write(temp.resolve("$id.meta"), listOf(
            "version=1",
            "id\t$id",
            "package\texample.hat",
            "startedAt\t1000",
            "endedAt\t2000",
            "lines\t2",
            "bytes\t18",
            "state\tSAVED",
            "reason\tsnapshot",
            "minimumLevel\tVERBOSE",
            "exactLevels\t",
            "tag\t",
            "query\t",
            "caseSensitive\tfalse",
            "fromEpochSeconds\t",
            "untilEpochSeconds\t",
        ), Charsets.UTF_8)

        val controller = RecordingController(registry(), temp, now = { 1_000 })
        val listed = controller.listRecordings().single { it.id == id }
        assertEquals("", listed.displayName)
        assertEquals("example.hat", listed.packageName)
        assertEquals(2, listed.lineCount)
        assertEquals(RecordingState.SAVED, listed.state)
    }

    @Test
    fun `appendMarkerLine appends to active single app recording and updates counts`() {
        val controller = RecordingController(registry(), temp, now = { 1_000 }, maxBytes = 10_000)
        controller.start("example.hat", LogFilter())
        controller.accept(entry(10241, "keep"))
        val before = controller.activeRecording("example.hat")!!

        val appended = controller.appendMarkerLine("example.hat", "BOOKMARK")
        assertEquals(1, appended)

        controller.stop("example.hat")
        val saved = controller.listRecordings().single { it.id == before.id }
        val lines = Files.readAllLines(saved.path, StandardCharsets.UTF_8)
        assertEquals(listOf("keep", "BOOKMARK"), lines)
        assertEquals(2, saved.lineCount)
        assertTrue(saved.byteCount > before.byteCount)
    }

    @Test
    fun `appendMarkerLine appends to matching active recordings including ALL_PACKAGES`() {
        val controller = RecordingController(registry(), temp, now = { 1_000 }, maxBytes = 10_000)
        controller.start(RecordingController.ALL_PACKAGES, LogFilter())
        controller.start("example.hat", LogFilter())
        controller.accept(entry(10241, "hat line"))
        controller.accept(entry(10158, "chrome line"))

        val appended = controller.appendMarkerLine("example.hat", "MARK")
        assertEquals(2, appended) // the example.hat session and the ALL_PACKAGES session

        controller.stopAll()
        val allPackages = controller.listRecordings().single { it.packageName == RecordingController.ALL_PACKAGES }
        val hat = controller.listRecordings().single { it.packageName == "example.hat" }
        assertEquals(listOf("hat line", "MARK"), Files.readAllLines(hat.path, StandardCharsets.UTF_8))
        assertEquals(listOf("hat line", "chrome line", "MARK"), Files.readAllLines(allPackages.path, StandardCharsets.UTF_8))
    }

    @Test
    fun `appendMarkerLine skips recordings with no byte budget left`() {
        val controller = RecordingController(registry(), temp, now = { 1_000 }, maxBytes = 100)
        controller.start("example.hat", LogFilter())
        controller.accept(entry(10241, "keep"))
        controller.setMaxBytes(5) // "keep\n" is exactly 5 bytes: nothing left
        val appended = controller.appendMarkerLine("example.hat", "BOOKMARK")
        assertEquals(0, appended)
        assertEquals(1, controller.activeRecording("example.hat")?.lineCount)
    }

    @Test
    fun `appendMarkerLine returns zero when no active recording matches`() {
        val controller = RecordingController(registry(), temp, now = { 1_000 })
        assertEquals(0, controller.appendMarkerLine("example.hat", "BOOKMARK"))
        controller.start("example.chrome", LogFilter())
        assertEquals(0, controller.appendMarkerLine("example.hat", "BOOKMARK"))
    }

    @Test
    fun `importRecording creates a saved recording with counts and sanitized display name`() {
        val controller = RecordingController(registry(), temp, now = { 1_000 }, maxBytes = 10_000)
        val bytes = "imported line 1\nimported line 2\n".toByteArray(StandardCharsets.UTF_8)
        val info = controller.importRecording(bytes, "  Imported \nName ")

        assertEquals(RecordingState.SAVED, info.state)
        assertEquals("imported", info.reason)
        assertEquals("Imported Name", info.displayName)
        assertEquals(2, info.lineCount)
        assertEquals(bytes.size.toLong(), info.byteCount)
        assertEquals(1_000L, info.startedAt)
        assertEquals(1_000L, info.endedAt)
        assertTrue(bytes.contentEquals(Files.readAllBytes(info.path)))

        val listed = controller.listRecordings().single()
        assertEquals("Imported Name", listed.displayName)
    }

    @Test
    fun `importRecording rejects empty input`() {
        val controller = RecordingController(registry(), temp, now = { 1_000 })
        assertFailsWith<IllegalArgumentException> { controller.importRecording(byteArrayOf(), "x") }
    }

    @Test
    fun `importRecording rejects oversized input`() {
        val controller = RecordingController(registry(), temp, now = { 1_000 }, maxBytes = 10)
        val oversized = ByteArray(11) { 65 }
        assertFailsWith<IllegalArgumentException> { controller.importRecording(oversized, "x") }
    }
}
