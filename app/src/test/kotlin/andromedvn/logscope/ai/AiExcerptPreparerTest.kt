package andromedvn.logscope.ai

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AiExcerptPreparerTest {
    private val preparer = AiExcerptPreparer()

    @Test
    fun `redacts authorization header with exact payload and category count`() {
        val result = preparer.prepare("Authorization: Bearer fake-authorization-value\nSAFE")

        assertEquals("Authorization: [REDACTED:AUTHORIZATION]\nSAFE", result.payload)
        assertEquals(mapOf(RedactionCategory.AUTHORIZATION to 1), result.redactionCounts)
        assertFalse(result.truncated)
    }

    @Test
    fun `redacts API keys and standalone bearer tokens`() {
        val result = preparer.prepare(
            "X-API-Key: fake-api-key-header\n" +
                "api_key=fake-api-key-assignment\n" +
                "Bearer fake-bearer-token",
        )

        assertEquals(
            "X-API-Key: [REDACTED:API_KEY]\n" +
                "api_key=[REDACTED:API_KEY]\n" +
                "[REDACTED:BEARER_TOKEN]",
            result.payload,
        )
        assertEquals(
            mapOf(
                RedactionCategory.API_KEY to 2,
                RedactionCategory.BEARER_TOKEN to 1,
            ),
            result.redactionCounts,
        )
    }

    @Test
    fun `redacts cookie headers without retaining cookie values`() {
        val result = preparer.prepare(
            "Cookie: session=fake-cookie; theme=dark\n" +
                "Set-Cookie: sid=fake-server-cookie; Path=/; HttpOnly\n" +
                "SAFE",
        )

        assertEquals(
            "Cookie: [REDACTED:COOKIE]\n" +
                "Set-Cookie: [REDACTED:COOKIE]\n" +
                "SAFE",
            result.payload,
        )
        assertEquals(mapOf(RedactionCategory.COOKIE to 2), result.redactionCounts)
    }

    @Test
    fun `redacts common secret assignments including quoted values`() {
        val result = preparer.prepare(
            "password=fake-password\n" +
                "client_secret: \"fake client secret\"\n" +
                "accessToken = 'fake-access-token'",
        )

        assertEquals(
            "password=[REDACTED:SECRET_ASSIGNMENT]\n" +
                "client_secret: \"[REDACTED:SECRET_ASSIGNMENT]\"\n" +
                "accessToken = '[REDACTED:SECRET_ASSIGNMENT]'",
            result.payload,
        )
        assertEquals(
            mapOf(RedactionCategory.SECRET_ASSIGNMENT to 3),
            result.redactionCounts,
        )
    }

    @Test
    fun `redacts URL userinfo while preserving scheme host and path`() {
        val result = preparer.prepare(
            "https://fake-user:fake-url-password@example.test/private\n" +
                "ftp://fake-user@example.test/resource",
        )

        assertEquals(
            "https://[REDACTED:URL_USERINFO]@example.test/private\n" +
                "ftp://[REDACTED:URL_USERINFO]@example.test/resource",
            result.payload,
        )
        assertEquals(mapOf(RedactionCategory.URL_USERINFO to 2), result.redactionCounts)
    }

    @Test
    fun `redacts email addresses with one count per address`() {
        val result = preparer.prepare(
            "from=fake.person+logs@example.test; copy=fake_admin@sub.example.test",
        )

        assertEquals(
            "from=[REDACTED:EMAIL]; copy=[REDACTED:EMAIL]",
            result.payload,
        )
        assertEquals(mapOf(RedactionCategory.EMAIL to 2), result.redactionCounts)
    }

    @Test
    fun `redacts valid IPv4 and IPv6 addresses`() {
        val result = preparer.prepare(
            "src=192.0.2.44 dst=198.51.100.23 v6=2001:db8::1",
        )

        assertEquals(
            "src=[REDACTED:IP_ADDRESS] dst=[REDACTED:IP_ADDRESS] " +
                "v6=[REDACTED:IP_ADDRESS]",
            result.payload,
        )
        assertEquals(mapOf(RedactionCategory.IP_ADDRESS to 3), result.redactionCounts)
    }

    @Test
    fun `redacts labeled and formatted phone numbers`() {
        val result = preparer.prepare(
            "phone=+1 (202) 555-0147\nCall +44 20 7946 0958",
        )

        assertEquals(
            "phone=[REDACTED:PHONE]\nCall [REDACTED:PHONE]",
            result.payload,
        )
        assertEquals(mapOf(RedactionCategory.PHONE to 2), result.redactionCounts)
    }

    @Test
    fun `redacts labeled device identifiers and hardware addresses`() {
        val result = preparer.prepare(
            "androidId=0123456789abcdef\n" +
                "imei: 000000000000000\n" +
                "serial=FAKE-SERIAL-004\n" +
                "mac=02:00:00:00:00:01",
        )

        assertEquals(
            "androidId=[REDACTED:DEVICE_IDENTIFIER]\n" +
                "imei: [REDACTED:DEVICE_IDENTIFIER]\n" +
                "serial=[REDACTED:DEVICE_IDENTIFIER]\n" +
                "mac=[REDACTED:DEVICE_IDENTIFIER]",
            result.payload,
        )
        assertEquals(
            mapOf(RedactionCategory.DEVICE_IDENTIFIER to 4),
            result.redactionCounts,
        )
    }

    @Test
    fun `preserves ordinary words timestamps numbers and malformed identifiers`() {
        val input = "authorizationPolicy=strict\n" +
            "tokenizer=healthy secretary=alice apiary=stable\n" +
            "bearer=discussion cookiePolicy=strict\n" +
            "https://example.test/path@version\n" +
            "version=999.999.1.1\n" +
            "order=1234567890 epoch=1770000000.100\n" +
            "timestamp=2026-12-07 10:15:30\n" +
            "device=Pixel 8 buildId=ABCD-1234\n" +
            "contact=not-an-email@localhost"

        val result = preparer.prepare(input)

        assertEquals(input, result.payload)
        assertEquals(emptyMap(), result.redactionCounts)
        assertFalse(result.truncated)
    }

    @Test
    fun `caps payload at 120 lines including an explicit truncation marker`() {
        val input = (1..125).joinToString("\n") { "line-$it" }

        val result = preparer.prepare(input)

        val expected = (1..119).joinToString("\n") { "line-$it" } +
            "\n[TRUNCATED:LINE_LIMIT]"
        assertEquals(expected, result.payload)
        assertEquals(120, result.payload.split('\n').size)
        assertTrue(result.truncated)
        assertEquals(setOf(TruncationReason.LINE_LIMIT), result.truncationReasons)
        assertEquals(emptyMap(), result.redactionCounts)
    }

    @Test
    fun `caps oversized payload at 32KiB UTF-8 including truncation marker`() {
        val result = preparer.prepare("x".repeat(40_000))

        val marker = "\n[TRUNCATED:BYTE_LIMIT]"
        val contentBytes = 32_768 - marker.toByteArray(Charsets.UTF_8).size
        assertEquals("x".repeat(contentBytes) + marker, result.payload)
        assertEquals(32_768, result.payload.toByteArray(Charsets.UTF_8).size)
        assertTrue(result.truncated)
        assertEquals(setOf(TruncationReason.BYTE_LIMIT), result.truncationReasons)
    }

    @Test
    fun `byte truncation never splits a multibyte codepoint`() {
        val emoji = "😀"
        val result = preparer.prepare(emoji.repeat(10_000))

        val marker = "\n[TRUNCATED:BYTE_LIMIT]"
        val contentBudget = 32_768 - marker.toByteArray(Charsets.UTF_8).size
        val emojiBytes = emoji.toByteArray(Charsets.UTF_8).size
        val expected = emoji.repeat(contentBudget / emojiBytes) + marker
        assertEquals(expected, result.payload)
        assertTrue(result.payload.toByteArray(Charsets.UTF_8).size <= 32_768)
        assertTrue(result.payload.endsWith(marker))
        assertEquals(setOf(TruncationReason.BYTE_LIMIT), result.truncationReasons)
    }

    @Test
    fun `enforces both limits when long lines also exceed the line count`() {
        val input = (1..125).joinToString("\n") { "😀".repeat(400) }

        val result = preparer.prepare(input)

        assertTrue(result.payload.toByteArray(Charsets.UTF_8).size <= 32_768)
        assertTrue(result.payload.split('\n').size <= 120)
        assertTrue(result.payload.endsWith("\n[TRUNCATED:LINE_LIMIT+BYTE_LIMIT]"))
        assertEquals(
            setOf(TruncationReason.LINE_LIMIT, TruncationReason.BYTE_LIMIT),
            result.truncationReasons,
        )
    }

    @Test
    fun `no fake secret survives the exact inspectable all-category payload`() {
        val input = "Authorization: Bearer fake-authorization-004\n" +
            "X-API-Key: fake-api-key-004\n" +
            "Bearer fake-bearer-004\n" +
            "Cookie: session=fake-cookie-004\n" +
            "password=\"fake password 004\"\n" +
            "refresh_token=fake-refresh-004\n" +
            "sessionToken=fake-session-004\n" +
            "auth_token=\"fake-auth-004\"\n" +
            "https://fake-user:fake-url-004@example.test/private\n" +
            "email=fake.person@example.test\n" +
            "phone=+1 (202) 555-0147\n" +
            "ip=192.0.2.44\n" +
            "deviceId=fake-device-004\n" +
            "SAFE multibyte: こんにちは 😀"

        val result = preparer.prepare(input)

        val fakeSecrets = listOf(
            "fake-authorization-004",
            "fake-api-key-004",
            "fake-bearer-004",
            "fake-cookie-004",
            "fake password 004",
            "fake-refresh-004",
            "fake-session-004",
            "fake-auth-004",
            "fake-user:fake-url-004",
            "fake.person@example.test",
            "+1 (202) 555-0147",
            "192.0.2.44",
            "fake-device-004",
        )
        fakeSecrets.forEach { secret ->
            assertFalse(result.payload.contains(secret), "Fake secret survived: $secret")
        }
        assertEquals(
            "Authorization: [REDACTED:AUTHORIZATION]\n" +
                "X-API-Key: [REDACTED:API_KEY]\n" +
                "[REDACTED:BEARER_TOKEN]\n" +
                "Cookie: [REDACTED:COOKIE]\n" +
                "password=\"[REDACTED:SECRET_ASSIGNMENT]\"\n" +
                "refresh_token=[REDACTED:SECRET_ASSIGNMENT]\n" +
                "sessionToken=[REDACTED:SECRET_ASSIGNMENT]\n" +
                "auth_token=\"[REDACTED:SECRET_ASSIGNMENT]\"\n" +
                "https://[REDACTED:URL_USERINFO]@example.test/private\n" +
                "email=[REDACTED:EMAIL]\n" +
                "phone=[REDACTED:PHONE]\n" +
                "ip=[REDACTED:IP_ADDRESS]\n" +
                "deviceId=[REDACTED:DEVICE_IDENTIFIER]\n" +
                "SAFE multibyte: こんにちは 😀",
            result.payload,
        )
        assertEquals(
            mapOf(
                RedactionCategory.AUTHORIZATION to 1,
                RedactionCategory.API_KEY to 1,
                RedactionCategory.BEARER_TOKEN to 1,
                RedactionCategory.COOKIE to 1,
                RedactionCategory.SECRET_ASSIGNMENT to 4,
                RedactionCategory.URL_USERINFO to 1,
                RedactionCategory.EMAIL to 1,
                RedactionCategory.IP_ADDRESS to 1,
                RedactionCategory.PHONE to 1,
                RedactionCategory.DEVICE_IDENTIFIER to 1,
            ),
            result.redactionCounts,
        )
        assertFalse(result.truncated)

        println("AUDIT_PAYLOAD_BEGIN")
        println(result.payload)
        println("AUDIT_PAYLOAD_END")
        println(
            RedactionCategory.entries.joinToString(
                separator = ",",
                prefix = "AUDIT_COUNTS=",
            ) { category -> "${category.name}=${result.redactionCounts[category] ?: 0}" },
        )
        println("AUDIT_FAKE_SECRETS_CHECKED=${fakeSecrets.size}")
    }
}
