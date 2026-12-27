package andromedvn.logscoped.utils

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FilterPresetCodecTest {

    @Test
    fun `round trip preserves all fields`() {
        val preset = FilterPreset(
            name = "errors only",
            minimumLevel = "ERROR",
            exactLevels = listOf("ERROR", "FATAL"),
            tag = "Sync",
            hiddenTags = listOf("Adapter", "View"),
            query = "timeout",
            caseSensitive = true,
        )
        val encoded = FilterPresetCodec.encode(preset)
        val decoded = FilterPresetCodec.decode(encoded)
        assertEquals(preset, decoded)
    }

    @Test
    fun `round trip with null tag and empty lists`() {
        val preset = FilterPreset("all", "VERBOSE", emptyList(), null, emptyList(), "", false)
        assertEquals(preset, FilterPresetCodec.decode(FilterPresetCodec.encode(preset)))
    }

    @Test
    fun `invalid input returns null`() {
        assertNull(FilterPresetCodec.decode("not json"))
        assertNull(FilterPresetCodec.decode("{}"))
        assertNull(FilterPresetCodec.decode("{bad"))
        assertNull(FilterPresetCodec.decode("{\"name\":\"x\"}"))
    }

    @Test
    fun `escapes are preserved through round trip`() {
        val preset = FilterPreset("\"quote\"", "WARN", listOf(), "ta\"g", listOf(), "q\nes\ry", true)
        assertEquals(preset, FilterPresetCodec.decode(FilterPresetCodec.encode(preset)))
    }
}
