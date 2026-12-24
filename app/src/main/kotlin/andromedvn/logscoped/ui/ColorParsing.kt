package andromedvn.logscoped.ui

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Pure-Kotlin HSL engine identical to HAT's generateMonochromaticDark(seed). */
data class HatTonalHex(
    val background: Long,
    val surface: Long,
    val primary: Long,
    val onPrimary: Long,
    val primaryContainer: Long,
    val onPrimaryContainer: Long,
    val onBackground: Long,
    val onSurface: Long,
    val surfaceVariant: Long,
    val onSurfaceVariant: Long,
    val outline: Long,
)

fun parseHexColor(input: String): Long? {
    val cleaned = input.trim().removePrefix("#")
    if (cleaned.length != 6 && cleaned.length != 8) return null
    if (!cleaned.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }) return null
    val value = cleaned.toLongOrNull(16) ?: return null
    return if (cleaned.length == 6) 0xFF000000L or value else value
}

fun formatHexColor(argb: Long): String = String.format(Locale.ROOT, "#%06X", 0xFFFFFFL and argb)

fun generateMonochromaticHexPalette(seedArgb: Long): HatTonalHex {
    val hsl = argbToHsl(seedArgb)
    fun tone(percent: Int): Long = hslToArgb(hsl[0], hsl[1], (percent / 100f).coerceIn(0f, 1f))
    val t6 = tone(6)
    val t20 = tone(20)
    val t30 = tone(30)
    val t60 = tone(60)
    val t80 = tone(80)
    val t90 = tone(90)
    return HatTonalHex(
        background = t6,
        surface = t6,
        primary = t80,
        onPrimary = t20,
        primaryContainer = t30,
        onPrimaryContainer = t90,
        onBackground = t90,
        onSurface = t90,
        surfaceVariant = t30,
        onSurfaceVariant = t80,
        outline = t60,
    )
}

private fun argbToHsl(argb: Long): FloatArray {
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    val l = (max + min) / 2f
    if (delta == 0f) return floatArrayOf(0f, 0f, l)
    val s = delta / (1f - abs(2f * l - 1f))
    val h = when (max) {
        r -> ((g - b) / delta) % 6f
        g -> (b - r) / delta + 2f
        else -> (r - g) / delta + 4f
    } * 60f
    return floatArrayOf(if (h < 0f) h + 360f else h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
}

private fun hslToArgb(h: Float, s: Float, l: Float): Long {
    val c = (1f - abs(2f * l - 1f)) * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = l - c / 2f
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    val r = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255).toLong()
    val g = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255).toLong()
    val b = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255).toLong()
    return 0xFF000000L or (r shl 16) or (g shl 8) or b
}
