package andromedvn.logscoped.ui

import androidx.compose.ui.geometry.Offset
import kotlin.math.cos
import kotlin.math.exp

/**
 * Exact launch geometry approved by the owner: the selected P1 optical translation and W1 stroke weights.
 */
data class SplashGeometry(
    val canvasDp: Float,
    val displayScale: Float,
    val contentScale: Float,
    val logTranslateDp: Offset,
    val arcStrokeDp: Float,
    val tickStrokeDp: Float,
    val logStrokeDp: Float,
) {
    val finalContentWidthDp: Float
        get() = TickOuterSpanUnits * contentScale * displayScale

    companion object {
        const val TickOuterSpanUnits = 118.4f

        val P1_W1 = SplashGeometry(
            canvasDp = 124f,
            displayScale = 1.6f,
            // Matches HAT's 91.2dp-wide splash artwork after its 1.6x display scale.
            contentScale = 0.4814189f,
            logTranslateDp = Offset(x = 2f, y = -2f),
            arcStrokeDp = 6.6f,
            tickStrokeDp = 4.4f,
            logStrokeDp = 5.5f,
        )
    }
}

data class SplashArcProgress(
    val opacity: Float,
    val rotationDegrees: Float,
)

data class SplashTickProgress(
    val opacity: Float,
    val contraction: Float,
)

data class SplashFrameProgress(
    val arcs: List<SplashArcProgress>,
    val ticks: List<SplashTickProgress>,
    val logParts: List<Float>,
    val complete: Boolean,
)

/**
 * One-shot Lock-on launch sequence. Arcs rotate into alignment, the crosshair contracts,
 * and the Log strokes resolve last. The sequence always settles; it never loops.
 */
enum class SplashSequence(val durationMs: Long) {
    LOCK_ON(durationMs = 1_450L);

    fun frameAt(elapsedMs: Long): SplashFrameProgress {
        val elapsed = elapsedMs.coerceAtLeast(0L)
        if (elapsed >= durationMs) return finishedFrame()
        val arcs = List(4) { index ->
            val start = index * 60L
            val rotationProgress = fraction(elapsed, start, start + 650L)
            val sign = if (index % 2 == 0) -1f else 1f
            SplashArcProgress(
                opacity = easeOutCubic(fraction(elapsed, start, start + 280L)),
                rotationDegrees = sign * 18f * (1f - spring(rotationProgress)),
            )
        }
        val ticks = List(4) { index ->
            val start = 280L + index * 50L
            val eased = easeOutCubic(fraction(elapsed, start, start + 450L))
            SplashTickProgress(opacity = eased, contraction = eased)
        }
        val logParts = List(4) { index ->
            val start = 680L + index * 120L
            easeOutCubic(fraction(elapsed, start, start + 300L))
        }
        return SplashFrameProgress(
            arcs = arcs,
            ticks = ticks,
            logParts = logParts,
            complete = elapsed >= durationMs,
        )
    }

    fun finishedFrame(): SplashFrameProgress = SplashFrameProgress(
        arcs = List(4) { SplashArcProgress(opacity = 1f, rotationDegrees = 0f) },
        ticks = List(4) { SplashTickProgress(opacity = 1f, contraction = 1f) },
        logParts = List(4) { 1f },
        complete = true,
    )

    private fun easeOutCubic(value: Float): Float {
        val clamped = value.coerceIn(0f, 1f)
        val remaining = 1f - clamped
        return 1f - remaining * remaining * remaining
    }

    private fun spring(value: Float): Float {
        val clamped = value.coerceIn(0f, 1f).toDouble()
        return (1.0 - exp(-6.0 * clamped) * cos(9.0 * clamped)).toFloat()
    }

    private fun fraction(elapsedMs: Long, fromMs: Long, toMs: Long): Float {
        if (toMs <= fromMs) return if (elapsedMs >= toMs) 1f else 0f
        return ((elapsedMs - fromMs).toFloat() / (toMs - fromMs).toFloat()).coerceIn(0f, 1f)
    }
}
