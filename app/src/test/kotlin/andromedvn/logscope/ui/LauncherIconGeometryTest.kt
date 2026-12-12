package andromedvn.logscope.ui

import java.io.File
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LauncherIconGeometryTest {
    @Test
    fun `launcher foreground matches HAT inner icon width`() {
        // HAT reference: 55.2-unit brim at 0.70 scale = 38.64 effective units.
        // Log Scoped: 119 - 5 = 114-unit tick span. 38.64 / 114 = 0.338947... -> 0.34.
        val xml = File("src/main/res/drawable-v24/ic_launcher_foreground.xml").readText()
        val scaleX = Regex("android:scaleX=\"([0-9.]+)\"").find(xml)?.groupValues?.get(1)?.toFloat()
        val scaleY = Regex("android:scaleY=\"([0-9.]+)\"").find(xml)?.groupValues?.get(1)?.toFloat()
        assertEquals(0.34f, scaleX)
        assertEquals(0.34f, scaleY)
        val scaledSpan = (119f - 5f) * scaleX!!
        assertTrue(scaledSpan > 38f && scaledSpan < 39f, "Expected HAT-like 38.64-unit span, got $scaledSpan")
    }

    @Test
    fun `themed launcher icon uses the same optical scale`() {
        val xml = File("src/main/res/drawable/ic_launcher_monochrome.xml").readText()
        val scaleX = Regex("android:scaleX=\"([0-9.]+)\"").find(xml)?.groupValues?.get(1)?.toFloat()
        val scaleY = Regex("android:scaleY=\"([0-9.]+)\"").find(xml)?.groupValues?.get(1)?.toFloat()
        assertEquals(0.34f, scaleX)
        assertEquals(0.34f, scaleY)
    }
}
