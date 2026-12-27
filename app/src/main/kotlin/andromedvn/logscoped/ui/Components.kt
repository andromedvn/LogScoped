package andromedvn.logscoped.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

fun Modifier.verticalFadingEdges(
    canScrollUp: Boolean,
    canScrollDown: Boolean,
    topEdgeHeight: Dp = 14.dp,
    bottomEdgeHeight: Dp = 26.dp,
): Modifier = graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        if (canScrollUp) {
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), 0f, topEdgeHeight.toPx()), blendMode = BlendMode.DstIn)
        }
        if (canScrollDown) {
            drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), size.height - bottomEdgeHeight.toPx(), size.height), blendMode = BlendMode.DstIn)
        }
    }

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    showDot: Boolean = true,
    pulseDot: Boolean = false,
) {
    val dotAlpha = if (showDot && pulseDot) {
        val transition = rememberInfiniteTransition(label = "status-pulse")
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.3f,
            animationSpec = infiniteRepeatable(tween(900, easing = DvnMotion.SilkyEasing), RepeatMode.Reverse),
            label = "dot-alpha",
        ).value
    } else 1f
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.10f))
            .border(1.dp, color.copy(alpha = 0.50f), RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (showDot) {
            Box(Modifier.size(6.dp).alpha(dotAlpha).clip(CircleShape).background(color))
        }
        Text(text, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1, softWrap = false)
    }
}

@Composable
fun CompactBadge(text: String, color: Color = LogScopedColors.Muted, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.10f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 6.dp, vertical = 1.5.dp),
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, lineHeight = 11.sp, letterSpacing = 0.3.sp),
        color = color,
        maxLines = 1,
        softWrap = false,
    )
}

@Composable
fun SmallBadge(text: String, color: Color = LogScopedColors.Muted) = CompactBadge(text, color)

@Composable
fun DvnHollowTube(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = LogScopedColors.Accent,
    height: Dp = DvnDimens.TubeHeight,
) {
    val target = if (progress.isNaN()) 0f else progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(DvnMotion.MS_MORPH, easing = DvnMotion.SilkyEasing),
        label = "hollow-tube",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(50))
            .border(1.dp, color.copy(alpha = 0.26f), RoundedCornerShape(50)),
    ) {
        if (animated > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(animated.coerceAtLeast(0.03f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(color.copy(alpha = 0.24f))
                    .border(1.2.dp, color, RoundedCornerShape(50)),
            )
        }
    }
}

@Composable
fun <T> HatPillSelector(
    options: List<Pair<String, T>>,
    selected: T,
    modifier: Modifier = Modifier,
    onSelect: (T) -> Unit,
) {
    require(options.isNotEmpty())
    val selectedIndex = options.indexOfFirst { it.second == selected }.coerceAtLeast(0)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(50))
            .border(1.dp, LogScopedColors.Accent.copy(alpha = 0.50f), RoundedCornerShape(50))
            .padding(4.dp)
            .selectableGroup(),
    ) {
        val itemWidth = maxWidth / options.size
        val indicatorOffset by animateDpAsState(
            targetValue = itemWidth * selectedIndex,
            animationSpec = tween(DvnMotion.MS_QUICK, easing = DvnMotion.SilkyEasing),
            label = "pill-indicator",
        )
        Box(
            Modifier
                .offset(x = indicatorOffset)
                .width(itemWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(LogScopedColors.Accent.copy(alpha = 0.16f))
                .border(2.dp, LogScopedColors.Accent, RoundedCornerShape(50)),
        )
        Row(Modifier.fillMaxSize()) {
            options.forEach { (label, value) ->
                val isSelected = value == selected
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .selectable(
                            selected = isSelected,
                            onClick = { onSelect(value) },
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = LogScopedColors.Accent),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) LogScopedColors.Accent else LogScopedColors.Accent.copy(alpha = 0.60f),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
fun DvnPillSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 21.dp else 3.dp,
        animationSpec = tween(DvnMotion.MS_QUICK, easing = DvnMotion.SilkyEasing),
        label = "pill-switch",
    )
    Box(
        modifier = modifier
            .size(width = 46.dp, height = 26.dp)
            .clip(RoundedCornerShape(50))
            .background(if (checked) LogScopedColors.Accent.copy(alpha = 0.16f) else Color.Transparent)
            .border(
                1.6.dp,
                if (checked) LogScopedColors.Accent else LogScopedColors.Text.copy(alpha = 0.28f),
                RoundedCornerShape(50),
            ),
    ) {
        Box(
            Modifier
                .offset(x = thumbOffset, y = 4.dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(if (checked) LogScopedColors.Accent else LogScopedColors.Text.copy(alpha = 0.36f)),
        )
    }
}

@Composable
fun HatSquareToggle(checked: Boolean, modifier: Modifier = Modifier) {
    Box(modifier = modifier.size(48.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (checked) LogScopedColors.Accent.copy(alpha = 0.10f) else Color.Transparent)
                .border(
                    1.6.dp,
                    if (checked) LogScopedColors.Accent else LogScopedColors.Text.copy(alpha = 0.34f),
                    RoundedCornerShape(6.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.5.dp)).background(LogScopedColors.Accent))
            }
        }
    }
}

@Composable
fun CompactFilterChip(
    text: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: Color = LogScopedColors.Accent,
    leadingIcon: ImageVector? = null,
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(50))
            .clickable(
                onClick = onClick,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = tone),
            )
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .height(32.dp)
                .clip(RoundedCornerShape(50))
                .background(if (active) tone.copy(alpha = 0.16f) else Color.Transparent)
                .border(1.dp, if (active) tone else tone.copy(alpha = 0.38f), RoundedCornerShape(50))
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(13.dp), tint = if (active) tone else LogScopedColors.Muted)
            }
            Text(
                text,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                color = if (active) tone else LogScopedColors.Muted,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
fun AppMonogram(label: String, modifier: Modifier = Modifier, size: Dp = DvnDimens.IconWellSize) {
    val words = label.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val text = when {
        label.length <= 2 -> label.uppercase()
        words.size > 1 -> words.take(2).joinToString("") { it.first().uppercase() }
        else -> label.take(2).uppercase()
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(DvnDimens.RadiusWell))
            .background(LogScopedColors.Accent.copy(alpha = 0.15f))
            .border(1.dp, LogScopedColors.Border, RoundedCornerShape(DvnDimens.RadiusWell)),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = LogScopedColors.Accent)
    }
}

@Composable
fun WarmButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    critical: Boolean = false,
    leadingIcon: ImageVector? = null,
    tone: Color = LogScopedColors.Accent,
) {
    val shape = RoundedCornerShape(DvnDimens.RadiusCard)
    val fillAlpha = if (critical) 0.22f else 0.18f
    val stroke = if (critical) 2.dp else 1.6.dp
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = DvnDimens.MinTouch)
            .alpha(if (enabled) 1f else 0.38f)
            .clip(shape)
            .background(tone.copy(alpha = fillAlpha))
            .border(stroke, tone, shape)
            .clickable(
                enabled = enabled,
                onClick = onClick,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = tone),
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(16.dp), tint = tone)
            }
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = tone,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun WarmOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    tone: Color = LogScopedColors.Muted,
) {
    val shape = RoundedCornerShape(DvnDimens.RadiusCard)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = DvnDimens.MinTouch)
            .alpha(if (enabled) 1f else 0.38f)
            .clip(shape)
            .background(Color.Transparent)
            .border(1.dp, tone.copy(alpha = 0.45f), shape)
            .clickable(
                enabled = enabled,
                onClick = onClick,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = tone),
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(16.dp), tint = tone)
            }
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = tone,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun WarmSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = LogScopedColors.Muted) },
        placeholder = { Text(placeholder, color = LogScopedColors.Faint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        shape = RoundedCornerShape(50),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = LogScopedColors.Accent,
            unfocusedBorderColor = LogScopedColors.Border,
            focusedTextColor = LogScopedColors.Text,
            unfocusedTextColor = LogScopedColors.Text,
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
        ),
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
            color = LogScopedColors.Accent,
            maxLines = 1,
            softWrap = false,
        )
        HorizontalDivider(modifier = Modifier.weight(1f), thickness = 1.dp, color = LogScopedColors.Accent.copy(alpha = 0.28f))
    }
}

@Composable
fun DvnOutlinedDialog(
    onDismissRequest: () -> Unit,
    title: String,
    tone: Color = LogScopedColors.Accent,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp)
                    .clip(RoundedCornerShape(DvnDimens.RadiusOuter))
                    .background(LogScopedColors.Background)
                    .border(2.dp, tone, RoundedCornerShape(DvnDimens.RadiusOuter))
                    .padding(22.dp),
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    color = tone,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(14.dp))
                content()
            }
        }
    }
}

@Composable
fun DvnDottedReceiptRow(label: String, value: String, valueColor: Color = LogScopedColors.Text) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = LogScopedColors.Faint,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            ".".repeat(48),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelSmall,
            color = LogScopedColors.Accent.copy(alpha = 0.28f),
            maxLines = 1,
        )
        Text(
            value,
            modifier = Modifier.widthIn(max = 190.dp),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
            color = valueColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun BackIconButton(onClick: () -> Unit, description: String, modifier: Modifier = Modifier) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(48.dp).semantics { this.contentDescription = description },
    ) {
        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, tint = LogScopedColors.Text)
    }
}

@Composable
fun VerticalSpace(height: Int) {
    Spacer(Modifier.height(height.dp))
}

/**
 * Shared top-right header action button: plain bold label text only (no border,
 * fill, or icon), tone-colored, with a 44dp+ touch target and the disabled look.
 */
@Composable
fun DvnHeaderActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: Color = LogScopedColors.Accent,
    enabled: Boolean = true,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = 44.dp)
            .alpha(if (enabled) 1f else 0.38f),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = tone,
            maxLines = 1,
            softWrap = false,
        )
    }
}
