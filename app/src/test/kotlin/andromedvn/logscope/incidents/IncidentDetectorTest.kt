package andromedvn.logscope.incidents

import andromedvn.logscope.apps.AppIdentity
import andromedvn.logscope.apps.PackageRegistry
import andromedvn.logscope.logs.LogEntry
import andromedvn.logscope.logs.LogLevel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IncidentDetectorTest {
    private fun entry(
        time: Long,
        pid: Int,
        tag: String,
        message: String,
        uid: Int? = 10241,
    ) = LogEntry(time, 0, uid, uid?.toString() ?: "unknown", pid, pid, LogLevel.ERROR, tag, message, message)

    private fun registry() = PackageRegistry().apply {
        replaceAll(listOf(AppIdentity("example.hat", 10241), AppIdentity("example.chrome", 10158)))
    }

    @Test
    fun `interleaved recurring Java failures share one signature and flush complete excerpts`() {
        val detector = IncidentDetector(registry())
        detector.accept(entry(1_000, 77, "AndroidRuntime", "FATAL EXCEPTION: main"))
        detector.accept(entry(1_100, 88, "AndroidRuntime", "FATAL EXCEPTION: worker"))
        detector.accept(entry(1_200, 77, "AndroidRuntime", "Process: example.hat, PID: 77"))
        detector.accept(entry(1_300, 88, "AndroidRuntime", "Process: example.hat, PID: 88"))
        detector.accept(entry(1_400, 77, "AndroidRuntime", "android.database.sqlite.SQLiteException: no such column: alpha"))
        detector.accept(entry(1_500, 88, "AndroidRuntime", "android.database.sqlite.SQLiteException: no such column: beta"))
        detector.accept(entry(1_600, 77, "AndroidRuntime", "at example.hat.AppDatabase.migrate(AppDatabase.kt:42)"))
        detector.accept(entry(1_700, 88, "AndroidRuntime", "at example.hat.AppDatabase.migrate(AppDatabase.kt:99)"))

        val records = detector.flush()
        assertEquals(2, records.size)
        assertEquals(1, records.map { it.signature }.toSet().size)
        assertEquals(setOf("example.hat"), records.first().packages)
        assertTrue(records.any { it.excerpt.contains("PID: 77") })
        assertTrue(records.any { it.excerpt.contains("PID: 88") })
        assertEquals(1_000, records.minOf { it.startedAt })
        assertEquals(1_700, records.maxOf { it.lastSeen })
    }

    @Test
    fun `detects native crashes and ANRs from system-originated lines`() {
        val detector = IncidentDetector(registry())
        detector.accept(entry(2_000, 1504, "ActivityManager", "ANR in example.hat (Input dispatching timed out)", uid = 1000))
        detector.accept(entry(2_050, 1504, "ActivityManager", "Reason: waiting for main thread", uid = 1000))
        detector.accept(entry(3_000, 555, "DEBUG", "*** *** *** *** ***", uid = null))
        detector.accept(entry(3_010, 555, "DEBUG", ">>> example.chrome <<<", uid = null))
        detector.accept(entry(3_020, 1504, "ActivityManager", "unrelated system line", uid = 1000))
        detector.accept(entry(3_030, 555, "DEBUG", "signal 11 (SIGSEGV), code 1 (SEGV_MAPERR), fault addr 0x0", uid = null))

        val records = detector.flush()
        val anr = records.single { it.type == IncidentType.ANR }
        val native = records.single { it.type == IncidentType.NATIVE }
        assertEquals(setOf("example.hat"), anr.packages)
        assertEquals(setOf("example.chrome"), native.packages)
        assertTrue(anr.excerpt.contains("waiting for main thread"))
        assertTrue(native.excerpt.contains("SIGSEGV"))
    }

    @Test
    fun `caps incident excerpts by lines and UTF8 bytes with an explicit marker`() {
        val detector = IncidentDetector(registry())
        detector.accept(entry(1_000, 77, "AndroidRuntime", "FATAL EXCEPTION: main"))
        detector.accept(entry(1_010, 77, "AndroidRuntime", "Process: example.hat, PID: 77"))
        detector.accept(entry(1_020, 77, "AndroidRuntime", "android.database.sqlite.SQLiteException: no such column"))
        repeat(150) { index ->
            detector.accept(entry(1_030 + index.toLong(), 77, "AndroidRuntime", "at example.hat.Deep.frame$index😀${"界".repeat(900)}"))
        }

        val occurrence = detector.flush().single()
        assertTrue(occurrence.excerpt.lines().size <= 128)
        assertTrue(occurrence.excerpt.toByteArray(Charsets.UTF_8).size <= 65_536)
        assertTrue(occurrence.truncated)
        assertTrue(occurrence.excerpt.endsWith("[TRUNCATED]"))
        assertTrue(!occurrence.excerpt.contains("�"))
    }

    @Test
    fun `closes stale open incidents without duplicating them at EOF`() {
        val detector = IncidentDetector(registry())
        detector.accept(entry(1_000, 77, "AndroidRuntime", "FATAL EXCEPTION: main"))
        detector.accept(entry(1_010, 77, "AndroidRuntime", "Process: example.hat, PID: 77"))
        detector.accept(entry(1_020, 77, "AndroidRuntime", "android.database.sqlite.SQLiteException: no such column"))
        detector.accept(entry(5_000, 1504, "ActivityManager", "unrelated later line", uid = 1000))

        val afterGap = detector.snapshot()
        assertEquals(1, afterGap.size)
        assertEquals(1_020, afterGap.single().lastSeen)
        assertEquals(afterGap, detector.flush())
    }

    @Test
    fun `normalizes volatile ANR process identifiers into one recurring signature`() {
        val detector = IncidentDetector(registry())
        detector.accept(entry(1_000, 1504, "ActivityManager", "ANR in example.hat (Input dispatching timed out (PID 123))", uid = 1000))
        detector.accept(entry(2_000, 1504, "ActivityManager", "ANR in example.hat (Input dispatching timed out (PID 456))", uid = 1000))
        val records = detector.flush()
        assertEquals(2, records.size)
        assertEquals(1, records.map { it.signature }.toSet().size)
        assertTrue(!records.first().signature.contains("123"))
        assertTrue(!records.last().signature.contains("456"))
    }

    @Test
    fun `never merges identical Java signatures from different apps`() {
        val detector = IncidentDetector(registry())
        detector.accept(entry(1_000, 77, "AndroidRuntime", "FATAL EXCEPTION: main", uid = 10241))
        detector.accept(entry(1_010, 77, "AndroidRuntime", "Process: example.hat, PID: 77", uid = 10241))
        detector.accept(entry(1_020, 77, "AndroidRuntime", "java.lang.IllegalStateException: bad", uid = 10241))
        detector.accept(entry(1_030, 77, "AndroidRuntime", "at shared.Utils.fail(Utils.kt:1)", uid = 10241))
        detector.accept(entry(2_000, 88, "AndroidRuntime", "FATAL EXCEPTION: main", uid = 10158))
        detector.accept(entry(2_010, 88, "AndroidRuntime", "Process: example.chrome, PID: 88", uid = 10158))
        detector.accept(entry(2_020, 88, "AndroidRuntime", "java.lang.IllegalStateException: bad", uid = 10158))
        detector.accept(entry(2_030, 88, "AndroidRuntime", "at shared.Utils.fail(Utils.kt:1)", uid = 10158))
        assertEquals(2, detector.flush().map { it.signature }.toSet().size)
    }

    @Test
    fun `deduplicates markers and keeps shared and conflicting attribution explicit`() {
        val registry = PackageRegistry().apply {
            replaceAll(listOf(
                AppIdentity("example.hat", 10241),
                AppIdentity("example.chrome", 10158),
                AppIdentity("example.shared.one", 10555),
                AppIdentity("example.shared.two", 10555),
            ))
        }
        val detector = IncidentDetector(registry)
        detector.accept(entry(1_000, 77, "AndroidRuntime", "FATAL EXCEPTION: main"))
        detector.accept(entry(1_000, 77, "AndroidRuntime", "FATAL EXCEPTION: main"))
        detector.accept(entry(1_010, 77, "AndroidRuntime", "Process: example.hat, PID: 77"))
        detector.accept(entry(1_020, 77, "AndroidRuntime", "android.database.sqlite.SQLiteException: bad"))
        detector.accept(entry(2_000, 99, "AndroidRuntime", "FATAL EXCEPTION: shared", uid = 10555))
        detector.accept(entry(2_010, 99, "AndroidRuntime", "java.lang.IllegalStateException: shared", uid = 10555))
        detector.accept(entry(3_000, 100, "AndroidRuntime", "FATAL EXCEPTION: conflict", uid = 10241))
        detector.accept(entry(3_010, 100, "AndroidRuntime", "Process: example.chrome, PID: 100", uid = 10241))
        detector.accept(entry(3_020, 100, "AndroidRuntime", "java.lang.NullPointerException", uid = 10241))

        val records = detector.flush()
        assertEquals(3, records.size)
        assertEquals(setOf("example.shared.one", "example.shared.two"), records.single { it.title == "IllegalStateException" }.packages)
        assertEquals(setOf("example.hat", "example.chrome"), records.single { it.title == "NullPointerException" }.packages)
        assertEquals(1, records.count { it.title == "SQLiteException" })
    }
}
