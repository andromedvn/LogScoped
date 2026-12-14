package andromedvn.logscope.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import andromedvn.logscope.ai.AiReport
import andromedvn.logscope.ai.AiReportStore
import andromedvn.logscope.ai.AiRequestBuilder
import andromedvn.logscope.ai.AiSettingsStore
import andromedvn.logscope.ai.AndroidKeystoreCredentialVault
import andromedvn.logscope.ai.OpenAiReportClient
import andromedvn.logscope.ai.PreparedAiRequest
import andromedvn.logscope.ai.SavedAiReport
import andromedvn.logscope.incidents.IncidentGroup
import andromedvn.logscope.incidents.OfflineIncidentSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AiReportScreen(
    group: IncidentGroup,
    settingsStore: AiSettingsStore,
    credentialVault: AndroidKeystoreCredentialVault,
    reportStore: AiReportStore,
    onBack: () -> Unit,
) {
    val initial = remember { settingsStore.load() }
    var endpoint by remember { mutableStateOf(initial.endpoint) }
    var model by remember { mutableStateOf(initial.model) }
    var credential by remember { mutableStateOf("") }
    var credentialSaved by remember { mutableStateOf(credentialVault.hasCredential()) }
    var prepared by remember { mutableStateOf<PreparedAiRequest?>(null) }
    var report by remember { mutableStateOf<AiReport?>(null) }
    var savedReport by remember { mutableStateOf<SavedAiReport?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val builder = remember { AiRequestBuilder() }
    val client = remember { OpenAiReportClient() }

    LaunchedEffect(group.signature) {
        savedReport = withContext(Dispatchers.IO) { reportStore.get(group.signature) }
    }

    fun prepareRequest() {
        error = null
        runCatching {
            settingsStore.save(endpoint, model)
            builder.prepare(group, endpoint, model)
        }.onSuccess { prepared = it }.onFailure { error = it.message ?: "Could not prepare the request" }
    }

    fun sendOnce() {
        val request = prepared ?: return
        if (!credentialSaved || sending) return
        sending = true
        error = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val secret = credentialVault.loadCredential() ?: error("Credential is unavailable")
                    client.send(request, secret)
                }
            }
            result.onSuccess { report = it }.onFailure {
                error = when (it) {
                    is andromedvn.logscope.ai.AiReportException -> it.message
                    else -> "AI request failed. Check the endpoint, credential, and network."
                }
            }
            sending = false
        }
    }

    fun saveReport() {
        val current = report ?: return
        scope.launch(Dispatchers.IO) {
            reportStore.save(SavedAiReport(group.signature, current.model, current.createdAt, current.text))
        }
    }

    Column(Modifier.fillMaxSize().background(LogScopeColors.Background).verticalScroll(rememberScrollState()).padding(16.dp)) {
        TextButton(onClick = onBack) { Text("← Back to incident") }
        Text("AI incident report", style = MaterialTheme.typography.headlineMedium)
        Text(group.title, color = LogScopeColors.Muted)
        Text(group.packages.joinToString(), style = MaterialTheme.typography.labelMedium, color = LogScopeColors.Faint)
        Text("Offline by default. Preparing a request never sends it.", color = LogScopeColors.Muted)
        AiConnectionFields(
            endpoint = endpoint,
            onEndpointChange = { endpoint = it; prepared = null },
            model = model,
            onModelChange = { model = it; prepared = null },
            credential = credential,
            onCredentialChange = { credential = it },
            credentialSaved = credentialSaved,
            onSave = {
                if (credential.isNotBlank()) {
                    scope.launch(Dispatchers.IO) {
                        runCatching {
                            settingsStore.save(endpoint, model)
                            credentialVault.saveCredential(credential)
                        }.onSuccess {
                            credential = ""
                            credentialSaved = true
                        }.onFailure { error = "Credential could not be saved" }
                    }
                } else {
                    settingsStore.save(endpoint, model)
                    error = "Enter a credential first, or use the saved one."
                }
            },
            onForget = { credentialVault.clear(); credentialSaved = false },
        )
        WarmButton("Prepare redacted request", ::prepareRequest)
        prepared?.let { request ->
            SectionLabel("Redaction summary")
            Text(
                "${request.redactionCounts.values.sum()} replacements · ${request.excerpt.toByteArray().size} UTF-8 bytes" +
                    if (request.truncated) " · truncated ${request.truncationReasons}" else "",
                color = LogScopeColors.Muted,
            )
            SectionLabel("Exact redacted excerpt")
            EvidenceCard(request.excerpt)
            SectionLabel("Exact JSON body (no credential)")
            SelectionContainer { Text(request.body, style = MaterialTheme.typography.labelMedium, color = LogScopeColors.Muted) }
            WarmButton(
                if (sending) "Sending once…" else "Send once to endpoint",
                ::sendOnce,
                enabled = !sending && credentialSaved,
            )
        }
        error?.let { Text(it, color = LogScopeColors.Danger, modifier = Modifier.padding(vertical = 10.dp)) }
        val text = report?.text ?: savedReport?.text
        text?.let {
            SectionLabel(if (report != null) "Unsaved AI response" else "Saved AI report")
            SelectionContainer { Text(it) }
            if (report != null) WarmOutlinedButton("Save this report on this phone", ::saveReport)
        }
        SectionLabel("Offline deterministic summary")
        Text(OfflineIncidentSummary.summarize(group), color = LogScopeColors.Muted)
    }
}
