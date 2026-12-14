package andromedvn.logscope.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp

private enum class AccessView { NEEDED, GRANTED, ADB }

@Composable
fun FinalMixAccessErrorScreen(
    shizukuAvailable: Boolean,
    permissionGranted: Boolean,
    onRequestPermission: () -> Unit,
    onUseAdb: () -> Unit,
    onBack: () -> Unit,
) {
    FinalMixAccessScreen(
        view = if (permissionGranted) AccessView.GRANTED else AccessView.NEEDED,
        shizukuAvailable = shizukuAvailable,
        hasPermission = permissionGranted,
        onRequestPermission = onRequestPermission,
        onUseAdb = onUseAdb,
        onBack = onBack,
    )
}

@Composable
fun FinalMixAdbHelpScreen(hasPermission: Boolean, onCheck: () -> Unit, onBack: () -> Unit) {
    FinalMixAccessScreen(
        view = AccessView.ADB,
        shizukuAvailable = hasPermission,
        hasPermission = hasPermission,
        onRequestPermission = onCheck,
        onUseAdb = {},
        onBack = onBack,
    )
}

@Composable
private fun FinalMixAccessScreen(
    view: AccessView,
    shizukuAvailable: Boolean,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onUseAdb: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(LogScopeColors.Background).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clickable(onClick = onBack)
                .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("‹ Back", style = MaterialTheme.typography.bodyLarge, color = LogScopeColors.Text)
        }
        Text("Capture access", style = MaterialTheme.typography.headlineMedium)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(LogScopeColors.Surface).padding(4.dp)) {
            AccessView.entries.forEach { item ->
                val label = when (item) { AccessView.NEEDED -> "Needed"; AccessView.GRANTED -> "Granted"; AccessView.ADB -> "ADB" }
                val selected = item == view
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(50))
                        .background(if (selected) LogScopeColors.Background else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable(enabled = !selected) {
                            when (item) {
                                AccessView.ADB -> onUseAdb()
                                AccessView.GRANTED -> if (hasPermission) onBack() else onRequestPermission()
                                AccessView.NEEDED -> onBack()
                            }
                        }.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, color = if (selected) LogScopeColors.Text else LogScopeColors.Muted) }
            }
        }
        when (view) {
            AccessView.NEEDED -> NeededContent(shizukuAvailable, onRequestPermission, onUseAdb)
            AccessView.GRANTED -> GrantedContent()
            AccessView.ADB -> AdbContent(onRequestPermission)
        }
    }
}

@Composable
private fun NeededContent(shizukuAvailable: Boolean, onRequestPermission: () -> Unit, onUseAdb: () -> Unit) {
    AccessHero("!", "Log Scoped needs log access", "Only Shizuku or an explicit ADB grant can read other apps’ logs. There is no silent or unrestricted system-log route.", LogScopeColors.Danger)
    AccessSwitchRow("Shizuku", if (shizukuAvailable) "Available" else "Not detected", shizukuAvailable)
    if (shizukuAvailable) WarmButton("Request Shizuku permission", onRequestPermission)
    else Text("Install Shizuku from its official source, start its service, then open Log Scoped again.", color = LogScopeColors.Muted)
    WarmOutlinedButton("Use ADB grant instead", onUseAdb)
}

@Composable
private fun GrantedContent() {
    AccessHero("✓", "Capture is active", "Log access is granted. Per-app logs and deterministic incidents remain on this phone.", LogScopeColors.Success)
    LedgerCard(listOf("State" to "Active", "Latest" to "Live feed", "Access" to "Shizuku"))
    Text("Return to Apps to inspect isolated feeds.", color = LogScopeColors.Muted)
}

@Composable
private fun AdbContent(onCheck: () -> Unit) {
    AccessHero("⌘", "Grant once over ADB", "Shizuku is optional. Use this one-shot grant when Shizuku is unavailable or off.", LogScopeColors.Accent)
    SectionLabel("Command")
    EvidenceCard("adb shell pm grant andromedvn.logscope android.permission.READ_LOGS")
    val clipboard = LocalClipboardManager.current
    WarmOutlinedButton("Copy ADB command", {
        clipboard.setText(AnnotatedString("adb shell pm grant andromedvn.logscope android.permission.READ_LOGS"))
    })
    Text("Run the exact command from a trusted computer. Then verify the explicit grant.", color = LogScopeColors.Muted)
    WarmButton("I've granted — verify & start", onCheck)
}

@Composable
private fun AccessHero(symbol: String, title: String, body: String, color: androidx.compose.ui.graphics.Color) {
    Box(Modifier.size(58.dp).clip(CircleShape).background(LogScopeColors.Surface).border(1.dp, LogScopeColors.Border, CircleShape), contentAlignment = Alignment.Center) {
        Text(symbol, style = MaterialTheme.typography.headlineMedium, color = color)
    }
    Text(title, style = MaterialTheme.typography.titleLarge)
    Text(body, color = LogScopeColors.Muted)
}

@Composable
private fun AccessSwitchRow(label: String, value: String, active: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        StatusPill(value, if (active) LogScopeColors.Success else LogScopeColors.Muted)
    }
}
