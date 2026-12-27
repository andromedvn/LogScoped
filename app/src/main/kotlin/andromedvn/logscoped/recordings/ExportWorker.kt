package andromedvn.logscoped.recordings

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import andromedvn.logscoped.LogScopedApp
import andromedvn.logscoped.utils.LogRedactor
import andromedvn.logscoped.utils.LogScopedLogger
import java.util.UUID

class ExportWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        return try {
            val uri = inputData.getString("uri") ?: return Result.failure()
            val app = applicationContext as LogScopedApp
            val recording = inputData.getString("recordingId")?.let { id ->
                app.recordingController.listRecordings().firstOrNull { it.id == id }
            }
            val incident = inputData.getString("incidentSignature")?.let(app.incidentStorage::getGroup)
            val deviceInfo = if (inputData.getBoolean("includeDeviceInfo", false)) {
                DeviceInfoProvider(applicationContext).summary()
            } else {
                null
            }
            val redactor = if (inputData.getBoolean("redactSecrets", false)) {
                val redactor = LogRedactor()
                ({ line: String -> redactor.redact(line) })
            } else {
                null
            }
            applicationContext.contentResolver.openOutputStream(uri.toUri(), "w").use { output ->
                requireNotNull(output) { "Export destination is unavailable" }
                if (inputData.getString("format") == "plain") {
                    RecordingExporter.exportRecording(requireNotNull(recording), output, redactor)
                } else {
                    RecordingExporter.exportZip(recording, incident, deviceInfo, output, redactor)
                }
            }
            Result.success()
        } catch (error: Throwable) {
            LogScopedLogger.logError("Export", "Export failed", error)
            Result.failure()
        }
    }

    companion object {
        fun enqueue(
            context: Context,
            uri: Uri,
            recordingId: String?,
            incidentSignature: String?,
            includeDeviceInfo: Boolean,
            format: String,
            redactSecrets: Boolean = false,
        ): UUID {
            val data = Data.Builder()
                .putString("uri", uri.toString())
                .putString("recordingId", recordingId)
                .putString("incidentSignature", incidentSignature)
                .putBoolean("includeDeviceInfo", includeDeviceInfo)
                .putBoolean("redactSecrets", redactSecrets)
                .putString("format", format)
                .build()
            val request = OneTimeWorkRequestBuilder<ExportWorker>().setInputData(data).build()
            WorkManager.getInstance(context).enqueue(request)
            return request.id
        }
    }
}
