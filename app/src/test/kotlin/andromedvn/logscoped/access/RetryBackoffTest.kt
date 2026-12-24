package andromedvn.logscoped.access

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RetryBackoffTest {
    @Test
    fun `uses bounded exponential delays and resets after success`() {
        val backoff = RetryBackoff(maxAttempts = 3)
        assertEquals(1_000, backoff.nextDelayMillis())
        assertEquals(2_000, backoff.nextDelayMillis())
        assertEquals(4_000, backoff.nextDelayMillis())
        assertNull(backoff.nextDelayMillis())
        backoff.reset()
        assertEquals(1_000, backoff.nextDelayMillis())
    }
}
