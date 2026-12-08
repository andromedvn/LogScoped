package andromedvn.logscope.ai

import andromedvn.logscope.incidents.IncidentGroup
import andromedvn.logscope.incidents.IncidentType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OpenAiReportClientTest {
    private val group = IncidentGroup("s", IncidentType.JAVA, setOf("example.hat"), "Crash", 1, 2, 1, "stack")
    private val request = AiRequestBuilder().prepare(group, "https://example.test/v1", "model")

    @Test
    fun `sends only when explicitly called and decodes assistant content`() {
        var calls = 0
        var seenAuthorization = ""
        val transport = HttpTransport { url, body, authorization ->
            calls += 1
            seenAuthorization = authorization
            assertEquals("https://example.test/v1/chat/completions", url)
            assertEquals(request.body, body)
            HttpResponse(200, "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"Likely cause\\nCheck the query.\"}}]}")
        }
        val client = OpenAiReportClient(transport)
        assertEquals(0, calls)
        val report = client.send(request, "fake-credential")
        assertEquals(1, calls)
        assertEquals("Bearer fake-credential", seenAuthorization)
        assertEquals("Likely cause\nCheck the query.", report.text)
        assertEquals("model", report.model)
    }

    @Test
    fun `does not include provider response bodies or credentials in errors`() {
        val client = OpenAiReportClient(HttpTransport { _, _, _ ->
            HttpResponse(401, "provider says fake-credential and private details")
        })
        val error = assertFailsWith<AiReportException> { client.send(request, "fake-credential") }
        assertTrue(error.message.orEmpty().contains("401"))
        assertFalse(error.message.orEmpty().contains("private details"))
        assertFalse(error.message.orEmpty().contains("fake-credential"))
    }
}
