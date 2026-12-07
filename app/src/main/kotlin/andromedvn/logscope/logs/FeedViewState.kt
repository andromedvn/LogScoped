package andromedvn.logscope.logs

data class FeedViewState(
    val paused: Boolean = false,
    val backlog: Int = 0,
    val visibleCount: Int = 0,
) {
    fun onSnapshot(totalEntries: Int): FeedViewState =
        if (paused) copy(backlog = (totalEntries - visibleCount).coerceAtLeast(0))
        else copy(visibleCount = totalEntries, backlog = 0)

    fun pause(): FeedViewState = copy(paused = true)

    fun resume(totalEntries: Int): FeedViewState =
        FeedViewState(paused = false, backlog = 0, visibleCount = totalEntries)
}
