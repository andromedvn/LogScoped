package andromedvn.logscoped.logs

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AndroidUidTest {
    @Test
    fun `converts a multi-user app UID without losing its user ID`() {
        assertEquals(1010241, AndroidUid.parse("u10a241"))
    }

    @Test
    fun `returns null instead of overflowing on a hostile UID`() {
        assertNull(AndroidUid.parse("u999999999999999999999a1"))
    }

    @Test
    fun `resolves standard privileged aliases`() {
        assertEquals(0, AndroidUid.parse("root"))
        assertEquals(1000, AndroidUid.parse("system"))
        assertEquals(2000, AndroidUid.parse("shell"))
    }
}
