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
            applicationContext.contentResolver.openOutputStream(uri.toUri(), "w").use { output ->
                requireNotNull(output) { "Export destination is unavailable" }
                if (inputData.getString("format") == "plain") {
                    RecordingExporter.exportRecording(requireNotNull(recording), output)
                } else {
                    RecordingExporter.exportZip(recording, incident, deviceInfo, output)
                }
            }
            Result.success()
        } catch (_: Throwable) {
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
        ): UUID {
            val data = Data.Builder()
                .putString("uri", uri.toString())
                .putString("recordingId", recordingId)
                .putString("incidentSignature", incidentSignature)
                .putBoolean("includeDeviceInfo", includeDeviceInfo)
                .putString("format", format)
                .build()
            val request = OneTimeWorkRequestBuilder<ExportWorker>().setInputData(data).build()
            WorkManager.getInstance(context).enqueue(request)
            return request.id
        }
    }
}
