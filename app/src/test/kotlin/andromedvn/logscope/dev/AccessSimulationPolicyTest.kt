package andromedvn.logscope.dev

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AccessSimulationPolicyTest {
    @Test
    fun `initial simulated view is needed`() {
        assertEquals("needed", AccessSimulationPolicy.INITIAL_VIEW)
    }

    @Test
    fun `normalize keeps a known view`() {
        assertEquals("granted", AccessSimulationPolicy.normalize("granted"))
        assertEquals("adb", AccessSimulationPolicy.normalize("adb"))
    }

    @Test
    fun `normalize falls back to needed for unknown view`() {
        assertEquals("needed", AccessSimulationPolicy.normalize("nonsense"))
        assertEquals("needed", AccessSimulationPolicy.normalize(""))
        assertEquals("needed", AccessSimulationPolicy.normalize("GRANTED"))
    }

    @Test
    fun `only the three access views are previewable`() {
        assertTrue(AccessSimulationPolicy.isPreviewable("needed"))
        assertTrue(AccessSimulationPolicy.isPreviewable("granted"))
        assertTrue(AccessSimulationPolicy.isPreviewable("adb"))
        assertFalse(AccessSimulationPolicy.isPreviewable("nonsense"))
    }

    @Test
    fun `banner states simulation changes nothing`() {
        assertEquals("Simulation only · no permission was changed", AccessSimulationPolicy.banner())
    }

    @Test
    fun `banner names the previewed view`() {
        assertEquals("Simulation only · no permission was changed", AccessSimulationPolicy.banner("granted"))
    }
}
