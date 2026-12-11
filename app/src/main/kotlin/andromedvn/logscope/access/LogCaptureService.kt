package andromedvn.logscope.access

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import andromedvn.logscope.LogScopeApp
import andromedvn.logscope.R
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors

class LogCaptureService : Service() {
    private var controller: LogCaptureController? = null
    private var activeBackend = AccessBackend.SHIZUKU
    private lateinit var notifications: NotificationManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val retryBackoff = RetryBackoff()
    private val incidentExecutor = Executors.newSingleThreadExecutor()
    private var serviceActive = false
    private var retryPending = false
    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        mainHandler.post {
            if (serviceActive && activeBackend == AccessBackend.SHIZUKU) {
                controller?.stop()
                updateNotification(CaptureState.ERROR)
                scheduleRetry()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        notifications = getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Log capture", NotificationManager.IMPORTANCE_LOW),
        )
        serviceActive = true
        Shizuku.addBinderDeadListener(binderDeadListener)
        startForeground(NOTIFICATION_ID, notification(CaptureState.STARTING))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            serviceActive = false
            controller?.stop()
            incidentExecutor.execute { (application as LogScopeApp).incidentDetector.flush() }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else {
            val backend = AccessBackend.fromPreference(intent?.getStringExtra(EXTRA_BACKEND))
            if (controller == null || activeBackend != backend) {
                controller?.stop()
                activeBackend = backend
                retryBackoff.reset()
                controller = LogCaptureController(
                    executor = when (backend) {
                        AccessBackend.SHIZUKU -> ShizukuLogcatExecutor(AndroidShizukuAccess(), ShizukuDirectProcessLauncher())
                        AccessBackend.ADB -> AdbLogcatExecutor({ hasReadLogs() }, ProcessBuilderAppProcessLauncher())
                    },
                    streamFactory = DefaultLogStreamFactory,
                ) { state -> mainHandler.post { handleState(state) } }
            }
            val app = application as LogScopeApp
            app.recordingController.stateListener = { mainHandler.post { updateNotification(CaptureState.RUNNING) } }
            controller?.start(app::acceptLog)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        serviceActive = false
        Shizuku.removeBinderDeadListener(binderDeadListener)
        mainHandler.removeCallbacksAndMessages(null)
        controller?.stop()
        incidentExecutor.execute { (application as LogScopeApp).incidentDetector.flush() }
        incidentExecutor.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun handleState(state: CaptureState) {
        updateNotification(state)
        when (state) {
            CaptureState.RUNNING -> {
                retryBackoff.reset()
                retryPending = false
            }
            CaptureState.ERROR -> scheduleRetry()
            else -> Unit
        }
    }

    private fun scheduleRetry() {
        if (!serviceActive || retryPending) return
        val delay = retryBackoff.nextDelayMillis() ?: return
        retryPending = true
        mainHandler.postDelayed({
            retryPending = false
            if (serviceActive) {
                controller?.stop()
                val app = application as LogScopeApp
                controller?.start(app::acceptLog)
            }
        }, delay)
    }

    private fun updateNotification(state: CaptureState) {
        notifications.notify(NOTIFICATION_ID, notification(state))
    }

    @Suppress("DEPRECATION")
    private fun notification(state: CaptureState): Notification {
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, LogCaptureService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val activeRecording = (application as LogScopeApp).recordingController.activeRecording()
        val text = if (activeRecording != null) {
            "Recording ${activeRecording.packageName} · ${activeRecording.byteCount / 1024} KiB"
        } else when (state) {
            CaptureState.RUNNING -> "Capturing per-app logs"
            CaptureState.ERROR -> "Log capture needs attention"
            CaptureState.STOPPING, CaptureState.STOPPED -> "Stopping log capture"
            else -> "Starting log capture"
        }
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_logscope_notification)
            .setContentTitle("Log Scoped")
            .setContentText(text)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setOngoing(true)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    companion object {
        const val ACTION_START = "andromedvn.logscope.action.START_CAPTURE"
        const val ACTION_STOP = "andromedvn.logscope.action.STOP_CAPTURE"
        const val EXTRA_BACKEND = "backend"
        private const val CHANNEL_ID = "log_capture"
        private const val NOTIFICATION_ID = 41
    }
}
