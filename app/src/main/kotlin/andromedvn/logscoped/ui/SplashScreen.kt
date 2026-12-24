package andromedvn.logscoped.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.roundToLong

/**
 * One-shot Lock-on splash using the owner-selected P1 icon and W1 stroke weights.
 * The animation settles on the exact app icon and never loops.
 */
@Composable
fun LogScopedSplashScreen(
    reducedMotion: Boolean,
    onComplete: () -> Unit,
) {
    val animation = remember { Animatable(0f) }
    val sequence = SplashSequence.LOCK_ON
    val geometry = SplashGeometry.P1_W1

    LaunchedEffect(Unit) {
        if (reducedMotion) {
            animation.snapTo(1f)
            onComplete()
        } else {
            animation.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = sequence.durationMs.toInt(),
                    easing = LinearEasing,
                ),
            )
            onComplete()
        }
    }

    val progress = if (reducedMotion) {
        sequence.finishedFrame()
    } else {
        sequence.frameAt((animation.value * sequence.durationMs).roundToLong())
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LogScopedColors.Background)
            .semantics { contentDescription = "Log Scoped" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(geometry.canvasDp.dp).scale(geometry.displayScale)) {
            drawLockOnIcon(progress, geometry)
        }
    }
}

private fun DrawScope.drawLockOnIcon(progress: SplashFrameProgress, geometry: SplashGeometry) {
    val unitPx = size.minDimension / SplashViewport.DP * geometry.contentScale
    val center = Offset(size.width / 2f, size.height / 2f)

    fun point(x: Float, y: Float, logTranslation: Boolean = false): Offset {
        val translatedX = x + if (logTranslation) geometry.logTranslateDp.x else 0f
        val translatedY = y + if (logTranslation) geometry.logTranslateDp.y else 0f
        return Offset(
            x = center.x + (translatedX - SplashViewport.Center) * unitPx,
            y = center.y + (translatedY - SplashViewport.Center) * unitPx,
        )
    }

    val arcRadius = SplashGeometryValues.ArcRadius * unitPx
    val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
    val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
    val arcStyle = Stroke(
        width = geometry.arcStrokeDp * unitPx,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
    )
    SplashGeometryValues.ArcStartDegrees.forEachIndexed { index, startDegrees ->
        val arc = progress.arcs[index]
        if (arc.opacity <= 0f) return@forEachIndexed
        drawArc(
            color = LogScopedColors.Accent.copy(alpha = arc.opacity),
            startAngle = startDegrees + arc.rotationDegrees,
            sweepAngle = SplashGeometryValues.ArcSweepDegrees,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = arcStyle,
        )
    }

    val tickStyle = Stroke(
        width = geometry.tickStrokeDp * unitPx,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
    )
    SplashGeometryValues.Ticks.forEachIndexed { index, tick ->
        val tickProgress = progress.ticks[index]
        if (tickProgress.opacity <= 0f) return@forEachIndexed
        val tickOffset = SplashGeometryValues.TickContractDistance * (1f - tickProgress.contraction) * unitPx
        val direction = tick.direction
        val shift = Offset(direction.x * tickOffset, direction.y * tickOffset)
        drawLine(
            color = LogScopedColors.Accent.copy(alpha = tickProgress.opacity),
            start = point(tick.startX, tick.startY) + shift,
            end = point(tick.endX, tick.endY) + shift,
            strokeWidth = tickStyle.width,
            cap = StrokeCap.Round,
        )
    }

    drawLog(progress.logParts, geometry, unitPx, ::point)
}

private fun DrawScope.drawLog(
    progress: List<Float>,
    geometry: SplashGeometry,
    unitPx: Float,
    point: (Float, Float, Boolean) -> Offset,
) {
    val style = Stroke(
        width = geometry.logStrokeDp * unitPx,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
    )

    val stem = Path().apply {
        val start = point(36f, 47f, true)
        val corner = point(36f, 82f, true)
        val end = point(58f, 82f, true)
        moveTo(start.x, start.y)
        lineTo(corner.x, corner.y)
        lineTo(end.x, end.y)
    }
    drawPartialPath(stem, progress[0], style)

    fun letterCircle(centerX: Float): Path = Path().apply {
        val center = point(centerX, 60f, true)
        val radius = SplashGeometryValues.LetterRadius * unitPx
        addArc(
            oval = Rect(
                left = center.x - radius,
                top = center.y - radius,
                right = center.x + radius,
                bottom = center.y + radius,
            ),
            startAngleDegrees = 180f,
            sweepAngleDegrees = -360f,
        )
    }
    drawPartialPath(letterCircle(55f), progress[1], style)
    drawPartialPath(letterCircle(78f), progress[2], style)

    val tail = Path().apply {
        val start = point(88f, 51f, true)
        val elbow = point(88f, 69f, true)
        val control1 = point(88f, 78f, true)
        val control2 = point(84f, 82f, true)
        val curveEnd = point(76f, 82f, true)
        val end = point(72f, 82f, true)
        moveTo(start.x, start.y)
        lineTo(elbow.x, elbow.y)
        cubicTo(control1.x, control1.y, control2.x, control2.y, curveEnd.x, curveEnd.y)
        lineTo(end.x, end.y)
    }
    drawPartialPath(tail, progress[3], style)
}

private fun DrawScope.drawPartialPath(path: Path, progress: Float, style: Stroke) {
    if (progress <= 0f) return
    if (progress >= 1f) {
        drawPath(path, LogScopedColors.Accent, style = style)
        return
    }
    val measure = PathMeasure()
    measure.setPath(path, false)
    val partial = Path()
    measure.getSegment(0f, measure.length * progress, partial, true)
    drawPath(partial, LogScopedColors.Accent, style = style)
}

private object SplashViewport {
    const val DP = 124f
    const val Center = 62f
}

private object SplashGeometryValues {
    const val ArcRadius = 45f
    const val ArcSweepDegrees = 55f
    val ArcStartDegrees = listOf(-72.5f, 17.5f, 107.5f, 197.5f)
    const val TickContractDistance = 10f
    const val LetterRadius = 10f
    val Ticks = listOf(
        Tick(62f, 5f, 62f, 13f, Offset(0f, -1f)),
        Tick(62f, 111f, 62f, 119f, Offset(1f, 0f)),
        Tick(5f, 62f, 13f, 62f, Offset(0f, 1f)),
        Tick(111f, 62f, 119f, 62f, Offset(-1f, 0f)),
    )

    data class Tick(
        val startX: Float,
        val startY: Float,
        val endX: Float,
        val endY: Float,
        val direction: Offset,
    )
}
