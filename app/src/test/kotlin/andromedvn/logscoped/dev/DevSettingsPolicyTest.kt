package andromedvn.logscoped.dev

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DevSettingsPolicyTest {
    @Test
    fun `five rapid taps within window unlock developer settings`() {
        var count = 0
        var last = 0L
        var unlocked = false
        listOf(100L, 250L, 400L, 600L, 800L).forEach { now ->
            val result = DevSettingsPolicy.registerTap(count, last, now)
            count = result.first
            unlocked = result.second
            last = now
        }
        assertTrue(unlocked)
        assertEquals(0, count)
    }

    @Test
    fun `slow pause resets the tap sequence`() {
        val first = DevSettingsPolicy.registerTap(0, 0L, 1_000L)
        assertEquals(1, first.first)
        assertFalse(first.second)
        val reset = DevSettingsPolicy.registerTap(first.first, 1_000L, 2_000L)
        assertEquals(1, reset.first)
        assertFalse(reset.second)
    }
}
