package andromedvn.logscoped.ui

import andromedvn.logscoped.logs.LogFilter
import andromedvn.logscoped.recordings.RecordingInfo
import andromedvn.logscoped.recordings.RecordingState
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class SavedOrderingTest {
    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int): Long =
        java.util.Calendar.getInstance().apply {
            clear()
            set(year, month, day, hour, minute, second)
        }.timeInMillis

    private fun info(id: String, startedAt: Long, byteCount: Long = 1_000, state: RecordingState = RecordingState.SAVED) =
        RecordingInfo(
            id = id,
            packageName = "com.example.$id",
            filter = LogFilter(),
            startedAt = startedAt,
            endedAt = if (state == RecordingState.RECORDING) null else startedAt + 60_000,
            lineCount = 100,
            byteCount = byteCount,
            path = Path.of("$id.log"),
            state = state,
            reason = if (state == RecordingState.RECORDING) "recording" else "completed",
        )

    @Test
    fun `newest groups today before yesterday before older days`() {
        val now = millis(2026, 11, 26, 9, 0, 0)
        val today = info("t", millis(2026, 11, 26, 8, 0, 0))
        val yesterday = info("y", millis(2026, 11, 25, 22, 0, 0))
        val older = info("o", millis(2026, 11, 23, 19, 0, 0))

        val sections = buildSavedSections(listOf(older, yesterday, today), SavedSortOrder.NEWEST, now)

        assertEquals(listOf("TODAY", "YESTERDAY", "DEC 23"), sections.map { it.first.label })
        assertEquals(listOf("t"), sections[0].second.map { it.id })
    }

    @Test
    fun `oldest reverses day order and sorts within days ascending`() {
        val now = millis(2026, 11, 26, 9, 0, 0)
        val lateToday = info("t2", millis(2026, 11, 26, 8, 0, 0))
        val earlyToday = info("t1", millis(2026, 11, 26, 7, 0, 0))
        val older = info("o", millis(2026, 11, 23, 19, 0, 0))

        val sections = buildSavedSections(listOf(lateToday, older, earlyToday), SavedSortOrder.OLDEST, now)

        assertEquals(listOf("DEC 23", "TODAY"), sections.map { it.first.label })
        assertEquals(listOf("o"), sections[0].second.map { it.id })
        assertEquals(listOf("t1", "t2"), sections[1].second.map { it.id })
    }

    @Test
    fun `largest uses one section sorted by size descending`() {
        val now = millis(2026, 11, 26, 9, 0, 0)
        val small = info("s", millis(2026, 11, 26, 8, 0, 0), byteCount = 100)
        val big = info("b", millis(2026, 11, 20, 8, 0, 0), byteCount = 9_000)

        val sections = buildSavedSections(listOf(small, big), SavedSortOrder.LARGEST, now)

        assertEquals(listOf("LARGEST FIRST"), sections.map { it.first.label })
        assertEquals(listOf("b", "s"), sections[0].second.map { it.id })
    }

    @Test
    fun `active recordings always pin above every sort order`() {
        val now = millis(2026, 11, 26, 9, 0, 0)
        val active = info("live", millis(2026, 11, 26, 8, 30, 0), state = RecordingState.RECORDING)
        val today = info("t", millis(2026, 11, 26, 8, 0, 0))

        for (order in SavedSortOrder.entries) {
            val sections = buildSavedSections(listOf(today, active), order, now)
            assertEquals("RECORDING", sections.first().first.label, "order $order")
            assertEquals(listOf("live"), sections.first().second.map { it.id })
        }
    }
}
