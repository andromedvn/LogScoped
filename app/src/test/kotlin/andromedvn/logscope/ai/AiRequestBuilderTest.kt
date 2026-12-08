package andromedvn.logscope.ai

import andromedvn.logscope.incidents.IncidentGroup
import andromedvn.logscope.incidents.IncidentType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AiRequestBuilderTest {
    private val group = IncidentGroup(
        signature = "java|example.hat|SQLiteException",
        type = IncidentType.JAVA,
        packages = setOf("example.hat"),
        title = "SQLiteException",
        firstSeen = 1_000,
        lastSeen = 2_000,
        occurrenceCount = 7,
        latestExcerpt = "Authorization: Bearer fake-token\nstack line",
    )

    @Test
    fun `builds a bounded redacted inspectable request with a normalized HTTPS endpoint`() {
        val request = AiRequestBuilder().prepare(
            group,
            "https://api.openai.com/v1/",
            "test-model",
        )
        assertEquals("https://api.openai.com/v1/chat/completions", request.endpoint)
        assertEquals("test-model", request.model)
        assertTrue(request.excerpt.contains("[REDACTED:AUTHORIZATION]"))
        assertFalse(request.excerpt.contains("fake-token"))
        assertFalse(request.body.contains("fake-token"))
        assertTrue(request.body.contains("\"model\":\"test-model\""))
        assertTrue(request.body.contains("SQLiteException"))
        assertTrue(request.body.contains("occurrenceCount=7"))
        assertEquals(mapOf(RedactionCategory.AUTHORIZATION to 1), request.redactionCounts)
    }

    @Test
    fun `rejects cleartext userinfo endpoints and blank models`() {
        assertFailsWith<IllegalArgumentException> {
            AiRequestBuilder().prepare(group, "http://api.openai.com/v1", "model")
        }
        assertFailsWith<IllegalArgumentException> {
            AiRequestBuilder().prepare(group, "https://user:***@api.openai.com/v1", "model")
        }
        assertFailsWith<IllegalArgumentException> {
            AiRequestBuilder().prepare(group, "https://api.openai.com/v1", " ")
        }
    }
}
