package andromedvn.logscope.ui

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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
        sequence.finished()
    } else {
        sequence.progressAt((animation.value * sequence.durationMs).roundToLong())
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LogScopeColors.Background)
            .semantics { contentDescription = "Log Scoped" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(198.4.dp)) {
            drawLockOnIcon(progress, geometry)
        }
    }
}

private fun DrawScope.drawLockOnIcon(progress: SplashProgress, geometry: SplashGeometry) {
    val displayScale = size.minDimension / (SplashViewport.DP * SplashViewport.DisplayScale)
    val viewportScale = displayScale * SplashViewport.DisplayScale * geometry.opticalScale
    val center = Offset(size.width / 2f, size.height / 2f)

    fun point(x: Float, y: Float, logTranslation: Boolean = false): Offset {
        val translatedX = x + if (logTranslation) geometry.logTranslateDp.x else 0f
        val translatedY = y + if (logTranslation) geometry.logTranslateDp.y else 0f
        return Offset(
            x = center.x + (translatedX - SplashViewport.Center) * viewportScale,
            y = center.y + (translatedY - SplashViewport.Center) * viewportScale,
        )
    }

    val arcRadius = SplashGeometryValues.ArcRadius * viewportScale
    val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
    val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
    val rotation = sequenceRotation(progress)
    val arcStyle = Stroke(
        width = geometry.arcStrokeDp * viewportScale,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
    )
    SplashGeometryValues.ArcStartDegrees.forEach { startDegrees ->
        drawArc(
            color = LogScopeColors.Accent,
            startAngle = startDegrees + rotation,
            sweepAngle = SplashGeometryValues.ArcSweepDegrees,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = arcStyle,
        )
    }

    val tickOffset = SplashGeometryValues.TickContractDistance * (1f - progress.ticks)
    val tickStyle = Stroke(
        width = geometry.tickStrokeDp * viewportScale,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
    )
    SplashGeometryValues.Ticks.forEach { tick ->
        val direction = tick.direction
        val shift = Offset(direction.x * tickOffset * viewportScale, direction.y * tickOffset * viewportScale)
        drawLine(
            color = LogScopeColors.Accent,
            start = point(tick.startX, tick.startY) + shift,
            end = point(tick.endX, tick.endY) + shift,
            strokeWidth = tickStyle.width,
            cap = StrokeCap.Round,
        )
    }

    drawLog(progress.log, geometry, viewportScale, ::point)
}

private fun DrawScope.drawLog(
    progress: Float,
    geometry: SplashGeometry,
    viewportScale: Float,
    point: (Float, Float, Boolean) -> Offset,
) {
    if (progress <= 0f) return
    val color = LogScopeColors.Accent.copy(alpha = progress)
    val style = Stroke(
        width = geometry.logStrokeDp * viewportScale,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
    )

    val stem = Path().apply {
        moveTo(point(36f, 47f, true).x, point(36f, 47f, true).y)
        lineTo(point(36f, 82f, true).x, point(36f, 82f, true).y)
        lineTo(point(58f, 82f, true).x, point(58f, 82f, true).y)
    }
    drawPath(stem, color, style = style)

    drawCircle(
        color = color,
        radius = SplashGeometryValues.LetterRadius * viewportScale,
        center = point(55f, 60f, true),
        style = style,
    )
    drawCircle(
        color = color,
        radius = SplashGeometryValues.LetterRadius * viewportScale,
        center = point(78f, 60f, true),
        style = style,
    )

    val tail = Path().apply {
        val start = point(88f, 51f, true)
        val control1 = point(88f, 78f, true)
        val control2 = point(84f, 82f, true)
        val curveEnd = point(76f, 82f, true)
        val end = point(72f, 82f, true)
        moveTo(start.x, start.y)
        lineTo(point(88f, 69f, true).x, point(88f, 69f, true).y)
        cubicTo(control1.x, control1.y, control2.x, control2.y, curveEnd.x, curveEnd.y)
        lineTo(end.x, end.y)
    }
    drawPath(tail, color, style = style)
}

private fun sequenceRotation(progress: SplashProgress): Float =
    SplashSequence.LOCK_ON.rotationDegrees(progress)

private object SplashViewport {
    const val DP = 124f
    const val Center = 62f
    const val DisplayScale = 1.6f
}

private object SplashGeometryValues {
    const val ArcRadius = 45f
    const val ArcSweepDegrees = 55f
    val ArcStartDegrees = listOf(-72.5f, 17.5f, 107.5f, 197.5f)
    const val TickContractDistance = 10f
    const val LetterRadius = 10f
    val Ticks = listOf(
        Tick(62f, 5f, 62f, 13f, Offset(0f, -1f)),
        Tick(62f, 111f, 62f, 119f, Offset(0f, 1f)),
        Tick(5f, 62f, 13f, 62f, Offset(-1f, 0f)),
        Tick(111f, 62f, 119f, 62f, Offset(1f, 0f)),
    )

    data class Tick(
        val startX: Float,
        val startY: Float,
        val endX: Float,
        val endY: Float,
        val direction: Offset,
    )
}
