package andromedvn.logscoped.ui

import java.text.NumberFormat
import java.util.Locale

fun formatByteSize(bytes: Long): String {
    require(bytes >= 0) { "Byte size must be non-negative" }
    val kib = 1_024L
    val mib = kib * kib
    return when {
        bytes < kib -> "${NumberFormat.getIntegerInstance(Locale.US).format(bytes)} B"
        bytes < mib -> "${NumberFormat.getIntegerInstance(Locale.US).format(bytes / kib)} KiB"
        else -> String.format(Locale.US, "%.1f MiB", bytes.toDouble() / mib)
    }
}

fun formatLineCount(count: Long): String {
    require(count >= 0) { "Line count must be non-negative" }
    return NumberFormat.getIntegerInstance(Locale.US).format(count)
}

fun formatElapsed(startedAtMillis: Long, nowMillis: Long): String {
    val totalSeconds = ((nowMillis - startedAtMillis).coerceAtLeast(0L)) / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
