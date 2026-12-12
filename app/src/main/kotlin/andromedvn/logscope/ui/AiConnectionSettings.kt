package andromedvn.logscope.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun AiConnectionFields(
    endpoint: String,
    onEndpointChange: (String) -> Unit,
    model: String,
    onModelChange: (String) -> Unit,
    credential: String,
    onCredentialChange: (String) -> Unit,
    credentialSaved: Boolean,
    onSave: () -> Unit,
    onForget: () -> Unit,
) {
    SectionLabel("Endpoint")
    WarmSearchField(endpoint, onEndpointChange, "https://api.openai.com/v1")
    SectionLabel("Model")
    WarmSearchField(model, onModelChange, "Model name")
    SectionLabel("Credential")
    OutlinedTextField(
        value = credential,
        onValueChange = onCredentialChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(if (credentialSaved) "Credential saved; enter to replace" else "User-provided API key") },
        visualTransformation = PasswordVisualTransformation(),
        singleLine = true,
    )
    Text("AES-GCM encrypted with Android Keystore. Never included in previews, logs, or exports.", color = LogScopeColors.Muted)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 10.dp)) {
        WarmOutlinedButton("Save settings & credential", onSave)
        if (credentialSaved) {
            TextButton(onClick = onForget) { Text("Forget saved credential") }
        }
    }
}
