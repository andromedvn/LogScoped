package andromedvn.logscoped.utils

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class LogRedactorTest {

    private val redactor = LogRedactor(RedactionRule.DEFAULT)

    @Test
    fun `redacts email addresses`() {
        assertEquals("Contact [EMAIL] for help.", redactor.redact("Contact alice@example.com for help."))
        assertEquals("[EMAIL]", redactor.redact("user+tag@sub.domain.co.uk"))
    }

    @Test
    fun `redacts bearer tokens whole header value`() {
        assertEquals("Authorization: [REDACTED]", redactor.redact("Authorization: Bearer ***"))
        assertEquals("Authorization: [REDACTED]", redactor.redact("Authorization: Basic ***"))
    }

    @Test
    fun `redacts Authorization and Cookie header values`() {
        assertEquals("Cookie: [REDACTED]", redactor.redact("Cookie: ***"))
    }

    @Test
    fun `redacts bare bearer tokens`() {
        assertEquals("Bearer [REDACTED]", redactor.redact("Bearer abc123def456"))
    }

    @Test
    fun `redacts token_password_secret query params`() {
        assertEquals("token=[REDACTED]", redactor.redact("token=secret123"))
        assertEquals("password=[REDACTED]", redactor.redact("password=hunter2"))
        assertEquals("passwd=[REDACTED]", redactor.redact("passwd=letmein"))
        assertEquals("secret=[REDACTED]", redactor.redact("secret=shhh"))
        assertEquals("api_key=[REDACTED]", redactor.redact("api_key=AKIA...secret"))
        assertEquals("access_token=[REDACTED]", redactor.redact("access_token=ya29.xxx"))
    }

    @Test
    fun `redacts IPv4 addresses`() {
        assertEquals("Connected to [IP]", redactor.redact("Connected to 192.168.1.1"))
        assertEquals("[IP]:8080", redactor.redact("10.0.0.5:8080"))
    }

    @Test
    fun `redacts IPv6 addresses`() {
        assertEquals("peer [IP]", redactor.redact("peer 2001:db8::1"))
        assertEquals("[IP]", redactor.redact("::1"))
    }

    @Test
    fun `redacts phone numbers when PHONE_NUMBERS enabled`() {
        val phoneRedactor = LogRedactor(RedactionRule.ALL)
        assertEquals("Call [PHONE] now", phoneRedactor.redact("Call 4155550123 now"))
        assertEquals("ring +[PHONE]", phoneRedactor.redact("ring +14155550123"))
    }

    @Test
    fun `skips epoch-looking 10-digit numbers for phones`() {
        val phoneRedactor = LogRedactor(RedactionRule.ALL)
        assertEquals("at 1700000000", phoneRedactor.redact("at 1700000000"))
        assertEquals("t=1600000000", phoneRedactor.redact("t=1600000000"))
        // 13-digit digit runs are not in the 10-digit epoch carve-out
        assertEquals("at [PHONE]", phoneRedactor.redact("at 1700000000000"))
    }

    @Test
    fun `does not mangle adjacent digit runs that are not phones`() {
        assertEquals("v2.4.1", redactor.redact("v2.4.1"))
        assertEquals("offset 12345678901", redactor.redact("offset 12345678901"))
    }

    @Test
    fun `NONE redactor returns input unchanged`() {
        val none = LogRedactor(RedactionRule.NONE)
        val input = "alice@example.com Bearer abc123 192.168.1.1 token=x"
        assertEquals(input, none.redact(input))
    }

    @Test
    fun `presets expose DEFAULT and NONE`() {
        assertEquals("[EMAIL]", LogRedactorPresets.DEFAULT.redact("a@b.co"))
        assertNotEquals(LogRedactorPresets.DEFAULT.redact("a@b.co"), LogRedactorPresets.NONE.redact("a@b.co"))
    }
}
