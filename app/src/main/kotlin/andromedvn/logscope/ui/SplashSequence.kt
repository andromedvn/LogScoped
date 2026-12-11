package andromedvn.logscope.ui

import androidx.compose.ui.geometry.Offset

/**
 * Exact launch geometry approved by the owner: the selected P1 optical translation and W1 stroke weights.
 */
data class SplashGeometry(
    val logTranslateDp: Offset,
    val arcStrokeDp: Float,
    val tickStrokeDp: Float,
    val logStrokeDp: Float,
    val opticalScale: Float,
) {
    companion object {
        val P1_W1 = SplashGeometry(
            logTranslateDp = Offset(x = 2f, y = -2f),
            arcStrokeDp = 6.6f,
            tickStrokeDp = 4.4f,
            logStrokeDp = 5.5f,
            opticalScale = 0.70f,
        )
    }
}

data class SplashProgress(
    val arcs: Float,
    val ticks: Float,
    val log: Float,
    val complete: Boolean,
)

/**
 * One-shot Lock-on launch sequence. Arcs rotate into alignment, the crosshair contracts,
 * and the Log strokes resolve last. The sequence always settles; it never loops.
 */
enum class SplashSequence(val durationMs: Long) {
    LOCK_ON(durationMs = 1_450L);

    fun progressAt(elapsedMs: Long): SplashProgress {
        val elapsed = elapsedMs.coerceAtLeast(0L)
        return SplashProgress(
            arcs = fraction(elapsed, fromMs = 0L, toMs = 650L),
            ticks = fraction(elapsed, fromMs = 280L, toMs = 730L),
            log = fraction(elapsed, fromMs = 680L, toMs = 1_450L),
            complete = elapsed >= durationMs,
        )
    }

    fun finished(): SplashProgress = SplashProgress(
        arcs = 1f,
        ticks = 1f,
        log = 1f,
        complete = true,
    )

    fun rotationDegrees(progress: SplashProgress): Float = 18f * (1f - progress.arcs)

    private fun fraction(elapsedMs: Long, fromMs: Long, toMs: Long): Float {
        if (toMs <= fromMs) return if (elapsedMs >= toMs) 1f else 0f
        return ((elapsedMs - fromMs).toFloat() / (toMs - fromMs).toFloat()).coerceIn(0f, 1f)
    }
}
