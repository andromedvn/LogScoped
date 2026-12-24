package andromedvn.logscoped.access

import andromedvn.logscoped.logs.LogFilter
import andromedvn.logscoped.recordings.RecordingController
import andromedvn.logscoped.recordings.RecordingInfo
import andromedvn.logscoped.recordings.RecordingState
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CaptureNotificationPolicyTest {
    @Test
    fun `idle capture offers stop`() {
        val content = captureNotificationContent(CaptureState.RUNNING, emptyList())
        assertEquals("Stop", content.stopLabel)
        assertTrue(content.text.contains("Capturing per-app logs"))
        assertTrue(content.text.contains("0 KiB"))
    }

    @Test
    fun `one active recording says stop and save with its package`() {
        val content = captureNotificationContent(CaptureState.RUNNING, listOf(recording("example.hat", 2048)))
        assertEquals("Stop & save", content.stopLabel)
        assertTrue(content.text.contains("example.hat"))
        assertTrue(content.text.contains("2 KiB"))
    }

    @Test
    fun `global live recording is labeled live logs`() {
        val content = captureNotificationContent(
            CaptureState.RUNNING,
            listOf(recording(RecordingController.ALL_PACKAGES, 4096)),
        )
        assertTrue(content.text.contains("Live logs"))
        assertEquals("Stop & save", content.stopLabel)
    }

    @Test
    fun `multiple active recordings say stop all and save with total bytes`() {
        val content = captureNotificationContent(
            CaptureState.RUNNING,
            listOf(recording("example.hat", 2048), recording("example.chrome", 3072)),
        )
        assertEquals("Stop all & save", content.stopLabel)
        assertTrue(content.text.contains("2 apps"))
        assertTrue(content.text.contains("5 KiB"))
    }

    @Test
    fun `starting and error keep a plain stop action`() {
        assertEquals("Stop", captureNotificationContent(CaptureState.STARTING, emptyList()).stopLabel)
        assertEquals("Stop", captureNotificationContent(CaptureState.ERROR, emptyList()).stopLabel)
    }

    @Test
    fun `stopping has no second action`() {
        val content = captureNotificationContent(CaptureState.STOPPING, listOf(recording("example.hat", 1)))
        assertNull(content.stopLabel)
        assertEquals("Stopping log capture and saving recordings...", content.text)
    }

    @Test
    fun `stopped and idle have no stop action`() {
        assertNull(captureNotificationContent(CaptureState.STOPPED, emptyList()).stopLabel)
        assertNull(captureNotificationContent(CaptureState.IDLE, emptyList()).stopLabel)
    }

    private fun recording(packageName: String, bytes: Long) = RecordingInfo(
        id = packageName,
        packageName = packageName,
        path = Path.of("rec-" + packageName.replace("*", "global") + ".log"),
        startedAt = 1,
        endedAt = null,
        filter = LogFilter(),
        lineCount = 1,
        byteCount = bytes,
        state = RecordingState.RECORDING,
        reason = "recording",
    )
}
