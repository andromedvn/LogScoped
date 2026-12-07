package andromedvn.logscope.logs

object LogcatCommand {
    fun start(): List<String> = base() + listOf("-T", "1")

    fun startAfter(epochSeconds: Long, nanosecond: Int): List<String> {
        require(epochSeconds >= 0) { "Epoch seconds must be non-negative" }
        require(nanosecond in 0..999_999_999) { "Nanoseconds must be normalized" }
        return base() + listOf("-T", "$epochSeconds.${nanosecond.toString().padStart(9, '0')}")
    }

    private fun base(): List<String> = listOf("logcat", "-v", "uid", "-v", "epoch")
}
