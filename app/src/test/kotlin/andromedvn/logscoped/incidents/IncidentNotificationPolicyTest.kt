package andromedvn.logscoped.incidents

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class IncidentNotificationPolicyTest {
    private val group = IncidentGroup(
        signature = "java|example.hat|IllegalStateException",
        type = IncidentType.JAVA,
        packages = setOf("example.hat"),
        title = "IllegalStateException",
        firstSeen = 1_000,
        lastSeen = 2_000,
        occurrenceCount = 2,
        latestExcerpt = "Authorization: Bearer must-not-appear\nstack line",
    )

    @Test
    fun `notification is stable positive and excludes incident evidence`() {
        val content = IncidentNotificationPolicy.forGroup(group)
        assertEquals(content, IncidentNotificationPolicy.forGroup(group))
        assertTrue(content.id > 0)
        assertEquals("Incident in example.hat", content.title)
        assertEquals("IllegalStateException · 2 occurrences", content.text)
        assertFalse(content.text.contains("must-not-appear"))
        assertFalse(content.text.contains("stack line"))
        assertNotEquals(content.id, IncidentNotificationPolicy.forGroup(group.copy(signature = "different")).id)
    }

    @Test
    fun `single occurrence uses singular and shared packages stay bounded`() {
        val content = IncidentNotificationPolicy.forGroup(group.copy(
            packages = setOf("example.two", "example.one", "example.three"),
            occurrenceCount = 1,
        ))
        assertEquals("Incident in example.one +2", content.title)
        assertEquals("IllegalStateException · 1 occurrence", content.text)
    }
}
