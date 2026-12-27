package andromedvn.logscoped.access

import andromedvn.logscoped.logs.LogcatBuffer
import andromedvn.logscoped.logs.LogcatCommand
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class LogcatBufferTest {

    @Test
    fun `parseBuffers maps cli names case-insensitively`() {
        assertEquals(setOf(LogcatBuffer.MAIN, LogcatBuffer.SYSTEM, LogcatBuffer.CRASH),
            LogcatCommand.parseBuffers(emptySet()))
        assertEquals(setOf(LogcatBuffer.MAIN, LogcatBuffer.SYSTEM),
            LogcatCommand.parseBuffers(setOf("main", "SYSTEM")))
        // enum names are also accepted
        assertEquals(setOf(LogcatBuffer.EVENTS, LogcatBuffer.RADIO),
            LogcatCommand.parseBuffers(setOf("EVENTS", "Radio")))
        // unknown names are dropped; empty input falls back to MAIN+SYSTEM+CRASH
        assertEquals(setOf(LogcatBuffer.MAIN),
            LogcatCommand.parseBuffers(setOf("main", "bogus")))
        assertEquals(setOf(LogcatBuffer.MAIN, LogcatBuffer.SYSTEM, LogcatBuffer.CRASH),
            LogcatCommand.parseBuffers(setOf("nope", "also-nope")))
    }

    @Test
    fun `start(buffers) emits one -b per buffer in MAIN,SYSTEM,CRASH,EVENTS,RADIO order`() {
        assertEquals(
            listOf("logcat", "-v", "uid", "-v", "epoch", "-b", "main", "-b", "radio"),
            LogcatCommand.start(setOf(LogcatBuffer.MAIN, LogcatBuffer.RADIO)),
        )
        assertEquals(
            listOf("logcat", "-v", "uid", "-v", "epoch", "-b", "main", "-b", "system", "-b", "crash", "-b", "events", "-b", "radio"),
            LogcatCommand.start(LogcatCommand.DEFAULT_BUFFERS.plus(LogcatBuffer.EVENTS).plus(LogcatBuffer.RADIO)),
        )
    }

    @Test
    fun `start(buffers) only contains whitelisted cliNames`() {
        val whitelisted = LogcatBuffer::class.java.enumConstants.map { it.cliName }.toSet()
        val all = LogcatCommand.start(LogcatCommand.parseBuffers(setOf("main", "system", "crash", "events", "radio")))
        val dashBFollowers = all.zipWithNext().filter { it.first == "-b" }.map { it.second }
        assertEquals(listOf("main", "system", "crash", "events", "radio"), dashBFollowers)
        assertTrue(dashBFollowers.all { it in whitelisted })
    }

    @Test
    fun `start() with default buffers uses the MAIN SYSTEM CRASH whitelist`() {
        assertEquals(
            listOf("logcat", "-v", "uid", "-v", "epoch"),
            LogcatCommand.start(),
        )
        assertEquals(
            listOf("logcat", "-v", "uid", "-v", "epoch", "-b", "main", "-b", "system", "-b", "crash"),
            LogcatCommand.start(LogcatCommand.DEFAULT_BUFFERS),
        )
    }
}
