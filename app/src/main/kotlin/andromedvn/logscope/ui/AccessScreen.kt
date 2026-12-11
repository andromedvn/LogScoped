package andromedvn.logscope.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun AccessErrorScreen(
    shizukuAvailable: Boolean,
    permissionGranted: Boolean,
    onRequest: () -> Unit,
    onRetry: () -> Unit,
    onAdb: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(LogScopeColors.Background).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatusPill("Capture paused", LogScopeColors.Danger)
        Text("Log Scoped", style = MaterialTheme.typography.titleLarge)
        Text(
            when {
                !shizukuAvailable -> "Shizuku isn't running"
                !permissionGranted -> "Log Scoped needs log access"
                else -> "Log access is interrupted"
            },
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            when {
                !shizukuAvailable -> "Start Shizuku, then reconnect. Saved history remains on this phone. Log Scoped has not switched to a weaker access path."
                !permissionGranted -> "Shizuku is running, but Log Scoped is not authorized. Grant access in Shizuku to read per-app logs. There is no normal Android permission-prompt alternative."
                else -> "Reconnect to resume per-app capture."
            },
            color = LogScopeColors.Muted,
        )
        Column(Modifier.padding(vertical = 8.dp)) {
            StateRow("Shizuku service", if (shizukuAvailable) "Running" else "Not running")
            StateRow("Shizuku permission", if (permissionGranted) "Granted" else "Needed")
            StateRow("Saved history", "Available offline")
            StateRow("AI uploads", "Always manual")
        }
        WarmButton(if (shizukuAvailable && !permissionGranted) "Grant in Shizuku" else "Open Shizuku", onRequest)
        WarmOutlinedButton("Check again", onRetry)
        TextButton(onClick = onAdb, modifier = Modifier.fillMaxWidth()) { Text("Use ADB grant instead") }
    }
}

@Composable
fun AdbHelpScreen(hasPermission: Boolean, onCheck: () -> Unit, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(LogScopeColors.Background).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatusPill("ADB fallback · session limited", LogScopeColors.Warning)
        Text("Grant, then approve while visible", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Run this once from a trusted computer. Android 13+ may also ask you to approve log access while Log Scoped is on screen.",
            color = LogScopeColors.Muted,
        )
        SelectionContainer {
            Text(
                "adb shell pm grant andromedvn.logscope android.permission.READ_LOGS",
                modifier = Modifier.fillMaxWidth().background(LogScopeColors.Surface).padding(12.dp),
                style = MaterialTheme.typography.labelMedium,
                color = LogScopeColors.AccentStrong,
            )
        }
        Text(
            "Not equivalent to Shizuku: a new session or expired approval can pause ADB capture. Log Scoped shows that state instead of pretending background access is guaranteed.",
            color = LogScopeColors.Muted,
        )
        StateRow("READ_LOGS", if (hasPermission) "Granted" else "Not granted")
        WarmButton("I granted access — check again", onCheck)
        WarmOutlinedButton("Back to Shizuku setup", onBack)
    }
}

@Composable
private fun StateRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = LogScopeColors.Muted)
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}
