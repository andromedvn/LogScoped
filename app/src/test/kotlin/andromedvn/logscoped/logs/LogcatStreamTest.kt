package andromedvn.logscoped.logs

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LogcatStreamTest {
    private class FakeProcess(stdout: String, stderr: String) : LogProcess {
        override val input: InputStream = ByteArrayInputStream(stdout.toByteArray())
        override val error: InputStream = ByteArrayInputStream(stderr.toByteArray())
        var destroyed = false
        override fun destroy() { destroyed = true }
    }

    @Test
    fun `decodes entries drains stderr flushes EOF and destroys on close`() {
        val process = FakeProcess(
            "1770000000.100 10241 10 20 E AndroidRuntime: FATAL EXCEPTION: main\n" +
                "    at example.hat.AppDatabase.migrate(AppDatabase.kt:42)\n" +
                "1770000000.200 10241 11 21 I HAT: next\n",
            "logcat warning",
        )
        val entries = mutableListOf<LogEntry>()
        val errors = mutableListOf<String>()
        val completed = CountDownLatch(1)
        val stream = LogcatStream(
            process = process,
            onEntry = entries::add,
            onError = errors::add,
            onComplete = { completed.countDown() },
        )

        stream.start()
        assertTrue(completed.await(2, TimeUnit.SECONDS))
        assertEquals(2, entries.size)
        assertTrue(entries[0].message.contains("AppDatabase.migrate"))
        assertEquals("next", entries[1].message)
        assertEquals(listOf("logcat warning"), errors)

        stream.close()
        assertTrue(process.destroyed)
    }
}
