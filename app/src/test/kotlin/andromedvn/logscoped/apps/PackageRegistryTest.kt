package andromedvn.logscoped.apps

import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PackageRegistryTest {
    @TempDir
    lateinit var temp: Path

    @Test
    fun `keeps shared UIDs explicit and removes stale mappings on refresh`() {
        val registry = PackageRegistry()
        registry.replaceAll(listOf(
            AppIdentity("example.hat", 10241),
            AppIdentity("example.shared.one", 10555),
            AppIdentity("example.shared.two", 10555),
        ))
        assertEquals(setOf("example.shared.one", "example.shared.two"), registry.packagesForUid(10555))

        registry.replaceAll(listOf(AppIdentity("example.hat", 10241)))
        assertEquals(setOf("example.hat"), registry.packagesForUid(10241))
        assertTrue(registry.packagesForUid(10555).isEmpty())
        assertTrue(registry.packagesForUid(19999).isEmpty())
    }

    @Test
    fun `restores the complete mapping snapshot across registry instances`() {
        val snapshot = temp.resolve("packages.tsv")
        val original = PackageRegistry()
        original.replaceAll(listOf(
            AppIdentity("example.hat", 10241),
            AppIdentity("example.shared.one", 10555),
            AppIdentity("example.shared.two", 10555),
        ))
        original.saveTo(snapshot)

        val restored = PackageRegistry()
        restored.loadFrom(snapshot)
        assertEquals(setOf("example.hat"), restored.packagesForUid(10241))
        assertEquals(setOf("example.shared.one", "example.shared.two"), restored.packagesForUid(10555))
    }

    @Test
    fun `rejects a corrupt snapshot instead of silently clearing mappings`() {
        val snapshot = temp.resolve("corrupt.tsv")
        java.nio.file.Files.write(snapshot, listOf("wrong-version"), Charsets.UTF_8)
        assertFailsWith<IllegalArgumentException> { PackageRegistry().loadFrom(snapshot) }
    }
}
