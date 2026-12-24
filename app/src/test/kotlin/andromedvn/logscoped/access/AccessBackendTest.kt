package andromedvn.logscoped.access

import kotlin.test.Test
import kotlin.test.assertEquals

class AccessBackendTest {
    @Test
    fun `never silently switches the selected backend`() {
        assertEquals(AccessBackend.SHIZUKU, AccessBackend.fromPreference(null))
        assertEquals(AccessBackend.SHIZUKU, AccessBackend.fromPreference("shizuku"))
        assertEquals(AccessBackend.ADB, AccessBackend.fromPreference("adb"))
        assertEquals(AccessBackend.SHIZUKU, AccessBackend.fromPreference("unknown"))
    }
}
