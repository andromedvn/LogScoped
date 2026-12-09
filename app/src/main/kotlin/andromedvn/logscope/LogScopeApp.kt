package andromedvn.logscope

import android.app.Application
import andromedvn.logscope.apps.PackageManagerAppSource
import andromedvn.logscope.apps.PackageRegistry
import andromedvn.logscope.incidents.IncidentDatabase
import andromedvn.logscope.incidents.IncidentDetector
import andromedvn.logscope.incidents.IncidentNotificationDispatcher
import andromedvn.logscope.incidents.IncidentStorage
import andromedvn.logscope.incidents.RoomIncidentStorage
import andromedvn.logscope.logs.LogEntry
import androidx.room.Room
import andromedvn.logscope.logs.LiveLogRepository
import andromedvn.logscope.recordings.RecordingController
import andromedvn.logscope.ai.AiReportStore
import andromedvn.logscope.ai.AiSettingsStore
import andromedvn.logscope.ai.AndroidKeystoreCredentialVault
import java.io.File

class LogScopeApp : Application() {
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
    lateinit var aiSettingsStore: AiSettingsStore
        private set
    lateinit var aiCredentialVault: AndroidKeystoreCredentialVault
        private set
    lateinit var aiReportStore: AiReportStore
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
        val database = Room.databaseBuilder(this, IncidentDatabase::class.java, "incidents.db").build()
        incidentStorage = RoomIncidentStorage(database.incidentDao(), filesDir.toPath())
        incidentNotifications = IncidentNotificationDispatcher(this)
        incidentDetector = IncidentDetector(registry) { record ->
            incidentStorage.saveOccurrence(record)
            incidentStorage.getGroup(record.signature)?.let(incidentNotifications::notify)
        }
        recordingController = RecordingController(registry, filesDir.resolve("recordings").toPath(), System::currentTimeMillis)
        recordingController.recoverInterrupted()
        aiSettingsStore = AiSettingsStore(this)
        aiCredentialVault = AndroidKeystoreCredentialVault(this)
        aiReportStore = AiReportStore(filesDir.resolve("ai-reports").toPath())
    }

    fun acceptLog(entry: LogEntry) {
        liveLogs.accept(entry)
        incidentDetector.accept(entry)
        recordingController.accept(entry)
    }
}
