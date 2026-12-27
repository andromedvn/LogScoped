package andromedvn.logscoped.utils

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PidChangeTrackerTest {

    @Test
    fun `same pid consecutive lines produce no marker`() {
        val t = PidChangeTracker()
        assertNull(t.observe("com.example", 100))
        assertNull(t.observe("com.example", 100))
        assertNull(t.observe("com.example", 100))
    }

    @Test
    fun `pid switch on same package returns marker`() {
        val t = PidChangeTracker()
        assertNull(t.observe("com.example", 100))
        assertEquals("Process PID changed: 100 -> 200", t.observe("com.example", 200))
    }

    @Test
    fun `interleave suppression old pid reappears within 2 lines`() {
        val t = PidChangeTracker()
        assertNull(t.observe("com.example", 100))
        assertEquals("Process PID changed: 100 -> 200", t.observe("com.example", 200))
        // old pid 100 reappears within last 2 observations -> suppressed
        assertNull(t.observe("com.example", 100))
    }

    @Test
    fun `package switch resets history`() {
        val t = PidChangeTracker()
        assertNull(t.observe("pkg.a", 100))
        assertNull(t.observe("pkg.b", 100)) // different package, same pid is fine (fresh per package)
        assertEquals("Process PID changed: 100 -> 200", t.observe("pkg.b", 200))
    }

    @Test
    fun `null package is treated as its own bucket`() {
        val t = PidChangeTracker()
        assertNull(t.observe(null, 100))
        assertEquals("Process PID changed: 100 -> 200", t.observe(null, 200))
    }
}
