package andromedvn.logscope.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import andromedvn.logscope.dev.AccessSimulationPolicy

/**
 * Hidden developer surface. It is not reachable from the normal navigation;
 * the owner unlocks it from Settings by tapping the version label several
 * times. Nothing here changes device permissions.
 */
@Composable
fun DevSettingsScreen(
    onSimulateAccess: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(LogScopeColors.Background).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BackButton(onBack, "Back to settings")
        Text("Developer", style = MaterialTheme.typography.headlineMedium, color = LogScopeColors.Text)
        Text(
            "Hidden diagnostics. These tools never grant, revoke, or request a permission on this phone.",
            style = MaterialTheme.typography.bodyMedium,
            color = LogScopeColors.Muted,
        )
        SettingsGroup("Access simulation") {
            SettingsActionItem(
                title = "Simulate access screen",
                subtitle = "${AccessSimulationPolicy.banner()}. Opens the Capture access screen so you can re-check every state.",
                onClick = onSimulateAccess,
            )
        }
        SettingsGroup("Build") {
            LedgerCard(listOf(
                "Version" to "0.1.0 (1)",
                "Package" to "andromedvn.logscope",
                "Mode" to "developer preview",
            ))
        }
    }
}
