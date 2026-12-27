package andromedvn.logscoped.ui

import java.io.File
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LauncherIconGeometryTest {
    @Test
    fun `launcher foreground matches readme composition scale`() {
        // 114 x 0.54 = 61.6 units: inside the 37.9-unit safe-zone radius (75.8 diameter)
        // while matching neighboring icons optically on the home screen.
        val xml = File("src/main/res/drawable-v24/ic_launcher_foreground.xml").readText()
        val scaleX = Regex("android:scaleX=\"([0-9.]+)\"").find(xml)?.groupValues?.get(1)?.toFloat()
        val scaleY = Regex("android:scaleY=\"([0-9.]+)\"").find(xml)?.groupValues?.get(1)?.toFloat()
        assertEquals(0.54f, scaleX)
        assertEquals(0.54f, scaleY)
        val scaledSpan = (119f - 5f) * scaleX!!
        assertTrue(scaledSpan > 60f && scaledSpan < 63f, "Expected 61.6-unit span at 0.54, got $scaledSpan")
    }

    @Test
    fun `themed launcher icon uses the same optical scale`() {
        val xml = File("src/main/res/drawable/ic_launcher_monochrome.xml").readText()
        val scaleX = Regex("android:scaleX=\"([0-9.]+)\"").find(xml)?.groupValues?.get(1)?.toFloat()
        val scaleY = Regex("android:scaleY=\"([0-9.]+)\"").find(xml)?.groupValues?.get(1)?.toFloat()
        assertEquals(0.54f, scaleX)
        assertEquals(0.54f, scaleY)
    }
}
