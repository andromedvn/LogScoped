package andromedvn.logscope.ui

import kotlin.math.abs
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SplashSequenceTest {
    @Test
    fun `lock-on is a short one-shot sequence`() {
        assertEquals(1_450L, SplashSequence.LOCK_ON.durationMs)
    }

    @Test
    fun `lock-on starts with no completed motion`() {
        val progress = SplashSequence.LOCK_ON.progressAt(0L)
        assertEquals(0f, progress.arcs)
        assertEquals(0f, progress.ticks)
        assertEquals(0f, progress.log)
        assertFalse(progress.complete)
    }

    @Test
    fun `lock-on rotates arcs before the log resolves`() {
        val progress = SplashSequence.LOCK_ON.progressAt(500L)
        assertTrue(progress.arcs > 0.5f)
        assertTrue(progress.ticks > 0f)
        assertEquals(0f, progress.log)
        assertFalse(progress.complete)
    }

    @Test
    fun `lock-on finishes with every part visible`() {
        val progress = SplashSequence.LOCK_ON.progressAt(SplashSequence.LOCK_ON.durationMs)
        assertEquals(1f, progress.arcs)
        assertEquals(1f, progress.ticks)
        assertEquals(1f, progress.log)
        assertTrue(progress.complete)
    }

    @Test
    fun `progress remains settled after completion`() {
        val progress = SplashSequence.LOCK_ON.progressAt(SplashSequence.LOCK_ON.durationMs + 1_000L)
        assertEquals(1f, progress.arcs)
        assertEquals(1f, progress.ticks)
        assertEquals(1f, progress.log)
        assertTrue(progress.complete)
    }

    @Test
    fun `reduced motion presents the finished icon immediately`() {
        val progress = SplashSequence.LOCK_ON.finished()
        assertEquals(1f, progress.arcs)
        assertEquals(1f, progress.ticks)
        assertEquals(1f, progress.log)
        assertTrue(progress.complete)
        assertEquals(0f, SplashSequence.LOCK_ON.rotationDegrees(progress))
    }

    @Test
    fun `arc rotation starts offset and settles at zero`() {
        val progress = SplashSequence.LOCK_ON.progressAt(0L)
        assertEquals(18f, SplashSequence.LOCK_ON.rotationDegrees(progress))
        assertEquals(0f, SplashSequence.LOCK_ON.rotationDegrees(SplashSequence.LOCK_ON.progressAt(650L)))
    }

    @Test
    fun `lock-on geometry uses the selected P1 translation`() {
        val geometry = SplashGeometry.P1_W1
        assertEquals(2f, geometry.logTranslateDp.x)
        assertEquals(-2f, geometry.logTranslateDp.y)
        assertEquals(6.6f, geometry.arcStrokeDp)
        assertEquals(4.4f, geometry.tickStrokeDp)
        assertEquals(5.5f, geometry.logStrokeDp)
        assertTrue(abs(geometry.opticalScale - 0.70f) < 0.001f)
    }
}
