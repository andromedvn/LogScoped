package andromedvn.logscope.ai

enum class RedactionCategory {
    AUTHORIZATION,
    API_KEY,
    BEARER_TOKEN,
    COOKIE,
    SECRET_ASSIGNMENT,
    URL_USERINFO,
    EMAIL,
    IP_ADDRESS,
    PHONE,
    DEVICE_IDENTIFIER,
}

enum class TruncationReason {
    LINE_LIMIT,
    BYTE_LIMIT,
}

data class PreparedExcerpt(
    val payload: String,
    val redactionCounts: Map<RedactionCategory, Int>,
    val truncated: Boolean,
    val truncationReasons: Set<TruncationReason>,
)

class AiExcerptPreparer {
    fun prepare(input: String): PreparedExcerpt {
        val counts = mutableMapOf<RedactionCategory, Int>()
        var payload = AUTHORIZATION_HEADER.replace(input) { match ->
            counts.increment(RedactionCategory.AUTHORIZATION)
            match.groupValues[1] + "[REDACTED:AUTHORIZATION]"
        }
        payload = API_KEY.replace(payload) { match ->
            counts.increment(RedactionCategory.API_KEY)
            match.groupValues[1] + "[REDACTED:API_KEY]"
        }
        payload = BEARER_TOKEN.replace(payload) {
            counts.increment(RedactionCategory.BEARER_TOKEN)
            "[REDACTED:BEARER_TOKEN]"
        }
        payload = COOKIE_HEADER.replace(payload) { match ->
            counts.increment(RedactionCategory.COOKIE)
            match.groupValues[1] + "[REDACTED:COOKIE]"
        }
        payload = SECRET_ASSIGNMENT.replace(payload) { match ->
            counts.increment(RedactionCategory.SECRET_ASSIGNMENT)
            val originalValue = match.groupValues[2]
            val marker = "[REDACTED:SECRET_ASSIGNMENT]"
            val replacement = if (
                originalValue.length >= 2 &&
                (originalValue.first() == '"' || originalValue.first() == '\'') &&
                originalValue.last() == originalValue.first()
            ) {
                originalValue.first() + marker + originalValue.last()
            } else {
                marker
            }
            match.groupValues[1] + replacement
        }
        payload = URL_USERINFO.replace(payload) { match ->
            counts.increment(RedactionCategory.URL_USERINFO)
            match.groupValues[1] + "[REDACTED:URL_USERINFO]@"
        }
        payload = EMAIL.replace(payload) {
            counts.increment(RedactionCategory.EMAIL)
            "[REDACTED:EMAIL]"
        }
        payload = IPV4.replace(payload) { match ->
            if (isValidIpv4(match.value)) {
                counts.increment(RedactionCategory.IP_ADDRESS)
                "[REDACTED:IP_ADDRESS]"
            } else {
                match.value
            }
        }
        payload = IPV6.replace(payload) { match ->
            if (isValidIpv6(match.value)) {
                counts.increment(RedactionCategory.IP_ADDRESS)
                "[REDACTED:IP_ADDRESS]"
            } else {
                match.value
            }
        }
        payload = PHONE_ASSIGNMENT.replace(payload) { match ->
            if (isValidPhoneCandidate(match.groupValues[2], requireFormatting = false)) {
                counts.increment(RedactionCategory.PHONE)
                match.groupValues[1] + "[REDACTED:PHONE]"
            } else {
                match.value
            }
        }
        payload = PHONE_CANDIDATE.replace(payload) { match ->
            if (isValidPhoneCandidate(match.value, requireFormatting = true)) {
                counts.increment(RedactionCategory.PHONE)
                "[REDACTED:PHONE]"
            } else {
                match.value
            }
        }
        payload = DEVICE_IDENTIFIER.replace(payload) { match ->
            counts.increment(RedactionCategory.DEVICE_IDENTIFIER)
            match.groupValues[1] + "[REDACTED:DEVICE_IDENTIFIER]"
        }

        val lines = payload.split('\n')
        if (lines.size > MAX_LINES) {
            val retainedText = lines.take(MAX_LINES - 1).joinToString("\n")
            val lineLimitedPayload = retainedText + "\n[TRUNCATED:LINE_LIMIT]"
            if (lineLimitedPayload.toByteArray(Charsets.UTF_8).size > MAX_UTF8_BYTES) {
                val marker = "\n[TRUNCATED:LINE_LIMIT+BYTE_LIMIT]"
                val contentBudget = MAX_UTF8_BYTES - marker.toByteArray(Charsets.UTF_8).size
                return PreparedExcerpt(
                    takeUtf8Bytes(retainedText, contentBudget) + marker,
                    counts,
                    truncated = true,
                    truncationReasons = setOf(
                        TruncationReason.LINE_LIMIT,
                        TruncationReason.BYTE_LIMIT,
                    ),
                )
            }
            return PreparedExcerpt(
                lineLimitedPayload,
                counts,
                truncated = true,
                truncationReasons = setOf(TruncationReason.LINE_LIMIT),
            )
        }
        if (payload.toByteArray(Charsets.UTF_8).size > MAX_UTF8_BYTES) {
            val marker = "\n[TRUNCATED:BYTE_LIMIT]"
            val contentBudget = MAX_UTF8_BYTES - marker.toByteArray(Charsets.UTF_8).size
            val truncatedPayload = takeUtf8Bytes(payload, contentBudget) + marker
            return PreparedExcerpt(
                truncatedPayload,
                counts,
                truncated = true,
                truncationReasons = setOf(TruncationReason.BYTE_LIMIT),
            )
        }
        return PreparedExcerpt(
            payload,
            counts,
            truncated = false,
            truncationReasons = emptySet(),
        )
    }

    private fun takeUtf8Bytes(value: String, maxBytes: Int): String {
        val result = StringBuilder()
        var usedBytes = 0
        var index = 0
        while (index < value.length) {
            val codePoint = value.codePointAt(index)
            val codePointText = String(Character.toChars(codePoint))
            val codePointBytes = codePointText.toByteArray(Charsets.UTF_8).size
            if (usedBytes + codePointBytes > maxBytes) break
            result.append(codePointText)
            usedBytes += codePointBytes
            index += Character.charCount(codePoint)
        }
        return result.toString()
    }

    private fun isValidPhoneCandidate(value: String, requireFormatting: Boolean): Boolean {
        val digitCount = value.count { it.isDigit() }
        if (digitCount !in 10..15) return false
        if (!requireFormatting) return true
        return value.startsWith("+") ||
            value.any { it == ' ' || it == '-' || it == '(' || it == ')' || it == '/' } ||
            value.count { it == '.' } >= 2
    }

    private fun isValidIpv4(value: String): Boolean {
        val octets = value.split('.')
        return octets.size == 4 && octets.all { octet ->
            octet.isNotEmpty() && (octet.toIntOrNull() ?: -1) in 0..255
        }
    }

    private fun isValidIpv6(value: String): Boolean {
        val compressionIndex = value.indexOf("::")
        if (compressionIndex >= 0 && compressionIndex != value.lastIndexOf("::")) return false

        fun validGroups(text: String): List<String>? {
            if (text.isEmpty()) return emptyList()
            val groups = text.split(':')
            return groups.takeIf { groupList ->
                groupList.all { group ->
                    group.length in 1..4 && group.all { char ->
                        char.isDigit() || char.lowercaseChar() in 'a'..'f'
                    }
                }
            }
        }

        if (compressionIndex < 0) return validGroups(value)?.size == 8
        val head = validGroups(value.substring(0, compressionIndex)) ?: return false
        val tail = validGroups(value.substring(compressionIndex + 2)) ?: return false
        return head.size + tail.size < 8
    }

    private fun MutableMap<RedactionCategory, Int>.increment(category: RedactionCategory) {
        this[category] = getOrElse(category) { 0 } + 1
    }

    private companion object {
        const val MAX_LINES = 120
        const val MAX_UTF8_BYTES = 32_768
        val AUTHORIZATION_HEADER = Regex("(?im)(\\bAuthorization\\s*:\\s*)[^\\r\\n]+")
        val API_KEY = Regex("(?i)(\\b(?:x-api-key|api[_-]?key)\\b\\s*[:=]\\s*)[^\\s,;]+")
        val BEARER_TOKEN = Regex("(?i)\\bBearer\\s+[A-Za-z0-9._~+/=-]+")
        val COOKIE_HEADER = Regex("(?im)(\\b(?:Set-)?Cookie\\s*:\\s*)[^\\r\\n]+")
        val SECRET_ASSIGNMENT = Regex(
            "(?i)(\\b(?:password|passwd|pwd|secret|client[_-]?secret|" +
                "access[_-]?token|refresh[_-]?token|session[_-]?token|auth[_-]?token|" +
                "token|private[_-]?key)\\b\\s*[:=]\\s*)" +
                "(\"[^\"\\r\\n]*\"|'[^'\\r\\n]*'|[^\\s,;]+)",
        )
        val URL_USERINFO = Regex("\\b([A-Za-z][A-Za-z0-9+.-]*://)[^/\\s@]+@")
        val EMAIL = Regex(
            "(?<![A-Za-z0-9.!#$%&'*+/?^_`{|}~-])" +
                "[A-Za-z0-9.!#$%&'*+/?^_`{|}~-]+@" +
                "[A-Za-z0-9](?:[A-Za-z0-9.-]*[A-Za-z0-9])?\\.[A-Za-z]{2,63}",
        )
        val IPV4 = Regex("(?<![\\w.:])(?:\\d{1,3}\\.){3}\\d{1,3}(?![\\w.:])")
        val IPV6 = Regex(
            "(?<![A-Za-z0-9:])(?:[0-9A-Fa-f]{0,4}:){2,7}" +
                "[0-9A-Fa-f]{0,4}(?![A-Za-z0-9:])",
        )
        val PHONE_ASSIGNMENT = Regex(
            "(?i)(\\b(?:phone(?:[_-]?number)?|mobile|tel(?:ephone)?)\\b\\s*[:=]\\s*)" +
                "(\\+?[0-9][0-9 .()/-]{7,}[0-9])",
        )
        val PHONE_CANDIDATE = Regex(
            "(?<![A-Za-z0-9.+/-])\\+?[0-9][0-9 .()/-]{7,}[0-9](?![A-Za-z0-9./:-])",
        )
        val DEVICE_IDENTIFIER = Regex(
            "(?i)(\\b(?:android[_-]?id|device[_-]?id|imei|imsi|" +
                "serial(?:[_-]?(?:number|no))?|mac(?:[_-]?address)?|" +
                "advertising[_-]?id|ad[_-]?id)\\b\\s*[:=]\\s*)" +
                "(\"[^\"\\r\\n]*\"|'[^'\\r\\n]*'|[^\\s,;]+)",
        )
    }
}
