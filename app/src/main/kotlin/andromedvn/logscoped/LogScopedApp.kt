package andromedvn.logscoped

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.room.Room
import andromedvn.logscoped.access.CaptureState
import andromedvn.logscoped.apps.PackageManagerAppSource
import andromedvn.logscoped.apps.PackageRegistry
import andromedvn.logscoped.incidents.IncidentDatabase
import andromedvn.logscoped.incidents.IncidentDetector
import andromedvn.logscoped.incidents.IncidentNotificationDispatcher
import andromedvn.logscoped.incidents.IncidentStorage
import andromedvn.logscoped.incidents.RoomIncidentStorage
import andromedvn.logscoped.logs.LiveLogRepository
import andromedvn.logscoped.logs.LogEntry
import andromedvn.logscoped.recordings.RecordingController
import andromedvn.logscoped.ui.AppSettingsStore
import andromedvn.logscoped.utils.LogScopedLogger
import java.io.File

class LogScopedApp : Application() {
    lateinit var settings: AppSettingsStore
        private set
    lateinit var registry: PackageRegistry
        private set
    lateinit var liveLogs: LiveLogRepository
        private set
    lateinit var incidentStorage: IncidentStorage
        private set
    lateinit var incidentDetector: IncidentDetector
        private set
    private lateinit var incidentNotifications: IncidentNotificationDispatcher
    lateinit var recordingController: RecordingController
        private set

    var systemBufferInfo by mutableStateOf("Unavailable")
    var captureState by mutableStateOf(CaptureState.IDLE)
    var capturePaused by mutableStateOf(false)
    var pausedForLowBattery by mutableStateOf(false)
    private var startedAtEpochSeconds: Long = 0L

    override fun onCreate() {
        super.onCreate()
        LogScopedLogger.install(this)
        settings = AppSettingsStore(this)
        LogScopedLogger.verboseEnabled = { settings.verboseDiagnostics() }
        startedAtEpochSeconds = System.currentTimeMillis() / 1_000L

        registry = PackageRegistry()
        liveLogs = LiveLogRepository(
            registry = registry,
            maxLinesPerApp = settings.bufferSize(),
            maxObservedApps = 30,
            autoBufferAllApps = false,
            maxTotalBytes = 16 * 1024 * 1024,
        )
        val snapshot = File(filesDir, "installed-packages-v1.tsv")
        if (snapshot.exists()) runCatching { registry.loadFrom(snapshot.toPath()) }
        runCatching {
            registry.replaceAll(PackageManagerAppSource(packageManager).listInstalled())
            registry.saveTo(snapshot.toPath())
        }

        val database = Room.databaseBuilder(this, IncidentDatabase::class.java, "incidents.db").build()
        incidentStorage = RoomIncidentStorage(database.incidentDao(), filesDir.toPath())
        incidentNotifications = IncidentNotificationDispatcher(
            context = this,
            isEnabled = { settings.crashNotifications() },
        )
        incidentDetector = IncidentDetector(registry) { record ->
            incidentStorage.saveOccurrence(record)
            // Do not notify for old crashes drained out of the system buffer on connect.
            if (record.lastSeen >= startedAtEpochSeconds - 5L) {
                incidentStorage.getGroup(record.signature)?.let(incidentNotifications::notify)
            }
        }
        recordingController = RecordingController(
            registry = registry,
            directory = filesDir.resolve("recordings").toPath(),
            now = System::currentTimeMillis,
            maxBytes = settings.maxRecordingMiB().toLong() * 1024L * 1024L,
        )
        recordingController.recoverInterrupted()
    }

    fun acceptLog(entry: LogEntry) {
        liveLogs.accept(entry)
        incidentDetector.accept(entry)
        recordingController.accept(entry)
    }

    fun totalStorageUsedBytes(): Long =
        recordingController.totalBytesUsed() + incidentStorage.totalBytesUsed()
}
