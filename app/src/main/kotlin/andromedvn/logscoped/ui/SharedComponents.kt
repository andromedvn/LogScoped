package andromedvn.logscoped.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PackageIcon(packageName: String, label: String, modifier: Modifier = Modifier, size: Dp = DvnDimens.IconWellSize) {
    val context = LocalContext.current
    val icon = produceState<ImageBitmap?>(initialValue = null, key1 = packageName) {
        value = AppIconLoader.loadIcon(context, packageName)
    }.value
    if (icon == null) {
        AppMonogram(label, modifier, size)
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(DvnDimens.RadiusWell))
                .background(LogScopedColors.Accent.copy(alpha = 0.15f))
                .border(1.dp, LogScopedColors.Border, RoundedCornerShape(DvnDimens.RadiusWell)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = icon,
                contentDescription = "$label app icon",
                modifier = Modifier.size(size * 0.56f).clip(RoundedCornerShape(6.dp)),
                contentScale = ContentScale.Fit,
            )
        }
    }
}

@Composable
fun RootHeader(
    title: String,
    subtitle: String? = null,
    kicker: String = "LOG SCOPED",
    titleModifier: Modifier = Modifier,
    brandAccessory: @Composable RowScope.() -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {},
) {
    // The subtitle spans the full width beneath the title+action row so long lines
    // (e.g. "Kept on this phone until you delete them") never squeeze against
    // trailing header buttons.
    Column(modifier = Modifier.fillMaxWidth().then(titleModifier)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        kicker,
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                        color = LogScopedColors.Accent,
                        maxLines = 1,
                    )
                    brandAccessory()
                }
                Text(title, style = MaterialTheme.typography.headlineMedium, maxLines = 1)
            }
            trailing()
        }
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = LogScopedColors.Muted, maxLines = 1)
        }
    }
}

@Composable
fun EvidenceCard(text: String, muted: Boolean = false) {
    SelectionContainer {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(DvnDimens.RadiusCard))
                .background(Color.Transparent)
                .border(1.dp, LogScopedColors.Border, RoundedCornerShape(DvnDimens.RadiusCard))
                .padding(14.dp),
        ) {
            Text(
                text,
                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp, fontWeight = FontWeight.Normal),
                color = if (muted) LogScopedColors.Muted else LogScopedColors.Text,
                softWrap = true,
            )
        }
    }
}

@Composable
fun LedgerCard(rows: List<Pair<String, String>>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(DvnDimens.RadiusCard))
            .background(Color.Transparent)
            .border(1.dp, LogScopedColors.Border, RoundedCornerShape(DvnDimens.RadiusCard))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        rows.forEach { (label, value) -> DvnDottedReceiptRow(label, value) }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    tone: Color = LogScopedColors.Accent,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(tone.copy(alpha = 0.15f))
                .border(2.dp, tone.copy(alpha = 0.50f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(22.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = LogScopedColors.Muted, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(50))
                    .background(tone.copy(alpha = 0.16f))
                    .border(1.6.dp, tone, RoundedCornerShape(50))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelMedium, color = tone)
            }
        }
    }
}

@Composable
fun DvnFloatingDock(
    selected: String,
    onApps: () -> Unit,
    onIncidents: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = DvnDimens.Gutter, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(LogScopedColors.Background)
                .border(1.dp, LogScopedColors.Border, RoundedCornerShape(50))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            DockItem("Apps", Icons.Outlined.Apps, selected == "apps", onApps, Modifier.weight(1f))
            DockItem("Incidents", Icons.Outlined.BugReport, selected == "incidents", onIncidents, Modifier.weight(1f))
            DockItem("Saved", Icons.Outlined.Album, selected == "saved", onSaved, Modifier.weight(1f))
        }
    }
}

@Composable
private fun DockItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = if (selected) LogScopedColors.Accent else LogScopedColors.Faint
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) LogScopedColors.Accent.copy(alpha = 0.16f) else Color.Transparent)
            .then(if (selected) Modifier.border(1.6.dp, LogScopedColors.Accent, RoundedCornerShape(50)) else Modifier)
            .clickable(
                onClick = onClick,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = LogScopedColors.Accent),
            )
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = tint)
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = tint, maxLines = 1)
    }
}
