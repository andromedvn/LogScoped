package andromedvn.logscoped.logs

data class FeedViewState(
    val paused: Boolean = false,
    val backlog: Long = 0,
    val visibleCount: Long = 0,
) {
    fun onSnapshot(totalEntries: Long): FeedViewState =
        if (paused) copy(backlog = (totalEntries - visibleCount).coerceAtLeast(0))
        else copy(visibleCount = totalEntries, backlog = 0)

    fun pause(): FeedViewState = copy(paused = true)

    fun resume(totalEntries: Long): FeedViewState =
        FeedViewState(paused = false, backlog = 0, visibleCount = totalEntries)
}
