package andromedvn.logscoped.utils

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class NoiseSignalDetectorTest {

    private val baseMillis = 1_700_000_000_000L
    private val window = 60_000L

    private fun detector() = NoiseSignalDetector(windowMillis = window, repeatThreshold = 20, maxSignatures = 500)

    @Test
    fun `20 repeating errors in 60s fire a REPEATING_ERROR notice`() {
        val d = detector()
        repeat(20) { d.observe(baseMillis + it * 1000, "Network", "attempt 1", isError = true) }
        val notices = d.notices(baseMillis + 20_000)
        assertEquals(listOf(NoiseNotice("Network", 20, NoiseKind.REPEATING_ERROR)), notices)
    }

    @Test
    fun `19 repeating errors do not fire`() {
        val d = detector()
        repeat(19) { d.observe(baseMillis + it * 1000, "Network", "attempt 1", isError = true) }
        assertEquals(emptyList(), d.notices(baseMillis + 20_000))
    }

    @Test
    fun `different digits collapse to the same signature and count together`() {
        val d = detector()
        repeat(10) { d.observe(baseMillis + it * 1000, "Network", "attempt 1", isError = true) }
        repeat(10) { d.observe(baseMillis + 10_000 + it * 1000, "Network", "attempt 999", isError = true) }
        val notices = d.notices(baseMillis + 30_000)
        assertEquals(listOf(NoiseNotice("Network", 20, NoiseKind.REPEATING_ERROR)), notices)
    }

    @Test
    fun `non-error lines do not count toward repeating errors`() {
        val d = detector()
        repeat(20) { d.observe(baseMillis + it * 1000, "Network", "attempt 1", isError = false) }
        assertEquals(emptyList(), d.notices(baseMillis + 20_000))
    }

    @Test
    fun `window expiry stops a notice firing`() {
        val d = detector()
        repeat(20) { d.observe(baseMillis + it * 1000, "Network", "attempt 1", isError = true) }
        // advance beyond the 60s window: earliest obs pruned, count drops below threshold
        val late = baseMillis + 70_000
        assertEquals(emptyList(), d.notices(late))
    }

    @Test
    fun `StrictMode any hit fires STRICT_MODE`() {
        val d = detector()
        d.observe(baseMillis, "StrictMode", "strict mode violation", isError = false)
        assertEquals(listOf(NoiseNotice("StrictMode", 1, NoiseKind.STRICT_MODE)), d.notices(baseMillis))
    }

    @Test
    fun `notices are bounded per tag`() {
        val d = detector()
        repeat(25) { d.observe(baseMillis + it * 1000, "Network", "attempt 1", isError = true) }
        assertEquals(1, d.notices(baseMillis + 30_000).size)
    }

    @Test
    fun `high-volume distinct signatures stay bounded`() {
        val d = detector()
        // 5,000 distinct signatures in one burst: every observation has a unique message.
        repeat(5_000) { i ->
            // Digit-free messages: normalization collapses digits, so distinctness must
            // come from letter runs only ("x"*a + "y"*b pairs are all distinct).
            val message = "x".repeat(i % 250) + "y".repeat(i / 250)
            d.observe(baseMillis + (i % 60_000).toLong(), "Spam", message, isError = true)
        }
        // capSignatures keeps the DISTINCT count at maxSignatures by evicting the oldest,
        // so only ~500 of the burst survives the window: every remaining group has a
        // distinct signature with count 1, well below the repeat threshold.
        assertEquals(emptyList(), d.notices(baseMillis + 60_000L))
    }
}
