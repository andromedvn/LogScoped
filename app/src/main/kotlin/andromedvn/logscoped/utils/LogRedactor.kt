package andromedvn.logscoped.utils

import kotlin.text.Regex
import kotlin.text.RegexOption.IGNORE_CASE

/**
 * Redacts secrets from log lines. Pure and dependency-free (no org.json, no Android APIs).
 *
 * Rules are applied in a fixed order (enum declaration order) so results are stable
 * regardless of caller-provided set iteration order. Default set is { EMAILS, AUTH_HEADERS,
 * KEY_VALUE_SECRETS, IP_ADDRESSES }; PHONE_NUMBERS is opt-in because phone-shaped digit runs
 * collide with epoch-millisecond timestamps.
 */
enum class RedactionRule {
    EMAILS, AUTH_HEADERS, KEY_VALUE_SECRETS, IP_ADDRESSES, PHONE_NUMBERS;

    companion object {
        val DEFAULT = setOf(EMAILS, AUTH_HEADERS, KEY_VALUE_SECRETS, IP_ADDRESSES)
        val ALL = enumValues<RedactionRule>().toSet()
        val NONE = emptySet<RedactionRule>()
    }
}

object LogRedactorPresets {
    val DEFAULT = LogRedactor()
    val NONE = LogRedactor(emptySet())
}

class LogRedactor private constructor(
    private val orderedRules: List<RedactionRule>,
) {
    constructor(rules: Set<RedactionRule> = RedactionRule.DEFAULT) :
        this(RedactionRule.values().filter { it in rules }.toList())

    fun redact(line: String): String = orderedRules.fold(line) { acc, rule -> redactRule(acc, rule) }

    private fun redactRule(line: String, rule: RedactionRule): String = when (rule) {
        RedactionRule.EMAILS -> EMAIL_RE.replace(line, "[EMAIL]")
        RedactionRule.AUTH_HEADERS -> {
            var out = HEADER_VALUE_RE.replace(line) { match ->
                "${match.groupValues[1]}: [REDACTED]"
            }
            out = BEARER_RE.replace(out, "Bearer [REDACTED]")
            out
        }
        RedactionRule.KEY_VALUE_SECRETS -> KV_SECRET_RE.replace(line) { match ->
            "${match.groupValues[1]}=[REDACTED]"
        }
        RedactionRule.IP_ADDRESSES -> {
            var out = IPV6_RE.replace(line, "[IP]")
            IPV4_RE.replace(out, "[IP]")
        }
        RedactionRule.PHONE_NUMBERS -> PHONE_RE.replace(line) { match ->
            val digits = match.groupValues[1]
            if (digits.length == 10) {
                val asLong = digits.toLongOrNull() ?: return@replace match.value
                if (asLong in 1_000_000_000L..2_000_000_000L) return@replace match.value // epoch-shaped: skip
            }
            "[PHONE]"
        }
    }

    companion object {
        private val EMAIL_RE =
            Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
        private val BEARER_RE = Regex("(?i)\\bBearer\\s+\\S+")
        private val HEADER_VALUE_RE = Regex("(?i)\\b(Authorization|Cookie)\\s*:\\s*.*")
        private val KV_SECRET_RE =
            Regex("(?i)\\b(token|password|passwd|secret|api_key|access_token)=([^&\\s]+)")
        private val IPV4_RE = Regex("\\b\\d{1,3}(?:\\.\\d{1,3}){3}\\b")
        private val IPV6_RE =
            Regex("(?<![0-9A-Fa-f:])(?:[0-9A-Fa-f]{1,4}(:[0-9A-Fa-f]{1,4}){7}|[0-9A-Fa-f]{1,4}(:[0-9A-Fa-f]{1,4})*::[0-9A-Fa-f]{1,4}(:[0-9A-Fa-f]{1,4})*|::[0-9A-Fa-f]{1,4}(:[0-9A-Fa-f]{1,4})*|[0-9A-Fa-f]{1,4}(:[0-9A-Fa-f]{1,4})*::)(?![0-9A-Fa-f:])")
        private val PHONE_RE = Regex("(?<![\\d.a-zA-Z])(\\d{9,15})(?![\\d.a-zA-Z])")
    }
}
