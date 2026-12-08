package andromedvn.logscope.ai

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URL
import javax.net.ssl.HttpsURLConnection

fun interface HttpTransport {
    fun post(url: String, body: String, authorization: String): HttpResponse
}

data class HttpResponse(val statusCode: Int, val body: String)
data class AiReport(val text: String, val model: String, val createdAt: Long)
class AiReportException(message: String) : Exception(message)

class OpenAiReportClient(private val transport: HttpTransport = JdkHttpTransport()) {
    fun send(request: PreparedAiRequest, credential: String): AiReport {
        require(credential.isNotBlank()) { "An AI credential is required" }
        val response = transport.post(request.endpoint, request.body, "Bearer $credential")
        if (response.statusCode !in 200..299) {
            throw AiReportException("AI request failed (HTTP ${response.statusCode})")
        }
        return AiReport(
            text = extractContent(response.body),
            model = request.model,
            createdAt = System.currentTimeMillis(),
        )
    }

    private fun extractContent(body: String): String {
        var searchFrom = 0
        while (true) {
            val key = body.indexOf("\"content\"", searchFrom)
            if (key < 0) break
            val colon = body.indexOf(':', key + 9)
            if (colon < 0) break
            var start = colon + 1
            while (start < body.length && body[start].isWhitespace()) start += 1
            if (start < body.length && body[start] == '"') {
                return parseJsonString(body, start)
            }
            searchFrom = key + 9
        }
        throw AiReportException("AI response did not contain assistant text")
    }

    private fun parseJsonString(body: String, start: Int): String {
        val result = StringBuilder()
        var index = start + 1
        while (index < body.length) {
            when (val char = body[index++]) {
                '"' -> return result.toString()
                '\\' -> {
                    if (index >= body.length) break
                    when (val escaped = body[index++]) {
                        '"' -> result.append('"')
                        '\\' -> result.append('\\')
                        '/' -> result.append('/')
                        'b' -> result.append('\b')
                        'f' -> result.append('\u000c')
                        'n' -> result.append('\n')
                        'r' -> result.append('\r')
                        't' -> result.append('\t')
                        'u' -> {
                            if (index + 4 > body.length) break
                            result.append(body.substring(index, index + 4).toInt(16).toChar())
                            index += 4
                        }
                        else -> throw AiReportException("Invalid AI response escape: $escaped")
                    }
                }
                else -> result.append(char)
            }
        }
        throw AiReportException("Unterminated AI response text")
    }
}

class JdkHttpTransport : HttpTransport {
    override fun post(url: String, body: String, authorization: String): HttpResponse {
        val parsed = URL(url)
        require(parsed.protocol == "https") { "AI transport requires HTTPS" }
        val connection = parsed.openConnection() as HttpsURLConnection
        return try {
            val bytes = body.toByteArray(Charsets.UTF_8)
            connection.requestMethod = "POST"
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 20_000
            connection.readTimeout = 60_000
            connection.doOutput = true
            connection.setFixedLengthStreamingMode(bytes.size)
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Authorization", authorization)
            connection.outputStream.use { it.write(bytes) }
            val status = connection.responseCode
            val responseBody = if (status in 200..299) {
                readLimited(connection.inputStream, 256 * 1024)
            } else {
                ""
            }
            HttpResponse(status, responseBody)
        } finally {
            connection.disconnect()
        }
    }

    private fun readLimited(input: java.io.InputStream, maxBytes: Int): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8_192)
        var total = 0
        input.use { stream ->
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) throw IOException("AI response exceeds the size limit")
                output.write(buffer, 0, read)
            }
        }
        return String(output.toByteArray(), Charsets.UTF_8)
    }
}
