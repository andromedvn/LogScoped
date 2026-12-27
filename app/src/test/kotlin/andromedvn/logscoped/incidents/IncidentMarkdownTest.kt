package andromedvn.logscoped.incidents

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IncidentMarkdownTest {

    private fun group(
        appLabel: String = "",
        appVersion: String = "",
        excerpt: String = "line one\nline two\nline three",
        occurrenceCount: Int = 2,
    ) = IncidentGroup(
        signature = "java|example.hat|java.lang.NullPointerException",
        type = IncidentType.JAVA,
        packages = setOf("example.hat"),
        title = "NullPointerException",
        firstSeen = 1_700_000_000L,
        lastSeen = 1_700_000_100L,
        occurrenceCount = occurrenceCount,
        latestExcerpt = excerpt,
        appLabel = appLabel,
        appVersion = appVersion,
        firstSeenVersion = appVersion,
    )

    @Test
    fun `markdown contains app device occurrences signature and fenced excerpt`() {
        val markdown = IncidentMarkdown.buildIssueMarkdown(
            group = group(appLabel = "HAT", appVersion = "1.2.3"),
            deviceModel = "itel L6006",
            androidVersion = "12",
            installedAppLabel = null,
            installedAppVersion = null,
            redactor = null,
            firstSeenFormatter = { "2026-12-25 10:00" },
        )

        assertTrue(markdown.startsWith("## HAT crash report"))
        assertTrue("App: HAT 1.2.3" in markdown)
        assertTrue("Device: itel L6006 (Android 12)" in markdown)
        assertTrue("Occurrences: 2" in markdown)
        assertTrue("First seen: 2026-12-25 10:00" in markdown)
        assertTrue("```" in markdown)
        assertTrue("line two" in markdown)
        assertTrue("java.lang.NullPointerException" in markdown)
    }

    @Test
    fun `app label falls back to installed label then package name`() {
        val noStored = IncidentMarkdown.buildIssueMarkdown(
            group = group(),
            deviceModel = "d",
            androidVersion = "12",
            installedAppLabel = "HAT installed",
            installedAppVersion = "9.9",
            redactor = null,
        )
        assertTrue("## HAT installed crash report" in noStored)
        assertTrue("App: HAT installed 9.9" in noStored)

        val noneAnywhere = IncidentMarkdown.buildIssueMarkdown(
            group = group().copy(packages = setOf("example.hat")),
            deviceModel = "d",
            androidVersion = "12",
            installedAppLabel = null,
            installedAppVersion = null,
            redactor = null,
        )
        assertTrue("## example.hat crash report" in noneAnywhere)
    }

    @Test
    fun `redactor is applied per excerpt line`() {
        val uppercase = LineRedactor { line -> line.uppercase() }
        val markdown = IncidentMarkdown.buildIssueMarkdown(
            group = group(excerpt = "secret value"),
            deviceModel = "d",
            androidVersion = "12",
            installedAppLabel = null,
            installedAppVersion = null,
            redactor = uppercase,
        )
        assertTrue("SECRET VALUE" in markdown)
        assertTrue("secret value" !in markdown)
    }

    @Test
    fun `excerpt is bounded to three hundred lines`() {
        val many = (1..400).joinToString("\n") { "line $it" }
        val markdown = IncidentMarkdown.buildIssueMarkdown(
            group = group(excerpt = many),
            deviceModel = "d",
            androidVersion = "12",
            installedAppLabel = null,
            installedAppVersion = null,
            redactor = null,
        )
        assertTrue("line 300" in markdown)
        assertTrue("line 301" !in markdown)
        assertEquals(400, many.split("\n").size)
    }
}
