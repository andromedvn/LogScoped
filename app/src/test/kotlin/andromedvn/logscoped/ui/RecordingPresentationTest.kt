package andromedvn.logscoped.ui

import andromedvn.logscoped.apps.AppIdentity
import andromedvn.logscoped.logs.LogFilter
import andromedvn.logscoped.logs.LogLevel
import andromedvn.logscoped.recordings.RecordingInfo
import andromedvn.logscoped.recordings.RecordingState
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class RecordingPresentationTest {
    @Test
    fun `recording cards prefer the installed app label and keep package fallback`() {
        val info = info(RecordingState.SAVED, "completed")
        val apps = listOf(AppIdentity("com.zhiliaoapp.musically", 10289, "TikTok"))
        assertEquals("TikTok", recordingAppLabel(info, apps))
        assertEquals("com.zhiliaoapp.musically", recordingAppLabel(info, emptyList()))
    }

    @Test
    fun `recording reasons explain current and legacy states in plain language`() {
        assertEquals("Recording now", recordingReasonLabel(info(RecordingState.RECORDING, "recording")))
        assertEquals("Saved", recordingReasonLabel(info(RecordingState.SAVED, "completed")))
        assertEquals("Recovered after restart", recordingReasonLabel(info(RecordingState.PARTIAL, "interrupted")))
        assertEquals("Storage limit reached", recordingReasonLabel(info(RecordingState.PARTIAL, "size-limit")))
        assertEquals("Previous 30-minute limit", recordingReasonLabel(info(RecordingState.PARTIAL, "duration-limit")))
    }

    private fun info(state: RecordingState, reason: String) = RecordingInfo(
        id = "session-1",
        packageName = "com.zhiliaoapp.musically",
        filter = LogFilter(),
        startedAt = 1,
        endedAt = null,
        lineCount = 1_638,
        byteCount = 178_176,
        path = Path.of("session-1.log"),
        state = state,
        reason = reason,
    )

    @Test
    fun `formatRecordingFilter shows all levels when nothing is filtered`() {
        assertEquals("All levels", formatRecordingFilter(LogFilter()))
    }

    @Test
    fun `formatRecordingFilter renders minimum level, tag, query and case flag`() {
        val filter = LogFilter(minimumLevel = LogLevel.WARNING, tag = "OkHttp", query = "timeout", caseSensitive = true)
        assertEquals("W+ · tag:OkHttp · \"timeout\" · case", formatRecordingFilter(filter))
    }

    @Test
    fun `formatRecordingFilter renders exact levels in severity order`() {
        val filter = LogFilter(exactLevels = setOf(LogLevel.FATAL, LogLevel.WARNING, LogLevel.ERROR))
        assertEquals("W/E/F", formatRecordingFilter(filter))
    }

    @Test
    fun `formatRecordedWindow shows a single timestamp before the recording ends`() {
        val start = millis(2026, 11, 24, 10, 15, 30)
        assertEquals("Dec 24 · 10:15:30", formatRecordedWindow(start, null))
        assertEquals("Dec 24 · 10:15:30", formatRecordedWindow(start, start))
    }

    @Test
    fun `formatRecordedWindow renders same day and cross day windows`() {
        val start = millis(2026, 11, 24, 9, 0, 5)
        val sameDayEnd = millis(2026, 11, 24, 10, 30, 45)
        assertEquals("Dec 24 · 09:00:05 -> 10:30:45", formatRecordedWindow(start, sameDayEnd))
        val nextDayStart = millis(2026, 11, 23, 23, 58, 10)
        val nextDayEnd = millis(2026, 11, 24, 0, 1, 5)
        assertEquals("Dec 23 · 23:58:10 -> Dec 24 · 00:01:05", formatRecordedWindow(nextDayStart, nextDayEnd))
    }

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int): Long =
        java.util.Calendar.getInstance().apply {
            clear()
            set(year, month, day, hour, minute, second)
        }.timeInMillis
}
