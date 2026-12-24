package andromedvn.logscoped.access

class RetryBackoff(private val maxAttempts: Int = 3) {
    init { require(maxAttempts > 0) }
    private var attempts = 0

    fun nextDelayMillis(): Long? {
        if (attempts >= maxAttempts) return null
        val delay = 1_000L shl attempts
        attempts++
        return delay
    }

    fun reset() { attempts = 0 }
}
