package andromedvn.logscope.ai

import andromedvn.logscope.incidents.IncidentGroup
import java.net.URI

data class PreparedAiRequest(
    val endpoint: String,
    val model: String,
    val excerpt: String,
    val body: String,
    val redactionCounts: Map<RedactionCategory, Int>,
    val truncated: Boolean,
    val truncationReasons: Set<TruncationReason>,
)

class AiRequestBuilder(private val preparer: AiExcerptPreparer = AiExcerptPreparer()) {
    fun prepare(group: IncidentGroup, baseUrl: String, model: String): PreparedAiRequest {
        val uri = URI(baseUrl.trim())
        require(uri.scheme == "https") { "AI endpoint must use HTTPS" }
        require(!uri.host.isNullOrBlank()) { "AI endpoint needs a host" }
        require(uri.userInfo == null) { "Credentials belong in the credential vault, not the URL" }
        require(uri.query == null && uri.fragment == null) { "AI endpoint cannot include query or fragment data" }
        val cleanModel = model.trim()
        require(cleanModel.isNotEmpty() && cleanModel.length <= 128) { "AI model name is invalid" }
        val endpoint = baseUrl.trim().trimEnd('/') + "/chat/completions"
        val prepared = preparer.prepare(group.latestExcerpt)
        val userContent = buildString {
            append("type=${group.type}\npackage=${group.packages.joinToString(",")}\ntitle=${group.title}\noccurrenceCount=${group.occurrenceCount}\n\n")
            append(prepared.payload)
        }
        val body = "{\"model\":${json(cleanModel)},\"temperature\":0.2,\"messages\":[{\"role\":\"system\",\"content\":${json(SYSTEM_PROMPT)}},{\"role\":\"user\",\"content\":${json(userContent)}}]}"
        return PreparedAiRequest(
            endpoint = endpoint,
            model = cleanModel,
            excerpt = prepared.payload,
            body = body,
            redactionCounts = prepared.redactionCounts,
            truncated = prepared.truncated,
            truncationReasons = prepared.truncationReasons,
        )
    }

    private companion object {
        const val SYSTEM_PROMPT = "Analyze the bounded redacted Android incident excerpt. Give likely causes, evidence, and concrete next debugging steps. Do not invent missing evidence."
        fun json(value: String): String = buildString {
            append('"')
            value.forEach { char ->
                when (char) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(char)
                }
            }
            append('"')
        }
    }
}
