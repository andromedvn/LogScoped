package andromedvn.logscoped.incidents

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Pluggable per-line redaction so the markdown builder stays pure and testable. */
fun interface LineRedactor {
    fun redact(line: String): String
}

/**
 * Builds a fenced Markdown report for a GitHub issue from one incident group.
 * When [LineRedactor] is provided, every excerpt line passes through it first.
 */
object IncidentMarkdown {

    fun buildIssueMarkdown(
        group: IncidentGroup,
        deviceModel: String,
        androidVersion: String,
        installedAppLabel: String?,
        installedAppVersion: String?,
        redactor: LineRedactor?,
        firstSeenFormatter: (Long) -> String = {
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(it * 1_000L))
        },
    ): String {
        val appLabel = group.appLabel.ifBlank { installedAppLabel.orEmpty() }.ifBlank {
            group.packages.sorted().firstOrNull().orEmpty().ifBlank { "Unknown app" }
        }
        val appVersion = group.appVersion.ifBlank { installedAppVersion.orEmpty() }
        val redactLine: (String) -> String = { line ->
            if (redactor != null) redactor.redact(line) else line
        }
        return buildString {
            appendLine("## $appLabel crash report")
            appendLine()
            appendLine("App: $appLabel${if (appVersion.isBlank()) "" else " $appVersion"}")
            appendLine("Device: $deviceModel (Android $androidVersion)")
            appendLine("Occurrences: ${group.occurrenceCount}")
            appendLine("First seen: ${firstSeenFormatter(group.firstSeen)}")
            appendLine()
            appendLine("### Signature")
            appendLine()
            appendLine("```")
            appendLine(group.signature)
            appendLine("```")
            appendLine()
            appendLine("### Excerpt")
            appendLine()
            appendLine("```")
            group.latestExcerpt.lineSequence().take(300).forEach { line -> appendLine(redactLine(line)) }
            appendLine("```")
        }.trimEnd() + "\n"
    }
}
