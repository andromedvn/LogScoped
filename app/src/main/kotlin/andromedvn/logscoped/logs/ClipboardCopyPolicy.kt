package andromedvn.logscoped.logs

import java.nio.charset.StandardCharsets

data class ClipboardPayload(
    val text: String,
    val copiedLines: Int,
    val totalLines: Int,
    val truncated: Boolean,
)

object ClipboardCopyPolicy {
    // Stay safely below Android's ~1 MiB Binder transaction cap.
    const val DEFAULT_MAX_BYTES = 180 * 1024

    fun packNewest(lines: List<String>, maxBytes: Int = DEFAULT_MAX_BYTES): ClipboardPayload {
        if (lines.isEmpty() || maxBytes <= 0) return ClipboardPayload("", 0, lines.size, false)
        val kept = ArrayDeque<String>()
        var bytes = 0
        for (index in lines.lastIndex downTo 0) {
            val line = lines[index]
            val lineBytes = line.toByteArray(StandardCharsets.UTF_8).size + if (kept.isEmpty()) 0 else 1
            if (bytes + lineBytes > maxBytes) break
            kept.addFirst(line)
            bytes += lineBytes
        }
        return ClipboardPayload(
            text = kept.joinToString("\n"),
            copiedLines = kept.size,
            totalLines = lines.size,
            truncated = kept.size < lines.size,
        )
    }
}
