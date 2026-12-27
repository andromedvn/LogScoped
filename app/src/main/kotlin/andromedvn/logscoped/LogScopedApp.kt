package andromedvn.logscoped

import android.app.Application
import android.os.Handler
import android.os.Looper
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
    private val autoStopHandler = Handler(Looper.getMainLooper())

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
            autoBufferAllApps = true,
            maxTotalBytes = 16 * 1024 * 1024,
            isProtected = { pkg -> recordingController.activeRecording(pkg) != null },
        )
        val snapshot = File(filesDir, "installed-packages-v1.tsv")
        if (snapshot.exists()) runCatching { registry.loadFrom(snapshot.toPath()) }
        runCatching {
            registry.replaceAll(PackageManagerAppSource(packageManager).listInstalled())
            registry.saveTo(snapshot.toPath())
        }

        val database = Room.databaseBuilder(this, IncidentDatabase::class.java, "incidents.db")
            .addMigrations(IncidentDatabase.MIGRATION_1_2)
            .build()
        incidentStorage = RoomIncidentStorage(
            dao = database.incidentDao(),
            filesDir = filesDir.toPath(),
            appLabelProvider = { pkg ->
                runCatching {
                    val appInfo = packageManager.getApplicationInfo(pkg, 0)
                    val packageInfo = packageManager.getPackageInfo(pkg, 0)
                    Pair(
                        packageManager.getApplicationLabel(appInfo).toString(),
                        packageInfo.versionName ?: "",
                    )
                }.getOrNull()
            },
            onError = { message, error -> LogScopedLogger.logError("Incidents", message, error) },
        )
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
            scheduleAutoStop(record.packages)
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
        incidentDetector.observeContext(entry)
        recordingController.accept(entry)
    }

    private fun scheduleAutoStop(packages: Set<String>) {
        if (!settings.autoStopOnCrash()) return
        val target = recordingController.activeRecordings().firstOrNull {
            it.packageName != RecordingController.ALL_PACKAGES && it.packageName in packages
        } ?: return
        // Give trailing stack frames two seconds to flush into the file first.
        autoStopHandler.postDelayed({
            runCatching { recordingController.stop(target.packageName) }
                .onFailure { LogScopedLogger.logError("AutoStop", "Auto-stop recording failed", it) }
        }, AUTO_STOP_DELAY_MILLIS)
    }

    fun totalStorageUsedBytes(): Long =
        recordingController.totalBytesUsed() + incidentStorage.totalBytesUsed()

    fun savedFilesBytes(): Long = recordingController.totalBytesUsed()

    fun savedFilesCount(): Int = recordingController.listRecordings().size

    fun incidentsBytes(): Long = incidentStorage.totalBytesUsed()

    fun incidentsCount(): Int = incidentStorage.groupCount()

    companion object {
        const val AUTO_STOP_DELAY_MILLIS = 2_000L
    }
}
