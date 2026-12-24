package andromedvn.logscoped.apps

import java.nio.charset.StandardCharsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

data class AppIdentity(
    val packageName: String,
    val uid: Int,
    val label: String = packageName,
    val isSystemApp: Boolean = false,
) {
    init {
        require(packageName.isNotBlank()) { "Package name must not be blank" }
        require(uid >= 0) { "UID must be non-negative" }
    }
}

class PackageRegistry {
    private var byUid: Map<Int, Set<String>> = emptyMap()
    private var byPackage: Map<String, String> = emptyMap()

    fun replaceAll(apps: List<AppIdentity>) {
        byUid = apps.groupBy(AppIdentity::uid).mapValues { (_, identities) ->
            identities.mapTo(sortedSetOf(), AppIdentity::packageName)
        }
        byPackage = apps.associate { it.packageName to it.label }
    }

    fun packagesForUid(uid: Int): Set<String> = byUid[uid].orEmpty()

    /** Installed-app display label, or null when the package is unknown. */
    fun labelFor(packageName: String): String? = byPackage[packageName]

    fun saveTo(path: Path) {
        val rows = byUid.toSortedMap().flatMap { (uid, packages) ->
            packages.sorted().map { packageName -> "$uid\t$packageName" }
        }
        val temporary = path.resolveSibling(path.fileName.toString() + ".tmp")
        Files.write(temporary, listOf("logscoped-packages-v1") + rows, StandardCharsets.UTF_8)
        try {
            Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    fun loadFrom(path: Path) {
        val lines = Files.readAllLines(path, StandardCharsets.UTF_8)
        require(lines.firstOrNull() == "logscoped-packages-v1") { "Unsupported package snapshot" }
        val identities = lines.drop(1).map { row ->
            val columns = row.split('\t', limit = 2)
            require(columns.size == 2) { "Malformed package snapshot row" }
            AppIdentity(columns[1], columns[0].toInt())
        }
        replaceAll(identities)
    }

}
