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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import andromedvn.logscope.dev.AccessSimulationPolicy

private enum class AccessView { NEEDED, GRANTED, ADB }

@Composable
fun FinalMixAccessErrorScreen(
    shizukuAvailable: Boolean,
    permissionGranted: Boolean,
    onRequestPermission: () -> Unit,
    onUseAdb: () -> Unit,
    onBack: () -> Unit,
) {
    AccessScreen(
        view = if (permissionGranted) AccessView.GRANTED else AccessView.NEEDED,
        simulated = false,
        shizukuAvailable = shizukuAvailable,
        hasPermission = permissionGranted,
        onViewChange = { item ->
            when (item) {
                AccessView.ADB -> onUseAdb()
                AccessView.GRANTED -> if (permissionGranted) onBack() else onRequestPermission()
                AccessView.NEEDED -> onBack()
            }
        },
        onRequestPermission = onRequestPermission,
        onUseAdb = onUseAdb,
        onBack = onBack,
    )
}

@Composable
fun FinalMixAdbHelpScreen(hasPermission: Boolean, onCheck: () -> Unit, onBack: () -> Unit) {
    AccessScreen(
        view = AccessView.ADB,
        simulated = false,
        shizukuAvailable = hasPermission,
        hasPermission = hasPermission,
        onViewChange = { item ->
            when (item) {
                AccessView.ADB -> Unit
                AccessView.GRANTED -> if (hasPermission) onBack() else onCheck()
                AccessView.NEEDED -> onBack()
            }
        },
        onRequestPermission = onCheck,
        onUseAdb = {},
        onBack = onBack,
    )
}

/**
 * Developer-only preview of the Capture access screen. It never asks for,
 * grants, or revokes a permission: the segmented control only changes which
 * state is drawn on screen.
 */
@Composable
fun SimulatedAccessScreen(onBack: () -> Unit) {
    var viewName by remember { mutableStateOf(AccessSimulationPolicy.INITIAL_VIEW) }
    val view = when (AccessSimulationPolicy.normalize(viewName)) {
        "granted" -> AccessView.GRANTED
        "adb" -> AccessView.ADB
        else -> AccessView.NEEDED
    }
    AccessScreen(
        view = view,
        simulated = true,
        shizukuAvailable = true,
        hasPermission = true,
        onViewChange = { item -> viewName = item.name.lowercase() },
        onRequestPermission = { viewName = AccessView.GRANTED.name.lowercase() },
        onUseAdb = { viewName = AccessView.ADB.name.lowercase() },
        onBack = onBack,
    )
}

@Composable
private fun AccessScreen(
    view: AccessView,
    simulated: Boolean,
    shizukuAvailable: Boolean,
    hasPermission: Boolean,
    onViewChange: (AccessView) -> Unit,
    onRequestPermission: () -> Unit,
    onUseAdb: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(LogScopeColors.Background).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BackButton(onBack, if (simulated) "Back to developer settings" else "Back")
        Text("Capture access", style = MaterialTheme.typography.headlineMedium)
        if (simulated) {
            Text(
                AccessSimulationPolicy.banner(),
                style = MaterialTheme.typography.bodyMedium,
                color = LogScopeColors.Warning,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(LogScopeColors.Surface)
                    .padding(12.dp),
            )
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(LogScopeColors.Surface).padding(4.dp)) {
            AccessView.entries.forEach { item ->
                val label = when (item) { AccessView.NEEDED -> "Needed"; AccessView.GRANTED -> "Granted"; AccessView.ADB -> "ADB" }
                val selected = item == view
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(50))
                        .background(if (selected) LogScopeColors.Background else Color.Transparent)
                        .clickable(enabled = !selected || simulated) {
                            when (item) {
                                AccessView.ADB -> if (simulated) onViewChange(item) else onUseAdb()
                                AccessView.GRANTED -> if (simulated) onViewChange(item) else if (hasPermission) onBack() else onRequestPermission()
                                AccessView.NEEDED -> if (simulated) onViewChange(item) else onBack()
                            }
                        }.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, color = if (selected) LogScopeColors.Text else LogScopeColors.Muted) }
            }
        }
        when (view) {
            AccessView.NEEDED -> NeededContent(shizukuAvailable, onRequestPermission, onUseAdb, simulated)
            AccessView.GRANTED -> GrantedContent(simulated)
            AccessView.ADB -> AdbContent(onRequestPermission, simulated)
        }
    }
}

@Composable
private fun NeededContent(
    shizukuAvailable: Boolean,
    onRequestPermission: () -> Unit,
    onUseAdb: () -> Unit,
    simulated: Boolean,
) {
    AccessHero(
        "!",
        if (simulated) "Log Scoped needs log access (preview)" else "Log Scoped needs log access",
        "Only Shizuku or an explicit ADB grant can read other apps’ logs. There is no silent or unrestricted system-log route.",
        LogScopeColors.Danger,
    )
    AccessSwitchRow("Shizuku", if (shizukuAvailable) "Available" else "Not detected", shizukuAvailable)
    if (shizukuAvailable) {
        WarmButton(if (simulated) "Simulate permission grant" else "Request Shizuku permission", onRequestPermission)
    } else {
        Text("Install Shizuku from its official source, start its service, then open Log Scoped again.", color = LogScopeColors.Muted)
    }
    WarmOutlinedButton(if (simulated) "Preview the ADB grant screen" else "Use ADB grant instead", onUseAdb)
}

@Composable
private fun GrantedContent(simulated: Boolean) {
    if (simulated) {
        AccessHero(
            "✓",
            "Capture would be active",
            "Simulated preview. No permission was requested and nothing on this phone was changed.",
            LogScopeColors.Accent,
        )
        LedgerCard(listOf("State" to "Active (preview)", "Latest" to "Live feed", "Access" to "Shizuku"))
        Text(AccessSimulationPolicy.banner(), color = LogScopeColors.Warning)
    } else {
        AccessHero("✓", "Capture is active", "Log access is granted. Per-app logs and deterministic incidents remain on this phone.", LogScopeColors.Success)
        LedgerCard(listOf("State" to "Active", "Latest" to "Live feed", "Access" to "Shizuku"))
        Text("Return to Apps to inspect isolated feeds.", color = LogScopeColors.Muted)
    }
}

@Composable
private fun AdbContent(onCheck: () -> Unit, simulated: Boolean) {
    AccessHero(
        "⌘",
        if (simulated) "ADB grant preview" else "Grant once over ADB",
        if (simulated) {
            "Reference only. Viewing or copying this command grants nothing on this phone."
        } else {
            "Shizuku is optional. Use this one-shot grant when Shizuku is unavailable or off."
        },
        LogScopeColors.Accent,
    )
    SectionLabel("Command")
    EvidenceCard("adb shell pm grant andromedvn.logscope android.permission.READ_LOGS")
    val clipboard = LocalClipboardManager.current
    WarmOutlinedButton(if (simulated) "Copy reference command" else "Copy ADB command", {
        clipboard.setText(AnnotatedString("adb shell pm grant andromedvn.logscope android.permission.READ_LOGS"))
    })
    Text("Run the exact command from a trusted computer. Then verify the explicit grant.", color = LogScopeColors.Muted)
    WarmButton(if (simulated) "Simulate: permission granted" else "I've granted — verify & start", onCheck)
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
