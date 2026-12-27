package andromedvn.logscoped.logs

import andromedvn.logscoped.apps.AppIdentity
import andromedvn.logscoped.apps.PackageRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class LiveLogRepositoryTest {
    private fun registry(vararg apps: AppIdentity): PackageRegistry =
        PackageRegistry().apply { replaceAll(apps.toList()) }

    private fun entry(uid: Int, seconds: Long, message: String = "m") = LogEntry(
        epochSeconds = seconds,
        nanosecond = 0,
        uid = uid,
        rawUid = "u0a$uid",
        pid = 1,
        tid = 1,
        level = LogLevel.INFO,
        tag = "Tag",
        message = message,
        raw = "raw",
    )

    @Test
    fun `pinned package survives the maxObservedApps eviction`() {
        val repo = LiveLogRepository(
            registry = registry(AppIdentity("app.a", 10_001), AppIdentity("app.b", 10_002)),
            maxObservedApps = 2,
            autoBufferAllApps = true,
        )
        repo.pin("app.a")
        repeat(4) { i ->
            repo.accept(entry(10_002, i.toLong()))
            repo.accept(entry(10_001, i.toLong()))
        }
        assertEquals(2, repo.observedAppCount())
        assertTrue(repo.bufferStatsFor("app.a").lineCount > 0, "pinned feed must survive app-cap eviction")
    }

    @Test
    fun `pinned package survives the global ram cap eviction`() {
        val repo = LiveLogRepository(
            registry = registry(AppIdentity("app.a", 10_001), AppIdentity("app.b", 10_002)),
            maxObservedApps = 10,
            autoBufferAllApps = true,
            maxTotalBytes = 1,
        )
        repo.pin("app.a")
        repeat(8) { i -> repo.accept(entry(10_002, i.toLong())) }
        repo.accept(entry(10_001, 100L))
        assertEquals(1, repo.observedAppCount())
        assertNotNull(repo.bufferedLineCounts()["app.a"], "pinned feed must survive ram-cap eviction")
    }

    @Test
    fun `protected packages are never evicted by either loop`() {
        val repo = LiveLogRepository(
            registry = registry(AppIdentity("app.a", 10_001), AppIdentity("app.b", 10_002)),
            maxObservedApps = 1,
            autoBufferAllApps = true,
            isProtected = { it == "app.a" },
        )
        repo.accept(entry(10_001, 1L))
        repo.accept(entry(10_002, 2L))
        assertTrue(repo.bufferStatsFor("app.a").lineCount > 0, "protected feed must survive app-cap eviction")
        val ramCap = LiveLogRepository(
            registry = registry(AppIdentity("app.a", 10_001), AppIdentity("app.b", 10_002)),
            maxObservedApps = 10,
            autoBufferAllApps = true,
            maxTotalBytes = 1,
            isProtected = { it == "app.a" },
        )
        ramCap.accept(entry(10_001, 1L))
        ramCap.accept(entry(10_002, 2L))
        assertTrue(ramCap.bufferedLineCounts().containsKey("app.a"), "protected feed must survive ram-cap eviction")
    }

    @Test
    fun `unpin of an older package does not clear a newer pin`() {
        val repo = LiveLogRepository(
            registry = registry(AppIdentity("app.a", 10_001), AppIdentity("app.b", 10_002)),
            maxObservedApps = 1,
            autoBufferAllApps = true,
        )
        repo.pin("app.a")
        repo.pin("app.b")
        repo.unpin("app.a")
        repo.accept(entry(10_001, 1L))
        repo.accept(entry(10_002, 2L))
        assertTrue(repo.bufferedLineCounts().containsKey("app.b"), "newer pin must stay exempt")
        assertTrue(!repo.bufferedLineCounts().containsKey("app.a"), "old package without pin may be evicted")
    }
}
