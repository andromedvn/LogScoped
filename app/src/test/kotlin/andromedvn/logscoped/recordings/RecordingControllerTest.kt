package andromedvn.logscoped.recordings

import andromedvn.logscoped.apps.AppIdentity
import andromedvn.logscoped.apps.PackageRegistry
import andromedvn.logscoped.logs.LogEntry
import andromedvn.logscoped.logs.LogFilter
import andromedvn.logscoped.logs.LogLevel
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

class RecordingControllerTest {
    @TempDir
    lateinit var temp: Path

    private fun entry(uid: Int, message: String, tag: String = "Sync", seconds: Long = 100) =
        LogEntry(seconds, 0, uid, uid.toString(), 10, 10, LogLevel.INFO, tag, message, message)

    private fun registry() = PackageRegistry().apply {
        replaceAll(listOf(AppIdentity("example.hat", 10241), AppIdentity("example.chrome", 10158)))
    }

    @Test
    fun `records only the selected app and filters then closes atomically`() {
        val controller = RecordingController(registry(), temp, now = { 1_000 })
        val filter = LogFilter(tag = "Sync")
        controller.start("example.hat", filter)
        controller.accept(entry(10241, "keep"))
        controller.accept(entry(10241, "drop", tag = "Other"))
        controller.accept(entry(10158, "other app"))

        val saved = controller.stop()
        assertEquals(RecordingState.SAVED, saved.state)
        assertEquals(1, saved.lineCount)
        assertEquals("keep", Files.readAllLines(saved.path).single())
        assertEquals("example.hat", saved.packageName)
        assertEquals(filter, saved.filter)
        assertEquals(filter, controller.listRecordings().single().filter)
        assertTrue(controller.activeRecording() == null)
    }

    @Test
    fun `enforces size and duration caps without exceeding the byte limit`() {
        val small = RecordingController(registry(), temp, now = { 1_000 }, maxBytes = 16)
        small.start("example.hat", LogFilter())
        small.accept(entry(10241, "x".repeat(100)))
        val limited = small.activeRecording() ?: small.listRecordings().single()
        assertEquals(RecordingState.PARTIAL, limited.state)
        assertTrue(limited.byteCount <= 16)
        assertTrue(String(Files.readAllBytes(limited.path)).contains("TRUNCATED"))

        var time = 1_000L
        val timed = RecordingController(registry(), temp, now = { time }, maxDurationMillis = 1_000)
        timed.start("example.hat", LogFilter())
        time = 2_100
        timed.accept(entry(10241, "last"))
        assertEquals("duration-limit", timed.listRecordings().single { it.id != limited.id }.reason)
    }

    @Test
    fun `recovers an interrupted part file and deletes recording artifacts`() {
        Files.write(temp.resolve("interrupted.part"), listOf("partial"), Charsets.UTF_8)
        val controller = RecordingController(registry(), temp, now = { 5_000 })
        val recovered = controller.recoverInterrupted().single()
        assertEquals(RecordingState.PARTIAL, recovered.state)
        assertEquals("interrupted", recovered.reason)
        assertEquals("partial", Files.readAllLines(recovered.path).single())
        assertTrue(controller.listRecordings().isNotEmpty())
        controller.deleteRecording(recovered.id)
        assertTrue(controller.listRecordings().isEmpty())
        assertTrue(!Files.exists(recovered.path))
    }

    @Test
    fun `interruption recovery preserves the selected app filter and start time`() {
        val filter = LogFilter(tag = "Sync", query = "migration")
        val firstProcess = RecordingController(registry(), temp, now = { 1_000 })
        firstProcess.start("example.hat", filter)
        firstProcess.accept(entry(10241, "migration kept"))

        val secondProcess = RecordingController(registry(), temp, now = { 5_000 })
        val recovered = secondProcess.recoverInterrupted().single()
        assertEquals("example.hat", recovered.packageName)
        assertEquals(filter, recovered.filter)
        assertEquals(1_000, recovered.startedAt)
        assertEquals(5_000, recovered.endedAt)
        assertEquals(1, recovered.lineCount)
        assertEquals(RecordingState.PARTIAL, recovered.state)
    }

    @Test
    fun `saved size follows the actual log when metadata is stale`() {
        val controller = RecordingController(registry(), temp, now = { 1_000 })
        controller.start("example.hat", LogFilter())
        controller.accept(entry(10241, "x".repeat(4_096)))
        val saved = controller.stop()
        val metadata = temp.resolve("${saved.id}.meta")
        val stale = Files.readAllLines(metadata).map { line ->
            if (line.startsWith("bytes\t")) "bytes\t0" else line
        }
        Files.write(metadata, stale, Charsets.UTF_8)

        val listed = controller.listRecordings().single()
        assertEquals(Files.size(saved.path), listed.byteCount)
        assertTrue(listed.byteCount > 0)
    }

    @Test
    fun `supports simultaneous app sessions with package specific stop and stop all`() {
        val controller = RecordingController(registry(), temp, now = { 1_000 })
        controller.start("example.hat", LogFilter())
        controller.start("example.chrome", LogFilter())
        assertEquals(setOf("example.hat", "example.chrome"), controller.activeRecordings().map { it.packageName }.toSet())
        assertEquals("example.hat", controller.activeRecording("example.hat")?.packageName)
        assertEquals("example.chrome", controller.activeRecording("example.chrome")?.packageName)

        controller.accept(entry(10241, "hat one"))
        controller.accept(entry(10158, "chrome one"))
        controller.accept(entry(10241, "hat two"))
        val savedHat = controller.stop("example.hat")
        assertEquals(2, savedHat.lineCount)
        assertEquals(RecordingState.SAVED, savedHat.state)
        assertTrue(controller.activeRecording("example.hat") == null)
        assertEquals(1, controller.activeRecording("example.chrome")?.lineCount)

        controller.accept(entry(10241, "late hat drop"))
        controller.accept(entry(10158, "chrome two"))
        val remaining = controller.stopAll()
        assertEquals(listOf("example.chrome"), remaining.map { it.packageName })
        assertEquals(2, remaining.single().lineCount)
        assertEquals(RecordingState.SAVED, remaining.single().state)
        assertTrue(controller.activeRecordings().isEmpty())
        assertEquals(emptyList(), controller.stopAll())
        assertEquals(2, controller.listRecordings().count { it.state == RecordingState.SAVED })
    }

    @Test
    fun `rejects a duplicate package without blocking another app session`() {
        val controller = RecordingController(registry(), temp, now = { 1_000 })
        controller.start("example.hat", LogFilter())
        assertFailsWith<IllegalStateException> {
            controller.start("example.hat", LogFilter())
        }
        controller.start("example.chrome", LogFilter())
        assertEquals(2, controller.activeRecordings().size)
        controller.stopAll()
    }

    @Test
    fun `recovers multiple interrupted sessions independently`() {
        val firstProcess = RecordingController(registry(), temp, now = { 1_000 })
        firstProcess.start("example.hat", LogFilter())
        firstProcess.start("example.chrome", LogFilter())
        firstProcess.accept(entry(10241, "hat buffered"))
        firstProcess.accept(entry(10158, "chrome buffered"))

        val secondProcess = RecordingController(registry(), temp, now = { 2_000 })
        val recovered = secondProcess.recoverInterrupted()
        assertEquals(setOf("example.hat", "example.chrome"), recovered.map { it.packageName }.toSet())
        assertTrue(recovered.all { it.state == RecordingState.PARTIAL && it.reason == "interrupted" })
        assertEquals(2, secondProcess.listRecordings().count { it.state == RecordingState.PARTIAL })
        secondProcess.accept(entry(10241, "not recorded after recovery"))
        assertTrue(secondProcess.activeRecordings().isEmpty())
    }

    @Test
    fun `stop all preserves a failed session and still saves the others`() {
        var time = 1_000L
        val controller = RecordingController(registry(), temp, now = { time })
        controller.start("example.chrome", LogFilter())
        time = 2_000
        val failed = controller.start("example.hat", LogFilter())
        Files.createDirectories(failed.path)
        Files.write(failed.path.resolve("blocker"), "occupied".toByteArray())

        assertFailsWith<Exception> { controller.stopAll() }
        assertTrue(controller.activeRecording("example.chrome") == null)
        assertEquals("example.hat", controller.activeRecording("example.hat")?.packageName)
        assertEquals(1, controller.listRecordings().count { it.packageName == "example.chrome" && it.state == RecordingState.SAVED })
    }

    @Test
    fun `default recording continues beyond the old thirty minute limit`() {
        var time = 1_000L
        val controller = RecordingController(registry(), temp, now = { time })
        controller.start("example.hat", LogFilter())
        time += 31L * 24 * 60 * 60 * 1_000
        controller.accept(entry(10241, "still recording"))
        assertEquals(1, controller.activeRecording("example.hat")?.lineCount)
        assertEquals(RecordingState.RECORDING, controller.activeRecording("example.hat")?.state)
        controller.stop("example.hat")
    }

    @Test
    fun `saveSnapshot stores buffered lines immediately and start seeds initial entries`() {
        val controller = RecordingController(registry(), temp, now = { 1_000 })
        val snap = controller.saveSnapshot(
            packageName = "example.hat",
            entries = listOf(entry(10241, "snap-1"), entry(10158, "drop-other")),
            filter = LogFilter(),
        )
        assertEquals(RecordingState.SAVED, snap.state)
        assertEquals("snapshot", snap.reason)
        assertEquals(1, snap.lineCount)

        controller.start(
            packageName = RecordingController.ALL_PACKAGES,
            filter = LogFilter(),
            initialEntries = listOf(entry(10241, "seed-1")),
        )
        controller.accept(entry(10158, "live-2"))
        val savedAll = controller.stop(RecordingController.ALL_PACKAGES)
        assertEquals(2, savedAll.lineCount)
        assertTrue(controller.totalBytesUsed() > 0L)
        controller.deleteAll()
        assertTrue(controller.listRecordings().isEmpty())
    }

    @Test
    fun `error and warning counts persist across listRecordings`() {
        val controller = RecordingController(registry(), temp, now = { 1_000 })
        controller.start("example.hat", LogFilter())
        controller.accept(entry(10241, "fine"))
        controller.accept(LogEntry(101, 0, 10241, "10241", 10, 10, LogLevel.WARNING, "Sync", "warned", "warned"))
        controller.accept(LogEntry(102, 0, 10241, "10241", 10, 10, LogLevel.ERROR, "Sync", "failed", "failed"))
        controller.accept(LogEntry(103, 0, 10241, "10241", 10, 10, LogLevel.ERROR, "Sync", "failed again", "failed again"))
        val saved = controller.stop()
        assertEquals(2, saved.errorCount)
        assertEquals(1, saved.warningCount)
        val listed = controller.listRecordings().single()
        assertEquals(2, listed.errorCount)
        assertEquals(1, listed.warningCount)
    }

    @Test
    fun `legacy metadata without count keys loads as unknown minus one`() {
        val controller = RecordingController(registry(), temp, now = { 1_000 })
        controller.start("example.hat", LogFilter())
        controller.accept(entry(10241, "keep"))
        val saved = controller.stop()
        val metadata = temp.resolve("${saved.id}.meta")
        val legacy = Files.readAllLines(metadata).filterNot { line ->
            line.startsWith("errorCount\t") || line.startsWith("warningCount\t")
        }
        Files.write(metadata, legacy, Charsets.UTF_8)

        val listed = controller.listRecordings().single()
        assertEquals(-1, listed.errorCount)
        assertEquals(-1, listed.warningCount)
    }
}
