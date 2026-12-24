package andromedvn.logscoped.access

import andromedvn.logscoped.recordings.RecordingController
import andromedvn.logscoped.recordings.RecordingInfo

data class CaptureNotificationContent(
    val text: String,
    val stopLabel: String?,
)

fun captureNotificationContent(
    state: CaptureState,
    activeRecordings: List<RecordingInfo>,
): CaptureNotificationContent {
    val totalKiB = activeRecordings.sumOf(RecordingInfo::byteCount) / 1024
    val text = when (state) {
        CaptureState.STOPPING -> "Stopping log capture and saving recordings..."
        CaptureState.STOPPED, CaptureState.IDLE -> "Log capture stopped"
        CaptureState.ERROR -> "Log capture error"
        CaptureState.STARTING -> "Starting log capture..."
        CaptureState.RUNNING -> when (activeRecordings.size) {
            0 -> "Capturing per-app logs · $totalKiB KiB"
            1 -> {
                val single = activeRecordings.single()
                val label = if (single.packageName == RecordingController.ALL_PACKAGES) "Live logs" else single.packageName
                "Recording $label · $totalKiB KiB"
            }
            else -> "Recording ${activeRecordings.size} apps · $totalKiB KiB"
        }
    }
    val stopLabel = when (state) {
        CaptureState.STOPPING, CaptureState.STOPPED, CaptureState.IDLE -> null
        CaptureState.STARTING, CaptureState.ERROR -> "Stop"
        CaptureState.RUNNING -> when (activeRecordings.size) {
            0 -> "Stop"
            1 -> "Stop & save"
            else -> "Stop all & save"
        }
    }
    return CaptureNotificationContent(text, stopLabel)
}
