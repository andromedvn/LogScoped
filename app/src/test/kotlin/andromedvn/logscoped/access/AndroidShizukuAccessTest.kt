package andromedvn.logscoped.access

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AndroidShizukuAccessTest {
    @Test
    fun `binder loss during permission read is not granted and never reaches the UI as a crash`() {
        val granted = hasShizukuPermission(
            isAvailable = { true },
            checkPermission = { throw IllegalStateException("binder haven't been received") },
            grantedValue = 0,
        )
        assertFalse(granted)
    }

    @Test
    fun `unavailable binder short circuits before the permission API`() {
        var called = false
        val granted = hasShizukuPermission(
            isAvailable = { false },
            checkPermission = { called = true; 0 },
            grantedValue = 0,
        )
        assertFalse(granted)
        assertFalse(called)
    }

    @Test
    fun `available granted binder returns true`() {
        assertTrue(hasShizukuPermission({ true }, { 0 }, 0))
    }
}
