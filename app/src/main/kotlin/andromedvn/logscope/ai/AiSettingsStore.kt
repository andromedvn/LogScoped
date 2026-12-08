package andromedvn.logscope.ai

import android.content.Context
import androidx.core.content.edit

data class AiSettings(val endpoint: String, val model: String)

class AiSettingsStore(context: Context) {
    private val preferences = context.getSharedPreferences("ai_settings", Context.MODE_PRIVATE)
    fun load(): AiSettings = AiSettings(
        preferences.getString("endpoint", DEFAULT_ENDPOINT) ?: DEFAULT_ENDPOINT,
        preferences.getString("model", DEFAULT_MODEL) ?: DEFAULT_MODEL,
    )
    fun save(endpoint: String, model: String) {
        preferences.edit(commit = true) {
            putString("endpoint", endpoint.trim())
            putString("model", model.trim())
        }
    }
    private companion object {
        const val DEFAULT_ENDPOINT = "https://api.openai.com/v1"
        const val DEFAULT_MODEL = "gpt-4o-mini"
    }
}
