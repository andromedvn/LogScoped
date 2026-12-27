package andromedvn.logscoped.utils

/**
 * Pure, dependency-free PID-change detector.
 *
 * observe(packageName, pid) is called per log line attributed to a package. When the same package
 * emits consecutive lines with a different PID it returns a marker
 * `"Process PID changed: <old> -> <new>"`. The change is suppressed when the new PID matches one
 * of the last 2 observations for that package (multi-process PID interleaving flipping back).
 * History is tiny (last 2 PIDs per package) and is kept per package, so switching packages starts
 * fresh for the new package.
 */
class PidChangeTracker(private val historySize: Int = 2) {
    private val history = mutableMapOf<String, MutableList<Int>>()

    fun observe(packageName: String?, pid: Int): String? {
        val key = packageName ?: ""
        val obs = history.getOrPut(key) { mutableListOf() }
        val marker: String? =
            if (obs.isNotEmpty() && obs.last() != pid && pid !in obs) {
                "Process PID changed: ${obs.last()} -> $pid"
            } else null
        obs.add(pid)
        if (obs.size > historySize) obs.removeAt(0)
        return marker
    }
}
