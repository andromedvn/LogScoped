package andromedvn.logscoped.utils

import kotlin.math.max
import kotlin.math.min

/**
 * Pure, dependency-free noise detector.
 *
 * Tracks (tag, normalizedMessageSignature) observations inside a sliding 60s window and emits at
 * most one distinct notice per tag:
 *   * REPEATING_ERROR: a tag whose error lines (same normalized signature) repeat >= 20 times
 *     within the window;
 *   * STRICT_MODE: tag == "StrictMode" with any hit within the window.
 *
 * Message normalization collapses digits (-> 0) and hex-ish tokens (-> HEX) so "attempt 1/2/3"
 * counts as the same signature as "attempt 4/5/6". Memory is bounded: old entries are pruned on
 * every call and tracked signatures are capped (500).
 */
enum class NoiseKind { REPEATING_ERROR, STRICT_MODE }

data class NoiseNotice(val tag: String, val count: Int, val kind: NoiseKind)

private data class Observation(
    val epochMillis: Long,
    val tag: String,
    val signature: String,
    val isError: Boolean,
)

class NoiseSignalDetector(
    private val windowMillis: Long = 60_000,
    private val repeatThreshold: Int = 20,
    private val maxSignatures: Int = 500,
) {
    private val observations = ArrayDeque<Observation>()
    private val signatureCounts = HashMap<String, Int>()

    fun observe(epochMillis: Long, tag: String, message: String, isError: Boolean) {
        val signature = normalizeMessage(message)
        observations.addLast(Observation(epochMillis, tag, signature, isError))
        signatureCounts.merge(signature, 1, Int::plus)
        prune(epochMillis)
        capSignatures()
    }

    fun notices(epochMillis: Long): List<NoiseNotice> {
        prune(epochMillis)
        val notices = mutableListOf<NoiseNotice>()
        val byTag = observations.groupBy { it.tag }
        for ((tag, obs) in byTag) {
            if (tag.equals("StrictMode", ignoreCase = true)) {
                val hits = obs.count { true }
                if (hits > 0) notices.add(NoiseNotice(tag, hits, NoiseKind.STRICT_MODE))
                continue
            }
            val largestGroup =
                obs.filter { it.isError }.groupBy { it.signature }.values.maxByOrNull { it.size } ?: continue
            if (largestGroup.size >= repeatThreshold) {
                notices.add(NoiseNotice(tag, largestGroup.size, NoiseKind.REPEATING_ERROR))
            }
        }
        return notices.sortedBy { it.tag }
    }

    private fun prune(now: Long) {
        val cutoff = now - windowMillis
        while (observations.isNotEmpty() && observations.first().epochMillis < cutoff) {
            dropFirst()
        }
    }

    /** Keeps the number of DISTINCT signatures bounded, evicting the oldest observation. O(1) per step. */
    private fun capSignatures() {
        while (signatureCounts.size > maxSignatures && observations.isNotEmpty()) {
            dropFirst()
        }
    }

    private fun dropFirst() {
        val removed = observations.removeFirst()
        signatureCounts.merge(removed.signature, -1, Int::plus)
        if (signatureCounts[removed.signature] == 0) signatureCounts.remove(removed.signature)
    }

    companion object {
        private val HEX_TOKEN = Regex("0[xX][0-9A-Fa-f]+|\\b[0-9A-Fa-f]{6,}\\b")
        private val DIGIT_RUN = Regex("\\d+")

        /** Normalize a log message into a grouping signature: digits -> 0, hex-ish tokens -> HEX. */
        fun normalizeMessage(message: String): String {
            var normalized = HEX_TOKEN.replace(message, "HEX")
            normalized = DIGIT_RUN.replace(normalized, "0")
            return normalized
        }
    }
}
