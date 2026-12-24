package andromedvn.logscoped.dev

/**
 * Hidden Developer open policy matching HAT: 5 quick taps on the root header
 * within RESET_WINDOW_MS between taps.
 */
object DevSettingsPolicy {
    const val UNLOCK_TAPS = 5
    const val RESET_WINDOW_MS = 500L

    fun registerTap(
        currentTaps: Int,
        lastTapMillis: Long,
        nowMillis: Long,
    ): Pair<Int, Boolean> {
        val next = if (lastTapMillis > 0L && nowMillis - lastTapMillis <= RESET_WINDOW_MS) {
            currentTaps + 1
        } else {
            1
        }
        return if (next >= UNLOCK_TAPS) 0 to true else next to false
    }

    fun isUnlocked(taps: Int): Boolean = taps >= UNLOCK_TAPS
}
