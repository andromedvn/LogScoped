package andromedvn.logscope.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import andromedvn.logscope.access.AccessBackend
import andromedvn.logscope.ai.AndroidKeystoreCredentialVault
import andromedvn.logscope.ai.AiSettingsStore
import andromedvn.logscope.dev.DevSettingsPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    backend: AccessBackend,
    includeDeviceInfo: Boolean,
    onIncludeDeviceInfoChange: (Boolean) -> Unit,
    onAccess: () -> Unit,
    onBack: () -> Unit,
    onOpenDevSettings: () -> Unit,
    settingsStore: AiSettingsStore,
    credentialVault: AndroidKeystoreCredentialVault,
) {
    val initialSettings = remember { settingsStore.load() }
    var endpoint by remember { mutableStateOf(initialSettings.endpoint) }
    var model by remember { mutableStateOf(initialSettings.model) }
    var credential by remember { mutableStateOf("") }
    var credentialSaved by remember { mutableStateOf(credentialVault.hasCredential()) }
    var status by remember { mutableStateOf<String?>(null) }
    var versionTaps by remember { mutableStateOf(0) }
    var devUnlocked by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val accessSubtitle = if (backend == AccessBackend.SHIZUKU) {
        "Shizuku is active. Review access or use ADB fallback."
    } else {
        "ADB session is active. Review access or switch to Shizuku."
    }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        BackButton(onBack, "Back to apps")
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            Text("APP CONFIGURATION", style = MaterialTheme.typography.labelMedium, color = LogScopeColors.Accent)
            Text("Settings", style = MaterialTheme.typography.headlineMedium, color = LogScopeColors.Text)
        }
        SettingsGroup("Capture & access") {
            SettingsActionItem("Log access", accessSubtitle, onAccess)
            SettingsToggleItem(
                title = "Include device info in ZIP exports",
                subtitle = "Add Android version, device model, and Log Scoped version to ZIP exports.",
                checked = includeDeviceInfo,
                onCheckedChange = onIncludeDeviceInfoChange,
            )
        }
        SettingsGroup("AI reports") {
            Text(
                "Configure the connection used only after you explicitly send a redacted incident.",
                style = MaterialTheme.typography.bodyMedium,
                color = LogScopeColors.Muted,
            )
            AiConnectionFields(
                endpoint = endpoint,
                onEndpointChange = { endpoint = it; status = null },
                model = model,
                onModelChange = { model = it; status = null },
                credential = credential,
                onCredentialChange = { credential = it; status = null },
                credentialSaved = credentialSaved,
                onSave = {
                    if (credential.isBlank() && !credentialSaved) {
                        status = "Enter a credential first, or save one on the AI report screen."
                        return@AiConnectionFields
                    }
                    scope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) {
                                settingsStore.save(endpoint, model)
                                if (credential.isNotBlank()) credentialVault.saveCredential(credential)
                            }
                        }.onSuccess {
                            credential = ""
                            credentialSaved = credentialVault.hasCredential()
                            status = "AI settings saved. No request was sent."
                        }.onFailure {
                            status = "Settings could not be saved. No request was sent."
                        }
                    }
                },
                onForget = {
                    credentialVault.clear()
                    credentialSaved = false
                    status = "Credential forgotten."
                },
            )
            status?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = LogScopeColors.Muted) }
        }
        SettingsGroup("About") {
            Text(
                "Log Scoped 0.1.0",
                style = MaterialTheme.typography.bodyLarge,
                color = LogScopeColors.Text,
                modifier = Modifier.clickable {
                    versionTaps = DevSettingsPolicy.nextTapCount(versionTaps)
                    if (DevSettingsPolicy.isUnlocked(versionTaps)) {
                        devUnlocked = true
                        versionTaps = 0
                    }
                },
            )
            if (DevSettingsPolicy.shouldShowProgress(versionTaps)) {
                Text(
                    "${DevSettingsPolicy.tapsRemaining(versionTaps)} more taps to open developer settings",
                    style = MaterialTheme.typography.labelMedium,
                    color = LogScopeColors.Faint,
                )
            }
            Text(
                "Local evidence console. Logs, incidents, and recordings stay on this phone until you export or explicitly send them.",
                style = MaterialTheme.typography.bodyMedium,
                color = LogScopeColors.Muted,
            )
        }
        if (devUnlocked) {
            SettingsGroup("Developer") {
                SettingsActionItem(
                    "Open developer settings",
                    "Hidden diagnostics and the access-screen simulator.",
                    onOpenDevSettings,
                )
            }
        }
    }
}
