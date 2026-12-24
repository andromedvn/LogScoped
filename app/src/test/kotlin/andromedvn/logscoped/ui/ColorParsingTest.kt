package andromedvn.logscoped.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ColorParsingTest {
    @Test
    fun `parses and formats 6-digit hex and rejects malformed input`() {
        assertEquals(0xFFFF8000L, parseHexColor("#ff8000"))
        assertEquals("#FF8000", formatHexColor(0xFFFF8000L))
        assertNull(parseHexColor("#GGG"))
        assertNull(parseHexColor("#123"))
    }

    @Test
    fun `produces exact HAT tone 6, tone 80, and tone 90 for FF8000`() {
        val palette = generateMonochromaticHexPalette(0xFFFF8000L)
        assertEquals("#1F0F00", formatHexColor(palette.background))
        assertEquals("#FFCC99", formatHexColor(palette.primary))
        assertEquals("#FFE6CC", formatHexColor(palette.onSurface))
    }
}
