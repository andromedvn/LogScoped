package andromedvn.logscope

import android.app.Application
import andromedvn.logscope.apps.PackageManagerAppSource
import andromedvn.logscope.apps.PackageRegistry
import andromedvn.logscope.logs.LiveLogRepository
import java.io.File

class LogScopeApp : Application() {
    lateinit var registry: PackageRegistry
        private set
    lateinit var liveLogs: LiveLogRepository
        private set

    override fun onCreate() {
        super.onCreate()
        registry = PackageRegistry()
        liveLogs = LiveLogRepository(registry)
        val snapshot = File(filesDir, "installed-packages-v1.tsv")
        if (snapshot.exists()) runCatching { registry.loadFrom(snapshot.toPath()) }
        runCatching {
            registry.replaceAll(PackageManagerAppSource(packageManager).listInstalled())
            registry.saveTo(snapshot.toPath())
        }
    }
}
