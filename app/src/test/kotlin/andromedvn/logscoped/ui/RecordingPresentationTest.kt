package andromedvn.logscoped.ui

import andromedvn.logscoped.apps.AppIdentity
import andromedvn.logscoped.logs.LogFilter
import andromedvn.logscoped.logs.LogLevel
import andromedvn.logscoped.recordings.RecordingInfo
import andromedvn.logscoped.recordings.RecordingState
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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

    private fun infoAt(state: RecordingState, reason: String, startedAt: Long) = info(state, reason).copy(startedAt = startedAt)

    @Test
    fun `saved sections label today yesterday and older days and pin recordings on top`() {
        val now = millis(2026, 11, 26, 9, 0, 0)
        val today = millis(2026, 11, 26, 8, 15, 0)
        val yesterday = millis(2026, 11, 25, 22, 3, 0)
        val older = millis(2026, 11, 23, 19, 45, 0)
        val recording = infoAt(RecordingState.RECORDING, "recording", today)

        assertEquals("RECORDING", savedSectionFor(recording, now).label)
        assertEquals("TODAY", savedSectionFor(infoAt(RecordingState.SAVED, "completed", today), now).label)
        assertEquals("YESTERDAY", savedSectionFor(infoAt(RecordingState.SAVED, "completed", yesterday), now).label)
        assertEquals("DEC 23", savedSectionFor(infoAt(RecordingState.SAVED, "completed", older), now).label)
        assertTrue(savedSectionFor(recording, now).sortKey < savedSectionFor(infoAt(RecordingState.SAVED, "completed", today), now).sortKey)
    }

    @Test
    fun `collapsed windows drop the date prefix and keep time ranges`() {
        val start = millis(2026, 11, 24, 9, 0, 5)
        val sameDayEnd = millis(2026, 11, 24, 10, 30, 45)
        assertEquals("09:00:05", formatCollapsedWindow(start, null))
        assertEquals("09:00:05 -> 10:30:45", formatCollapsedWindow(start, sameDayEnd))
        assertEquals("09:00:05", formatTimeOfDay(start))
    }

    @Test
    fun `saved summary shows lines only for legacy counts`() {
        assertEquals("1,638 lines", formatSavedSummary(1_638, -1, -1, null, "completed", LogFilter()))
    }

    @Test
    fun `saved summary reads zero errors for a known clean recording`() {
        assertEquals("120 lines · 0 err", formatSavedSummary(120, 0, 0, null, "completed", LogFilter()))
    }

    @Test
    fun `saved summary explains empty recordings as no logs`() {
        assertEquals("0 lines · No logs", formatSavedSummary(0, 0, 0, null, "completed", LogFilter()))
        assertEquals("0 lines · Snapshot · No logs", formatSavedSummary(0, 0, 0, null, "snapshot", LogFilter()))
    }

    @Test
    fun `saved summary appends error and warning counts when above zero`() {
        assertEquals("120 lines · 3 err · 5 warn", formatSavedSummary(120, 3, 5, null, "completed", LogFilter()))
        assertEquals("50 lines · 2 warn", formatSavedSummary(50, 0, 2, null, "completed", LogFilter()))
    }

    @Test
    fun `saved summary appends duration before tallies and filter`() {
        assertEquals("120 lines · 4m 10s · 0 err", formatSavedSummary(120, 0, 0, "4m 10s", "completed", LogFilter()))
        assertEquals("120 lines · 4m 10s · 3 err · W+", formatSavedSummary(120, 3, 0, "4m 10s", "completed", LogFilter(minimumLevel = LogLevel.WARNING)))
    }

    @Test
    fun `saved summary labels notable reasons`() {
        assertEquals("184 lines · 1:22:36 · Interrupted · 2 err", formatSavedSummary(184, 2, 0, "1:22:36", "interrupted", LogFilter()))
        assertEquals("900 lines · Cap hit", formatSavedSummary(900, -1, -1, null, "size-limit", LogFilter()))
        assertEquals("900 lines · Cap hit", formatSavedSummary(900, -1, -1, null, "duration-limit", LogFilter()))
        assertEquals("75 lines · Imported · 1 err", formatSavedSummary(75, 1, 0, null, "imported", LogFilter()))
        assertEquals("0 lines · Snapshot · No logs", formatSavedSummary(0, 0, 0, null, "snapshot", LogFilter()))
    }

    @Test
    fun `saved summary hides the all levels filter text`() {
        assertEquals("120 lines", formatSavedSummary(120, -1, -1, null, "completed", LogFilter()))
        assertEquals("120 lines · tag:OkHttp", formatSavedSummary(120, -1, -1, null, "completed", LogFilter(tag = "OkHttp")))
    }
}
