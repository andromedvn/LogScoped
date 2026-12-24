package andromedvn.logscoped.ui

import java.io.File
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LauncherIconGeometryTest {
    @Test
    fun `launcher foreground matches readme composition scale`() {
        // The adaptive icon layer shows about 67% of the 108dp canvas. 0.52 x 0.67 = 0.35,
        // which makes the on-device mark fill the same share of its tile as the README icon.
        val xml = File("src/main/res/drawable-v24/ic_launcher_foreground.xml").readText()
        val scaleX = Regex("android:scaleX=\"([0-9.]+)\"").find(xml)?.groupValues?.get(1)?.toFloat()
        val scaleY = Regex("android:scaleY=\"([0-9.]+)\"").find(xml)?.groupValues?.get(1)?.toFloat()
        assertEquals(0.35f, scaleX)
        assertEquals(0.35f, scaleY)
        val scaledSpan = (119f - 5f) * scaleX!!
        assertTrue(scaledSpan > 39f && scaledSpan < 41f, "Expected 39.9-unit span at 0.35, got $scaledSpan")
    }

    @Test
    fun `themed launcher icon uses the same optical scale`() {
        val xml = File("src/main/res/drawable/ic_launcher_monochrome.xml").readText()
        val scaleX = Regex("android:scaleX=\"([0-9.]+)\"").find(xml)?.groupValues?.get(1)?.toFloat()
        val scaleY = Regex("android:scaleY=\"([0-9.]+)\"").find(xml)?.groupValues?.get(1)?.toFloat()
        assertEquals(0.35f, scaleX)
        assertEquals(0.35f, scaleY)
    }
}
