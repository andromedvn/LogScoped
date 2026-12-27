package andromedvn.logscoped.utils

/**
 * Pure, dependency-free JSON pretty printer (no org.json, so it is usable from JVM unit tests).
 *
 * Only the first [MAX_INSPECT_CHARS] characters of the input are inspected. Parsing starts at the
 * first `{` or `[`; anything before it (e.g. a log prefix) is ignored. Returns null when the input
 * is not valid JSON or contains no JSON object/array. Trailing content after a complete JSON value
 * is tolerated.
 */
object JsonFormatting {
    private const val MAX_INSPECT_CHARS = 16384

    fun formatPrettyJson(message: String): String? {
        val input = message.take(MAX_INSPECT_CHARS)
        val startIdx = input.indexOfFirst { it == '{' || it == '[' }
        if (startIdx < 0) return null
        val parser = JsonParser(input.substring(startIdx))
        val value = try { parser.parseValue() } catch (_: Exception) { return null }
        if (value == null) return null
        return buildString {
            prettyPrint(value, 0, this)
        }
    }

    private sealed interface JValue
    private data class JObject(val fields: LinkedHashMap<String, JValue>) : JValue
    private data class JArray(val items: List<JValue>) : JValue
    private data class JString(val value: String) : JValue
    private data class JNumber(val raw: String) : JValue
    private object JTrue : JValue
    private object JFalse : JValue
    private object JNull : JValue

    private class JsonParser(private val source: String) {
        private var pos = 0

        fun parseValue(): JValue? {
            skipWhitespace()
            return if (pos >= source.length) null else when (source[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> JString(parseString() ?: return null)
                '-', '0', '1', '2', '3', '4', '5', '6', '7', '8', '9' -> JNumber(parseNumber() ?: return null)
                else -> parseLiteral() ?: return null
            }
        }

        private fun skipWhitespace() {
            while (pos < source.length && source[pos].isWhitespace()) pos++
        }

        private fun parseObject(): JValue {
            expect('{')
            val fields = LinkedHashMap<String, JValue>()
            skipWhitespace()
            if (peek() == '}') { pos++; return JObject(fields) }
            while (true) {
                skipWhitespace()
                val key = parseString() ?: fail("expected string key")
                skipWhitespace()
                expect(':')
                val value = parseValue() ?: fail("expected object value")
                fields[key] = value
                skipWhitespace()
                when (peek()) {
                    ',' -> { pos++; continue }
                    '}' -> { pos++; return JObject(fields) }
                    else -> fail("expected ',' or '}'")
                }
            }
        }

        private fun parseArray(): JValue {
            expect('[')
            val items = mutableListOf<JValue>()
            skipWhitespace()
            if (peek() == ']') { pos++; return JArray(items) }
            while (true) {
                skipWhitespace()
                val value = parseValue() ?: fail("expected array value")
                items.add(value)
                skipWhitespace()
                when (peek()) {
                    ',' -> { pos++; continue }
                    ']' -> { pos++; return JArray(items) }
                    else -> fail("expected ',' or ']'")
                }
            }
        }

        private fun parseString(): String? {
            expect('"')
            val out = StringBuilder()
            while (true) {
                if (pos >= source.length) return null
                val c = source[pos]
                pos++
                when (c) {
                    '"' -> return out.toString()
                    '\\' -> out.append(readEscape() ?: return null)
                    else -> if (c.code <= 0x1F) return null else out.append(c)
                }
            }
        }

        private fun readEscape(): String? {
            if (pos >= source.length) return null
            return when (source[pos].let { pos++; it }) {
                '"' -> "\""; '\\' -> "\\"; '/' -> "/"; 'b' -> "\b"; '\u000C' -> "\u000C"
                'n' -> "\n"; 'r' -> "\r"; 't' -> "\t"
                'u' -> readUnicode()
                else -> null
            }
        }

        private fun readUnicode(): String? {
            if (pos + 4 > source.length) return null
            val hex = source.substring(pos, pos + 4)
            pos += 4
            val code: Int
            try { code = Integer.parseInt(hex, 16) } catch (_: NumberFormatException) { return null }
            return when {
                code in 0xD800..0xDBFF && pos + 6 <= source.length && isLowSurrogateEscaped() -> {
                    val lowHex = source.substring(pos + 2, pos + 6)
                    pos += 6
                    val low: Int
                    try { low = Integer.parseInt(lowHex, 16) } catch (_: NumberFormatException) { return null }
                    if (low !in 0xDC00..0xDFFF) return null
                    val supplementary = 0x10000 + (code - 0xD800) * 0x400 + (low - 0xDC00)
                    return String(Character.toChars(supplementary))
                }
                else -> String(Character.toChars(code))
            }
        }

        private fun isLowSurrogateEscaped(): Boolean =
            source.regionMatches(pos, "\\u", 0, 2)

        private fun parseNumber(): String? {
            val start = pos
            if (peek() == '-') pos++
            if (!readDigits()) return null
            if (peek() == '.') {
                pos++
                if (!readDigits()) return null
            }
            if (peek() == 'e' || peek() == 'E') {
                pos++
                if (peek() == '+' || peek() == '-') pos++
                if (!readDigits()) return null
            }
            return source.substring(start, pos)
        }

        private fun readDigits(): Boolean {
            val start = pos
            while (pos < source.length && source[pos] in '0'..'9') pos++
            return pos > start
        }

        private fun parseLiteral(): JValue? {
            val start = pos
            while (pos < source.length && source[pos].isLetter()) pos++
            return when (source.substring(start, pos)) {
                "true" -> JTrue
                "false" -> JFalse
                "null" -> JNull
                else -> null
            }
        }

        private fun peek(): Char = if (pos < source.length) source[pos] else '\u0000'

        private fun expect(c: Char) {
            skipWhitespace()
            if (pos >= source.length || source[pos] != c) fail("expected '$c'")
            pos++
        }

        private fun fail(msg: String): Nothing = throw IllegalArgumentException(msg)
    }

    private fun prettyPrint(value: JValue, indent: Int, out: StringBuilder) {
        val pad = "  ".repeat(indent)
        val childPad = "  ".repeat(indent + 1)
        when (value) {
            is JObject -> {
                if (value.fields.isEmpty()) { out.append("{}"); return }
                out.append("{\n")
                val entries = value.fields.entries
                entries.forEachIndexed { i, entry ->
                    val (key, v) = entry
                    out.append(childPad).append(encodeString(key)).append(": ")
                    prettyPrint(v, indent + 1, out)
                    out.append(if (i < entries.size - 1) ",\n" else "\n")
                }
                out.append(pad).append("}")
            }
            is JArray -> {
                if (value.items.isEmpty()) { out.append("[]"); return }
                out.append("[\n")
                value.items.forEachIndexed { i, v ->
                    out.append(childPad)
                    prettyPrint(v, indent + 1, out)
                    out.append(if (i < value.items.size - 1) ",\n" else "\n")
                }
                out.append(pad).append("]")
            }
            is JString -> out.append(encodeString(value.value))
            is JNumber -> out.append(value.raw)
            JTrue -> out.append("true")
            JFalse -> out.append("false")
            JNull -> out.append("null")
        }
    }

    private fun encodeString(value: String): String = buildString {
        append('"')
        for (c in value) {
            when (c) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (c.code <= 0x1F) append("\\u%04X".format(c.code)) else append(c)
            }
        }
        append('"')
    }
}
