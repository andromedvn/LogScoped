package andromedvn.logscope.logs

import kotlin.test.Test
import kotlin.test.assertEquals

class FeedViewStateTest {
    @Test
    fun `pause tracks snapshot backlog and resume jumps to latest without stopping capture`() {
        var state = FeedViewState().onSnapshot(10)
        assertEquals(10, state.visibleCount)
        state = state.pause().onSnapshot(15)
        assertEquals(5, state.backlog)
        state = state.onSnapshot(12)
        assertEquals(2, state.backlog)
        state = state.resume(12)
        assertEquals(0, state.backlog)
        assertEquals(12, state.visibleCount)
    }
}
