package andromedvn.logscope.recordings

import andromedvn.logscope.apps.AppIdentity
import andromedvn.logscope.apps.PackageRegistry
import andromedvn.logscope.logs.LogEntry
import andromedvn.logscope.logs.LogFilter
import andromedvn.logscope.logs.LogLevel
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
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
}
