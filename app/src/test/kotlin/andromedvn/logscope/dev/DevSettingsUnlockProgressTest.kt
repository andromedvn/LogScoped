package andromedvn.logscope.dev

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DevSettingsUnlockProgressTest {
    @Test
    fun `progress hint is hidden before the reveal threshold`() {
        assertFalse(DevSettingsPolicy.shouldShowProgress(0))
        assertFalse(DevSettingsPolicy.shouldShowProgress(2))
    }

    @Test
    fun `progress hint appears after the reveal threshold`() {
        assertTrue(DevSettingsPolicy.shouldShowProgress(3))
        assertTrue(DevSettingsPolicy.shouldShowProgress(6))
    }

    @Test
    fun `progress hint disappears once unlocked`() {
        assertFalse(DevSettingsPolicy.shouldShowProgress(DevSettingsPolicy.UNLOCK_TAPS))
    }
}
