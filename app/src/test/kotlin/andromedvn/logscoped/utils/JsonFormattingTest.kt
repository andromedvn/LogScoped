package andromedvn.logscoped.utils

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertNotNull

class JsonFormattingTest {

    @Test
    fun `pretty prints a flat object`() {
        assertEquals(
            """{
  "a": 1,
  "b": [
    1,
    2
  ]
}""",
            JsonFormatting.formatPrettyJson("{\"a\":1,\"b\":[1,2]}"),
        )
    }

    @Test
    fun `pretty prints a nested object with escapes`() {
        assertEquals(
            "{\n  \"key\": \"line with newline\\nand tab\\tand quote\"\n}",
            JsonFormatting.formatPrettyJson("""{"key": "line with newline\nand tab\tand quote"}"""),
        )
    }

    @Test
    fun `pretty prints an array at top level`() {
        assertEquals(
            """[
  1,
  "two",
  true,
  null
]""",
            JsonFormatting.formatPrettyJson("[1,\"two\",true,null]"),
        )
    }

    @Test
    fun `ignores prefix text before the first brace`() {
        assertEquals(
            "{\n  \"ok\": true\n}",
            JsonFormatting.formatPrettyJson("W1111 10:00:00.000 1234 logger.cpp:42] {\"ok\":true}"),
        )
    }

    @Test
    fun `returns null when there is no JSON object or array`() {
        assertNull(JsonFormatting.formatPrettyJson("just a plain log line"))
        assertNull(JsonFormatting.formatPrettyJson(""))
        assertNull(JsonFormatting.formatPrettyJson("nope { here"))
    }

    @Test
    fun `returns null on invalid JSON`() {
        assertNull(JsonFormatting.formatPrettyJson("{broken"))
        assertNull(JsonFormatting.formatPrettyJson("[1,2"))
        assertNull(JsonFormatting.formatPrettyJson("{\"a\":}"))
        assertNull(JsonFormatting.formatPrettyJson("{unclosed"))
    }

    @Test
    fun `handles unicode escapes`() {
        assertEquals(
            "{\n  \"greeting\": \"Hola\"\n}",
            JsonFormatting.formatPrettyJson("{\"greeting\": \"\\u0048ola\"}"),
        )
    }

    @Test
    fun `parses long input only within the first 16 KiB`() {
        val prefix = " ".repeat(16384) // no JSON within the inspected window
        assertNull(JsonFormatting.formatPrettyJson(prefix + "{\"x\":1}"))

        val completeStart = "{\"k\": \"v\"}" + "x".repeat(16384 - 100)
        assertNotNull(JsonFormatting.formatPrettyJson(completeStart + "{truncated"))
    }

    @Test
    fun `returns null when JSON is cut off past the 16 KiB window`() {
        val start = "{\"key\": \""
        val padded = start + "x".repeat(16384 - start.length)
        assertNull(JsonFormatting.formatPrettyJson(padded))
    }
}
