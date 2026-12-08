package andromedvn.logscope.ai

import java.nio.charset.StandardCharsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Base64

data class SavedAiReport(
    val signature: String,
    val model: String,
    val createdAt: Long,
    val text: String,
)

class AiReportStore(private val directory: Path) {
    @Synchronized
    fun save(report: SavedAiReport) {
        Files.createDirectories(directory)
        val target = path(report.signature)
        val temporary = directory.resolve("${target.fileName}.tmp")
        val encoder = Base64.getEncoder()
        val lines = listOf(
            "version=1",
            "signature64\t${encoder.encodeToString(report.signature.toByteArray(StandardCharsets.UTF_8))}",
            "model64\t${encoder.encodeToString(report.model.toByteArray(StandardCharsets.UTF_8))}",
            "createdAt\t${report.createdAt}",
            "text64\t${encoder.encodeToString(report.text.toByteArray(StandardCharsets.UTF_8))}",
        )
        Files.write(temporary, lines, StandardCharsets.UTF_8)
        move(temporary, target)
    }

    @Synchronized
    fun get(signature: String): SavedAiReport? {
        val file = path(signature)
        if (!Files.exists(file)) return null
        return runCatching {
            val values = Files.readAllLines(file, StandardCharsets.UTF_8).mapNotNull { line ->
                val parts = line.split('\t', limit = 2)
                if (parts.size == 2) parts[0] to parts[1] else null
            }.toMap()
            val decoder = Base64.getDecoder()
            SavedAiReport(
                signature = String(decoder.decode(values.getValue("signature64")), StandardCharsets.UTF_8),
                model = String(decoder.decode(values.getValue("model64")), StandardCharsets.UTF_8),
                createdAt = values.getValue("createdAt").toLong(),
                text = String(decoder.decode(values.getValue("text64")), StandardCharsets.UTF_8),
            )
        }.getOrNull()
    }

    @Synchronized
    fun delete(signature: String) {
        Files.deleteIfExists(path(signature))
    }

    @Synchronized
    fun deleteAll() {
        if (!Files.exists(directory)) return
        Files.list(directory).use { paths ->
            paths.filter { it.fileName.toString().endsWith(".report") }.iterator().asSequence().toList().forEach {
                Files.deleteIfExists(it)
            }
        }
    }

    private fun path(signature: String): Path {
        val digest = MessageDigest.getInstance("SHA-256").digest(signature.toByteArray(StandardCharsets.UTF_8))
        val name = digest.joinToString("") { "%02x".format(it) } + ".report"
        return directory.resolve(name)
    }

    private fun move(source: Path, target: Path) {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
