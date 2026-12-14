package andromedvn.logscope.dev

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DevSettingsPolicyTest {

    @Test
    fun `six version taps keep the hidden panel locked`() {
        assertFalse(DevSettingsPolicy.isUnlocked(6))
    }

    @Test
    fun `the seventh version tap unlocks the hidden panel`() {
        assertTrue(DevSettingsPolicy.isUnlocked(7))
        assertTrue(DevSettingsPolicy.isUnlocked(8))
    }

    @Test
    fun `remaining taps count down to zero and stay there`() {
        assertEquals(7, DevSettingsPolicy.tapsRemaining(0))
        assertEquals(3, DevSettingsPolicy.tapsRemaining(4))
        assertEquals(0, DevSettingsPolicy.tapsRemaining(7))
        assertEquals(0, DevSettingsPolicy.tapsRemaining(12))
    }

    @Test
    fun `simulation banner states that no permission was changed`() {
        val banner = DevSettingsPolicy.SIMULATION_BANNER.lowercase()
        assertTrue(banner.contains("simulation"))
        assertTrue(banner.contains("no permission was changed"))
    }

    @Test
    fun `simulation starts from the needed access state`() {
        assertEquals("needed", DevSettingsPolicy.DEFAULT_SIMULATED_STATE)
    }
}
