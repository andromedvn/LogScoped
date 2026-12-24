package andromedvn.logscoped.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import andromedvn.logscoped.BuildConfig
import andromedvn.logscoped.access.AccessBackend
import andromedvn.logscoped.access.CaptureState

@Composable
fun DevSettingsScreen(
    backend: AccessBackend,
    systemBufferInfo: String,
    observedApps: Int,
    captureState: CaptureState,
    savedFileCount: Int,
    incidentCount: Int,
    showPidTid: Boolean,
    verboseDiagnostics: Boolean,
    onShowPidTidChange: (Boolean) -> Unit,
    onVerboseDiagnosticsChange: (Boolean) -> Unit,
    onExportDiagnostics: () -> Unit,
    onExportCrashLogs: () -> Unit,
    onClearDiagnostics: () -> Unit,
    onBack: () -> Unit,
) {
    var confirmClear by remember { mutableStateOf(false) }
    var confirmCrash by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(LogScopedColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(DvnDimens.Gutter),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BackIconButton(onBack, "Back to Apps")
        Text("DEVELOPER MODE", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp), color = LogScopedColors.Accent)
        Text("Developer", style = MaterialTheme.typography.headlineMedium)

        SettingsGroup("Diagnostics") {
            LedgerCard(listOf(
                "Backend" to if (backend == AccessBackend.SHIZUKU) "Shizuku" else "ADB",
                "System log buffer" to systemBufferInfo,
                "Observed apps" to observedApps.toString(),
                "Capture state" to captureState.name,
                "Saved files" to savedFileCount.toString(),
                "Incidents" to incidentCount.toString(),
            ))
            SettingsToggleItem(
                title = "Show PID / TID in log rows",
                subtitle = "Adds [pid:tid] beside tags in scrolling rows.",
                checked = showPidTid,
                onCheckedChange = onShowPidTidChange,
                useSquareTick = true,
            )
            SettingsToggleItem(
                title = "Verbose stream diagnostics",
                subtitle = "Writes extra local events to diagnostic_events.txt.",
                checked = verboseDiagnostics,
                onCheckedChange = onVerboseDiagnosticsChange,
                useSquareTick = true,
            )
        }

        SettingsGroup("Exports") {
            SettingsActionItem("Export diagnostic events", "Non-fatal local errors and diagnostic lines.", onExportDiagnostics)
            SettingsActionItem("Export crash logs", "Fatal stack traces and last 50 breadcrumbs.", onExportCrashLogs)
        }

        if (BuildConfig.DEBUG) {
            SettingsGroup("Debug only") {
                DebugIncidentButton()
            }
        }

        SettingsGroup("Danger zone") {
            DangerActionCard(
                title = "Clear diagnostic logs",
                subtitle = "Deletes local crash and diagnostic log files.",
                onClick = { confirmClear = true },
            )
            DangerActionCard(
                title = "Simulate fatal crash",
                subtitle = "Opens the isolated red crash recovery screen.",
                onClick = { confirmCrash = true },
            )
        }

        SettingsGroup("Build") {
            LedgerCard(listOf(
                "Version" to "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                "Package" to "andromedvn.logscoped",
                "Network" to "None",
            ))
        }
    }

    if (confirmClear) {
        DvnOutlinedDialog(onDismissRequest = { confirmClear = false }, title = "Clear diagnostic logs?") {
            Text("Deletes all stored crash and diagnostic log files permanently.", style = MaterialTheme.typography.bodyMedium, color = LogScopedColors.Muted)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel", color = LogScopedColors.Muted) }
                TextButton(onClick = { confirmClear = false; onClearDiagnostics() }) {
                    Text("Clear", fontWeight = FontWeight.Bold, color = LogScopedColors.Danger)
                }
            }
        }
    }

    if (confirmCrash) {
        DvnOutlinedDialog(onDismissRequest = { confirmCrash = false }, title = "Simulate fatal crash?") {
            Text("Stops the app immediately and opens CrashRecoveryActivity. Saved logs and recordings stay intact.", style = MaterialTheme.typography.bodyMedium, color = LogScopedColors.Muted)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { confirmCrash = false }) { Text("Cancel", color = LogScopedColors.Muted) }
                TextButton(onClick = {
                    confirmCrash = false
                    throw RuntimeException("Diagnostic test crash initiated by user.")
                }) {
                    Text("Crash now", fontWeight = FontWeight.Bold, color = LogScopedColors.Danger)
                }
            }
        }
    }
}

@Composable
private fun DangerActionCard(title: String, subtitle: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(DvnDimens.RadiusCard)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(LogScopedColors.Danger.copy(alpha = 0.06f))
            .border(1.dp, LogScopedColors.Danger.copy(alpha = 0.55f), shape)
            .clickable(onClick = onClick)
            .padding(DvnDimens.CardPad),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = LogScopedColors.Danger)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = LogScopedColors.Muted)
    }
}
