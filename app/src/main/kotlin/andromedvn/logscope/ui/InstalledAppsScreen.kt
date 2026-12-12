package andromedvn.logscope.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import andromedvn.logscope.access.AccessBackend
import andromedvn.logscope.apps.AppIdentity
import andromedvn.logscope.apps.filterInstalledApps

@Composable
fun InstalledAppsScreen(
    apps: List<AppIdentity>,
    backend: AccessBackend,
    onApp: (AppIdentity) -> Unit,
    onAccess: () -> Unit,
    onIncidents: () -> Unit,
    onRecordings: () -> Unit,
    onSettings: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val visibleApps = filterInstalledApps(apps, query)
    Column(Modifier.fillMaxSize().background(LogScopeColors.Background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Log Scoped", style = MaterialTheme.typography.titleLarge)
                StatusPill(
                    text = if (backend == AccessBackend.SHIZUKU) "Shizuku" else "ADB session",
                    color = LogScopeColors.Success,
                    modifier = Modifier.clickable(onClick = onAccess),
                )
            }
            IconButton(onClick = onSettings) {
                Icon(Icons.Default.Settings, contentDescription = "Settings")
            }
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text("Installed apps", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Choose an app to inspect its isolated log feed.",
                style = MaterialTheme.typography.bodyLarge,
                color = LogScopeColors.Muted,
                modifier = Modifier.padding(top = 5.dp, bottom = 13.dp),
            )
            TextButton(onClick = onRecordings) { Text("Recordings") }
            WarmSearchField(query, { query = it }, "Search name or package")
            SectionLabel("${visibleApps.size} apps · current user")
        }
        if (visibleApps.isEmpty()) {
            Text(
                if (apps.isEmpty()) "No installed apps found." else "No apps match this search.",
                modifier = Modifier.padding(24.dp),
                color = LogScopeColors.Muted,
            )
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                items(visibleApps, key = AppIdentity::packageName) { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onApp(app) }
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AppMonogram(app.label)
                        Column(Modifier.weight(1f)) {
                            Text(app.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                app.packageName,
                                style = MaterialTheme.typography.labelMedium,
                                color = LogScopeColors.Faint,
                            )
                        }
                        Text("UID ${app.uid}", style = MaterialTheme.typography.labelMedium, color = LogScopeColors.Muted)
                    }
                }
            }
        }
        LogScopeBottomNav("apps", onApps = {}, onIncidents = onIncidents)
    }
}
