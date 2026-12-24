package andromedvn.logscoped.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

fun Modifier.tutorialTarget(key: String, registry: TourRegistry = AppTourRegistry): Modifier = composed {
    onGloballyPositioned { coords ->
        val rect = coords.boundsInRoot()
        if (!rect.isEmpty) registry.register(key, rect)
    }
}

@Composable
fun TourStepOverlay(
    registry: TourRegistry,
    currentStep: TourStep,
    globalIndex: Int,
    globalCount: Int,
    reducedMotion: Boolean,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onTargetAction: (String) -> Unit,
) {
    val primary = LogScopedColors.Accent
    val bg = LogScopedColors.Background
    val onSurface = LogScopedColors.Text
    val density = LocalDensity.current
    val insetPx = with(density) { 8.dp.toPx() }
    val radiusPx = with(density) { 16.dp.toPx() }
    val targetRect = registry.bounds[currentStep.targetKey]
    val hasTarget = targetRect != null && !targetRect.isEmpty
    val isTransition = currentStep.transitionKey != null
    val spec = if (reducedMotion) snap<Float>() else tween<Float>(DvnMotion.MS_MODAL, easing = DvnMotion.SilkyEasing)

    val animLeft by animateFloatAsState(if (hasTarget) targetRect!!.left - insetPx else -1f, spec, label = "cutL")
    val animTop by animateFloatAsState(if (hasTarget) targetRect!!.top - insetPx else -1f, spec, label = "cutT")
    val animRight by animateFloatAsState(if (hasTarget) targetRect!!.right + insetPx else -1f, spec, label = "cutR")
    val animBottom by animateFloatAsState(if (hasTarget) targetRect!!.bottom + insetPx else -1f, spec, label = "cutB")

    val pulseProgress = if (isTransition && !reducedMotion) {
        rememberInfiniteTransition(label = "tourPulse").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1_150, easing = DvnMotion.SilkyEasing), RepeatMode.Restart),
            label = "tourPulseT",
        ).value
    } else 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawBehind {
                drawRect(Color.Black.copy(alpha = 0.55f))
                if (hasTarget && animRight > animLeft && animBottom > animTop) {
                    val left = animLeft.coerceAtLeast(4f)
                    val top = animTop.coerceAtLeast(4f)
                    val right = animRight.coerceAtMost(size.width - 4f)
                    val bottom = animBottom.coerceAtMost(size.height - 4f)
                    drawRoundRect(
                        color = Color.Transparent,
                        topLeft = Offset(left, top),
                        size = Size((right - left).coerceAtLeast(1f), (bottom - top).coerceAtLeast(1f)),
                        cornerRadius = CornerRadius(radiusPx),
                        blendMode = BlendMode.Clear,
                    )
                    if (isTransition) {
                        val spread = if (reducedMotion) 4f else 4f + 16f * pulseProgress
                        val alpha = if (reducedMotion) 0.9f else (1f - pulseProgress) * 0.9f
                        drawRoundRect(
                            color = primary.copy(alpha = alpha),
                            topLeft = Offset(left - spread, top - spread),
                            size = Size((right - left) + spread * 2f, (bottom - top) + spread * 2f),
                            cornerRadius = CornerRadius(radiusPx + spread * 0.4f),
                            style = Stroke(width = if (reducedMotion) 2.dp.toPx() else (4f - 2f * pulseProgress).dp.toPx()),
                        )
                    }
                }
            }
            .pointerInput(currentStep.id, targetRect, isTransition) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val inCutout = targetRect?.inflate(insetPx)?.contains(down.position) == true
                    // Consume outside taps so transition steps never click wrong controls underneath.
                    if (!inCutout) {
                        down.consume()
                        waitForUpOrCancellation()?.consume()
                    } else if (isTransition) {
                        down.consume()
                        val up = waitForUpOrCancellation()
                        if (up != null) {
                            up.consume()
                            onTargetAction(currentStep.transitionKey!!)
                        }
                    }
                }
            },
    ) {
        val cardAlignment = if (currentStep.cardAtTop) Alignment.TopCenter else Alignment.BottomCenter
        Box(
            modifier = Modifier
                .align(cardAlignment)
                .fillMaxWidth()
                .then(if (currentStep.cardAtTop) Modifier.statusBarsPadding().padding(top = 14.dp) else Modifier.navigationBarsPadding().padding(bottom = 14.dp))
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(DvnDimens.RadiusOuter))
                .background(bg)
                .border(1.dp, primary, RoundedCornerShape(DvnDimens.RadiusOuter)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(primary.copy(alpha = 0.14f))
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = primary, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("TOUR ${globalIndex + 1} / $globalCount", style = MaterialTheme.typography.labelMedium, color = primary)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "Skip tour",
                        style = MaterialTheme.typography.labelMedium,
                        color = onSurface.copy(alpha = 0.62f),
                        modifier = Modifier.clickableNoRipple(onSkip).padding(vertical = 4.dp),
                    )
                }
                Spacer(Modifier.size(10.dp))
                Text(currentStep.copy, style = MaterialTheme.typography.bodyMedium, color = onSurface)
                Spacer(Modifier.size(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (globalIndex > 0) "Back" else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = onSurface.copy(alpha = 0.62f),
                        modifier = Modifier
                            .then(if (globalIndex > 0) Modifier.clickableNoRipple(onBack) else Modifier)
                            .padding(vertical = 6.dp),
                    )
                    if (isTransition) {
                        Text(
                            "Tap the glowing control",
                            style = MaterialTheme.typography.labelSmall,
                            color = primary.copy(alpha = 0.78f),
                        )
                    } else {
                        Text(
                            if (globalIndex == globalCount - 1) "Done" else "Next",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = primary,
                            modifier = Modifier.clickableNoRipple(onNext).padding(vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier = composed {
    clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick,
    )
}
