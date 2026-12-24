package andromedvn.logscoped.logs

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ClipboardCopyPolicyTest {
    @Test
    fun `keeps newest lines under byte budget and flags truncation`() {
        val lines = (1..10).map { "line-$it-${"x".repeat(20)}" }
        val payload = ClipboardCopyPolicy.packNewest(lines, maxBytes = 90)
        assertTrue(payload.truncated)
        assertTrue(payload.copiedLines in 1..4)
        assertTrue(payload.text.contains("line-10-"))
        assertFalse(payload.text.contains("line-1-"))
    }
}
