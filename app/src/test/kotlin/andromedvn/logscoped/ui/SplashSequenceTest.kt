package andromedvn.logscoped.ui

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
    fun `lock-on finishes with every part visible`() {
        val frame = SplashSequence.LOCK_ON.frameAt(SplashSequence.LOCK_ON.durationMs)
        assertTrue(frame.arcs.all { it.opacity == 1f && it.rotationDegrees == 0f })
        assertTrue(frame.ticks.all { it.opacity == 1f && it.contraction == 1f })
        assertTrue(frame.logParts.all { it == 1f })
        assertTrue(frame.complete)
    }

    @Test
    fun `progress remains settled after completion`() {
        val frame = SplashSequence.LOCK_ON.frameAt(SplashSequence.LOCK_ON.durationMs + 1_000L)
        assertTrue(frame.arcs.all { it.opacity == 1f && it.rotationDegrees == 0f })
        assertTrue(frame.ticks.all { it.opacity == 1f && it.contraction == 1f })
        assertTrue(frame.logParts.all { it == 1f })
        assertTrue(frame.complete)
    }

    @Test
    fun `lock-on geometry uses the selected P1 translation`() {
        val geometry = SplashGeometry.P1_W1
        assertEquals(2f, geometry.logTranslateDp.x)
        assertEquals(-2f, geometry.logTranslateDp.y)
        assertEquals(6.6f, geometry.arcStrokeDp)
        assertEquals(4.4f, geometry.tickStrokeDp)
        assertEquals(5.5f, geometry.logStrokeDp)
    }

    @Test
    fun `splash uses HAT canvas size and display scale`() {
        val geometry = SplashGeometry.P1_W1
        assertEquals(124f, geometry.canvasDp)
        assertEquals(1.6f, geometry.displayScale)
    }

    @Test
    fun `final splash artwork matches HAT splash width`() {
        val geometry = SplashGeometry.P1_W1
        assertTrue(abs(geometry.finalContentWidthDp - 91.2f) < 0.2f)
    }

    @Test
    fun `lock-on frame starts invisible with alternating arc offsets`() {
        val frame = SplashSequence.LOCK_ON.frameAt(0L)
        assertEquals(listOf(-18f, 18f, -18f, 18f), frame.arcs.map { it.rotationDegrees })
        assertTrue(frame.arcs.all { it.opacity == 0f })
        assertTrue(frame.ticks.all { it.opacity == 0f && it.contraction == 0f })
        assertTrue(frame.logParts.all { it == 0f })
        assertFalse(frame.complete)
    }

    @Test
    fun `lock-on arcs fade in staggered order`() {
        val frame = SplashSequence.LOCK_ON.frameAt(200L)
        val opacities = frame.arcs.map { it.opacity }
        assertTrue(opacities[0] > opacities[1])
        assertTrue(opacities[1] > opacities[2])
        assertTrue(opacities[2] > opacities[3])
    }

    @Test
    fun `lock-on ticks contract in staggered order`() {
        val frame = SplashSequence.LOCK_ON.frameAt(500L)
        val contractions = frame.ticks.map { it.contraction }
        assertTrue(contractions[0] > 0.8f)
        assertTrue(contractions[3] < 0.5f)
        assertEquals(contractions.sortedDescending(), contractions)
    }

    @Test
    fun `lock-on draws L then o then g parts`() {
        val early = SplashSequence.LOCK_ON.frameAt(900L)
        assertTrue(early.logParts[0] > 0.9f)
        assertTrue(early.logParts[1] > 0.65f)
        assertEquals(0f, early.logParts[2])
        assertEquals(0f, early.logParts[3])

        val late = SplashSequence.LOCK_ON.frameAt(1_150L)
        assertEquals(1f, late.logParts[1])
        assertTrue(late.logParts[2] > 0.9f)
        assertTrue(late.logParts[3] > 0.5f)
        assertFalse(late.complete)
    }

    @Test
    fun `finished lock-on frame is the settled icon`() {
        val frame = SplashSequence.LOCK_ON.finishedFrame()
        assertTrue(frame.arcs.all { it.opacity == 1f && it.rotationDegrees == 0f })
        assertTrue(frame.ticks.all { it.opacity == 1f && it.contraction == 1f })
        assertTrue(frame.logParts.all { it == 1f })
        assertTrue(frame.complete)
    }
}
