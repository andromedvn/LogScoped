package andromedvn.logscope.ui

import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppSettingsStoreTest {
    @Test
    fun `device info export is off by default`() {
        val store = AppSettingsStore(
            reader = { _, default -> default },
            writer = { _, _ -> },
        )
        assertFalse(store.includeDeviceInfo())
    }

    @Test
    fun `device info export choice survives recreation`() {
        val values = mutableMapOf<String, Boolean>()
        fun newStore() = AppSettingsStore(
            reader = { key, default -> values[key] ?: default },
            writer = { key, value -> values[key] = value },
        )
        val first = newStore()
        first.setIncludeDeviceInfo(true)
        val recreated = newStore()
        assertTrue(recreated.includeDeviceInfo())
        recreated.setIncludeDeviceInfo(false)
        assertFalse(newStore().includeDeviceInfo())
    }
}
