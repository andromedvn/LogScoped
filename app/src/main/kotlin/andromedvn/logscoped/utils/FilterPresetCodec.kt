package andromedvn.logscoped.utils

/**
 * Pure, dependency-free codec for [FilterPreset]: a hand-rolled JSON-ish string, so the store is
 * testable on JVM without org.json (org.json is unavailable on the JVM unit-test classpath).
 */
object FilterPresetCodec {
    private const val NULL = "null"

    fun encode(preset: FilterPreset): String = buildString {
        append("{\"name\":")
        appendJsonString(preset.name)
        append(",\"minimumLevel\":")
        appendJsonString(preset.minimumLevel)
        append(",\"exactLevels\":")
        appendJsonStringArray(preset.exactLevels)
        append(",\"tag\":")
        appendJsonStringOrNull(preset.tag)
        append(",\"hiddenTags\":")
        appendJsonStringArray(preset.hiddenTags)
        append(",\"query\":")
        appendJsonString(preset.query)
        append(",\"caseSensitive\":")
        append(preset.caseSensitive)
        append('}')
    }

    /** Returns null when the string is not a codec-produced FilterPreset encoding. */
    fun decode(json: String): FilterPreset? {
        try {
            val parser = CodecParser(json)
            val map = parser.parseObject() ?: return null
            val name = map["name"] ?: return null
            val minimumLevel = map["minimumLevel"] ?: return null
            val exactLevels = asStringList(map["exactLevels"]) ?: return null
            val tag = map["tag"] as? String
            val hiddenTags = asStringList(map["hiddenTags"]) ?: return null
            val query = map["query"] ?: return null
            val caseSensitive = map["caseSensitive"] as? Boolean ?: return null
            return FilterPreset(
                name = name as String,
                minimumLevel = minimumLevel as String,
                exactLevels = exactLevels,
                tag = tag,
                hiddenTags = hiddenTags,
                query = query as String,
                caseSensitive = caseSensitive,
            )
        } catch (_: Exception) {
            return null
        }
    }

    /** Parses a codec-produced JSON-ish array of strings; null on any failure. Internal test seam. */
    internal fun parseStringArray(json: String): List<String>? {
        return try {
            CodecParser(json).parseArray()?.filterIsInstance<String>()
        } catch (_: Exception) {
            null
        }
    }

    private fun asStringList(value: Any?): List<String>? =
        (value as? List<*>)?.filterIsInstance<String>()

    private fun StringBuilder.appendJsonString(value: String) {
        append('"')
        append(escapeJson(value))
        append('"')
    }

    private fun StringBuilder.appendJsonStringOrNull(value: String?) {
        if (value == null) append(NULL) else appendJsonString(value)
    }

    private fun StringBuilder.appendJsonStringArray(values: List<String>) {
        append('[')
        values.forEachIndexed { i, v ->
            if (i > 0) append(',')
            appendJsonString(v)
        }
        append(']')
    }

    private fun escapeJson(value: String): String = buildString {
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
    }

    private class CodecParser(private val s: String) {
        private var pos = 0

        fun parseObject(): Map<String, Any?>? {
            expect('{')
            val map = LinkedHashMap<String, Any?>()
            skipWs()
            if (peek() == '}') { pos++; return map }
            while (true) {
                skipWs()
                val key = parseString() ?: return null
                skipWs()
                expect(':')
                val value = parseValue() ?: return null
                map[key] = value
                skipWs()
                when (peek()) {
                    ',' -> { pos++; continue }
                    '}' -> { pos++; return map }
                    else -> return null
                }
            }
        }

        fun parseValue(): Any? {
            skipWs()
            return when (peek()) {
                '"' -> parseString()
                '{' -> parseObject()
                '[' -> parseArray()
                't', 'f' -> parseBool()
                'n' -> parseNull()
                else -> null
            }
        }

        internal fun parseArray(): List<Any?>? {
            expect('[')
            val items = mutableListOf<Any?>()
            skipWs()
            if (peek() == ']') { pos++; return items }
            while (true) {
                skipWs()
                val value = parseValue() ?: return null
                items.add(value)
                skipWs()
                when (peek()) {
                    ',' -> { pos++; continue }
                    ']' -> { pos++; return items }
                    else -> return null
                }
            }
        }

        private fun parseString(): String? {
            expect('"')
            val out = StringBuilder()
            while (true) {
                if (pos >= s.length) return null
                val c = s[pos]
                pos++
                when (c) {
                    '"' -> return out.toString()
                    '\\' -> readEscape()?.let { out.append(it) } ?: return null
                    else -> if (c.code <= 0x1F) return null else out.append(c)
                }
            }
        }

        private fun readEscape(): String? =
            if (pos >= s.length) null else when (s[pos].let { pos++; it }) {
                '"' -> "\""; '\\' -> "\\"; '/' -> "/"; 'b' -> "\b"; '\u000C' -> "\u000C"
                'n' -> "\n"; 'r' -> "\r"; 't' -> "\t"
                'u' -> readUnicode()
                else -> null
            }

        private fun readUnicode(): String? {
            if (pos + 4 > s.length) return null
            val code = Integer.parseInt(s.substring(pos, pos + 4), 16)
            pos += 4
            return String(Character.toChars(code))
        }

        private fun parseBool(): Any? {
            if (s.regionMatches(pos, "true", 0, 4)) { pos += 4; return true }
            if (s.regionMatches(pos, "false", 0, 5)) { pos += 5; return false }
            return null
        }

private object JsonNull

        private fun parseNull(): Any? {
            if (s.regionMatches(pos, "null", 0, 4)) { pos += 4; return JsonNull }
            return null
        }

        private fun skipWs() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        private fun peek(): Char = if (pos < s.length) s[pos] else '\u0000'

        private fun expect(c: Char) {
            skipWs()
            if (pos >= s.length || s[pos] != c) throw IllegalArgumentException("expected '$c'")
            pos++
        }
    }
}
