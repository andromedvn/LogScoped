package andromedvn.logscope.dev

object DevSettingsPolicy {
    const val UNLOCK_TAPS = 7
    const val HINT_AFTER_TAPS = 3
    const val SIMULATION_BANNER = "Simulation only · no permission was changed"
    const val DEFAULT_SIMULATED_STATE = "needed"

    fun isUnlocked(taps: Int): Boolean = taps >= UNLOCK_TAPS

    fun tapsRemaining(taps: Int): Int = (UNLOCK_TAPS - taps).coerceAtLeast(0)

    fun nextTapCount(taps: Int): Int = taps + 1

    /** Show the "N more taps" hint once the owner is clearly poking around. */
    fun shouldShowProgress(taps: Int): Boolean = taps >= HINT_AFTER_TAPS && taps < UNLOCK_TAPS
}
