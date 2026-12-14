package andromedvn.logscope.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PackageIcon(packageName: String, label: String, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val context = LocalContext.current
    val icon = produceState<ImageBitmap?>(initialValue = null, key1 = packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.packageManager.getApplicationIcon(packageName).toBitmap(width = 128, height = 128).asImageBitmap()
            }.getOrNull()
        }
    }.value
    if (icon == null) {
        AppMonogram(label, modifier.size(size))
    } else {
        Image(
            bitmap = icon,
            contentDescription = "$label app icon",
            modifier = modifier.size(size).clip(RoundedCornerShape(size * 0.23f)),
            contentScale = ContentScale.Fit,
        )
    }
}

@Composable
fun RootHeader(
    title: String,
    subtitle: String,
    brandAccessory: @Composable RowScope.() -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Log Scoped", style = MaterialTheme.typography.titleLarge)
            brandAccessory()
        }
        trailing()
    }
    Column(modifier = Modifier.padding(top = 12.dp, bottom = 14.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = LogScopeColors.Muted)
    }
}

@Composable
fun EvidenceCard(text: String, muted: Boolean = false) {
    SelectionContainer {
        Box(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(LogScopeColors.Surface)
                .border(1.dp, LogScopeColors.Border, RoundedCornerShape(12.dp)).padding(12.dp),
        ) {
            Text(text, style = MaterialTheme.typography.labelMedium, color = if (muted) LogScopeColors.Muted else LogScopeColors.Text, softWrap = true)
        }
    }
}

@Composable
fun LedgerCard(rows: List<Pair<String, String>>) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(LogScopeColors.Surface)
            .border(1.dp, LogScopeColors.Border, RoundedCornerShape(12.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        rows.forEach { (label, value) ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = LogScopeColors.Muted)
                Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun EmptyState(title: String, body: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 42.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(body, color = LogScopeColors.Muted)
        if (actionLabel != null && onAction != null) WarmOutlinedButton(actionLabel, onAction)
    }
}

@Composable
fun FinalMixBottomNav(selected: String, onApps: () -> Unit, onIncidents: () -> Unit, onRecordings: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(LogScopeColors.Surface).navigationBarsPadding().padding(horizontal = 12.dp)) {
        RootNavItem("Apps", selected == "apps", onApps, Modifier.weight(1f)) { Icon(Icons.Outlined.Apps, contentDescription = null, tint = if (selected == "apps") LogScopeColors.AccentStrong else LogScopeColors.Faint) }
        RootNavItem("Incidents", selected == "incidents", onIncidents, Modifier.weight(1f)) { Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = if (selected == "incidents") LogScopeColors.AccentStrong else LogScopeColors.Faint) }
        RootNavItem("Recordings", selected == "recordings", onRecordings, Modifier.weight(1f)) { Icon(Icons.Outlined.Album, contentDescription = null, tint = if (selected == "recordings") LogScopeColors.AccentStrong else LogScopeColors.Faint) }
    }
}

@Composable
private fun RootNavItem(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: @Composable () -> Unit) {
    Column(
        modifier = modifier.heightIn(min = 64.dp).clickable(onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(modifier = Modifier.padding(bottom = 2.dp)) { icon() }
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) LogScopeColors.AccentStrong else LogScopeColors.Faint, maxLines = 1)
    }
}
