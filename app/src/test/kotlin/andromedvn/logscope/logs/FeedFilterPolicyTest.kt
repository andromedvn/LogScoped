package andromedvn.logscope.logs

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FeedFilterPolicyTest {
    @Test
    fun `tag chip cycles all to AndroidRuntime and back without an editor`() {
        val all = LogFilter()
        val tagged = FeedFilterPolicy.cycleTag(all)
        assertEquals("AndroidRuntime", tagged.tag)
        assertNull(FeedFilterPolicy.cycleTag(tagged).tag)
    }

    @Test
    fun `custom tag returns to all on next chip action`() {
        val tagged = LogFilter(tag = "CameraManager")
        assertNull(FeedFilterPolicy.cycleTag(tagged).tag)
    }
}
