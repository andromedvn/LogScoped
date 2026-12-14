package andromedvn.logscope.logs

object FeedFilterPolicy {
    const val DEFAULT_TAG = "AndroidRuntime"

    fun cycleTag(filter: LogFilter): LogFilter =
        if (filter.tag == null) filter.copy(tag = DEFAULT_TAG) else filter.copy(tag = null)
}
