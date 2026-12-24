package andromedvn.logscoped.ui

import java.io.File
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LauncherIconGeometryTest {
    @Test
    fun `launcher foreground uses balanced midpoint after owner feedback`() {
        // Owner rejected 0.70 as too large and 0.34 as too small. Use their midpoint: 0.52.
        val xml = File("src/main/res/drawable-v24/ic_launcher_foreground.xml").readText()
        val scaleX = Regex("android:scaleX=\"([0-9.]+)\"").find(xml)?.groupValues?.get(1)?.toFloat()
        val scaleY = Regex("android:scaleY=\"([0-9.]+)\"").find(xml)?.groupValues?.get(1)?.toFloat()
        assertEquals(0.52f, scaleX)
        assertEquals(0.52f, scaleY)
        val scaledSpan = (119f - 5f) * scaleX!!
        assertTrue(scaledSpan > 59f && scaledSpan < 60f, "Expected balanced 59.28-unit span, got $scaledSpan")
    }

    @Test
    fun `themed launcher icon uses the same optical scale`() {
        val xml = File("src/main/res/drawable/ic_launcher_monochrome.xml").readText()
        val scaleX = Regex("android:scaleX=\"([0-9.]+)\"").find(xml)?.groupValues?.get(1)?.toFloat()
        val scaleY = Regex("android:scaleY=\"([0-9.]+)\"").find(xml)?.groupValues?.get(1)?.toFloat()
        assertEquals(0.52f, scaleX)
        assertEquals(0.52f, scaleY)
    }
}
