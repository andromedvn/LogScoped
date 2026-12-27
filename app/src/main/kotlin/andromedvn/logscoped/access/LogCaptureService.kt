package andromedvn.logscoped.access

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import andromedvn.logscoped.LogScopedApp
import andromedvn.logscoped.R
import andromedvn.logscoped.logs.LogcatCommand
import andromedvn.logscoped.recordings.RecordingController
import andromedvn.logscoped.utils.LogScopedLogger
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors

class LogCaptureService : Service() {
    private var controller: LogCaptureController? = null
    private var activeBackend = AccessBackend.SHIZUKU
    private lateinit var notifications: NotificationManager
    private lateinit var powerManager: PowerManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val retryBackoff = RetryBackoff()
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private var serviceActive = false
    private var stopping = false
    private var retryPending = false
    private var pausedByUser = false
    private var pausedForLowBattery = false

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        mainHandler.post {
            if (serviceActive && activeBackend == AccessBackend.SHIZUKU && !pausedByUser && !pausedForLowBattery) {
                LogScopedLogger.logError("Capture", "Shizuku binder died")
                controller?.stop()
                updateCaptureState(CaptureState.ERROR)
                scheduleRetry()
            }
        }
    }

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            evaluatePowerPolicy()
        }
    }

    override fun onCreate() {
        super.onCreate()
        notifications = getSystemService(NotificationManager::class.java)
        powerManager = getSystemService(PowerManager::class.java)
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Log capture", NotificationManager.IMPORTANCE_LOW),
        )
        registerReceiver(
            powerReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            },
        )
        serviceActive = true
        Shizuku.addBinderDeadListener(binderDeadListener)
        startForeground(NOTIFICATION_ID, notification(CaptureState.STARTING))
        LogScopedLogger.log("LogCaptureService created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as LogScopedApp
        when (intent?.action) {
            ACTION_STOP -> {
                if (!stopping && serviceActive) stopCaptureAndRecordings()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                pausedByUser = true
                controller?.stop()
                app.capturePaused = true
                updateCaptureState(CaptureState.STOPPED)
                return START_NOT_STICKY
            }
            ACTION_RESUME -> {
                pausedByUser = false
                app.capturePaused = false
                evaluatePowerPolicy()
                if (!pausedForLowBattery) startActiveController(activeBackend)
                return START_NOT_STICKY
            }
            ACTION_BOOKMARK -> {
                if (app.recordingController.activeRecordings().isNotEmpty()) {
                    val marker = bookmarkMarker(System.currentTimeMillis())
                    ioExecutor.execute {
                        val appended = app.recordingController.appendMarkerLine(
                            RecordingController.ALL_PACKAGES,
                            marker,
                        )
                        mainHandler.post {
                            LogScopedLogger.log(
                                "Bookmark appended to " + appended + " recording(s)",
                            )
                        }
                    }
                }
                return START_NOT_STICKY
            }
        }
        if (stopping) return START_NOT_STICKY
        serviceActive = true
        pausedByUser = false
        app.capturePaused = false
        val backend = AccessBackend.fromPreference(intent?.getStringExtra(EXTRA_BACKEND))
        if (controller == null || activeBackend != backend) {
            controller?.stop()
            activeBackend = backend
            retryBackoff.reset()
            val executor = buildExecutor(backend)
            ioExecutor.execute {
                val info = executor.readBufferInfo()
                mainHandler.post { app.systemBufferInfo = info }
            }
            controller = LogCaptureController(
                executor = executor,
                streamFactory = DefaultLogStreamFactory,
            ) { state -> mainHandler.post { handleState(state) } }
        }
        app.recordingController.stateListener = {
            mainHandler.post { if (!stopping) updateNotification(app.captureState) }
        }
        evaluatePowerPolicy()
        if (!pausedForLowBattery) startActiveController(backend)
        return START_NOT_STICKY
    }

    private fun buildExecutor(backend: AccessBackend): LogcatExecutor {
        val app = application as LogScopedApp
        val selectedBuffers = { LogcatCommand.parseBuffers(app.settings.logcatBuffers()) }
        return when (backend) {
            AccessBackend.SHIZUKU -> ShizukuLogcatExecutor(AndroidShizukuAccess(), ShizukuDirectProcessLauncher(), selectedBuffers)
            AccessBackend.ADB -> AdbLogcatExecutor({ hasReadLogs() }, ProcessBuilderAppProcessLauncher(), selectedBuffers)
        }
    }

    private fun startActiveController(backend: AccessBackend) {
        val app = application as LogScopedApp
        if (controller == null) {
            val executor = buildExecutor(backend)
            controller = LogCaptureController(
                executor = executor,
                streamFactory = DefaultLogStreamFactory,
            ) { state -> mainHandler.post { handleState(state) } }
        }
        controller?.start(app::acceptLog)
    }

    private fun evaluatePowerPolicy() {
        val app = application as LogScopedApp
        val hasActiveRecording = app.recordingController.activeRecordings().isNotEmpty()
        val lowBatEnabled = app.settings.pauseOnLowBattery()
        val shouldPause = lowBatEnabled && !hasActiveRecording && isLowBatteryOrSaver()
        if (shouldPause && !pausedForLowBattery) {
            pausedForLowBattery = true
            app.pausedForLowBattery = true
            controller?.stop()
            updateCaptureState(CaptureState.STOPPED)
            LogScopedLogger.log("Capture paused on low battery")
        } else if (!shouldPause && pausedForLowBattery) {
            pausedForLowBattery = false
            app.pausedForLowBattery = false
            if (serviceActive && !pausedByUser) startActiveController(activeBackend)
            LogScopedLogger.log("Capture resumed after battery recovered")
        }
    }

    private fun isLowBatteryOrSaver(): Boolean {
        if (powerManager.isPowerSaveMode) return true
        val status = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return false
        val plugged = status.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        if (plugged != 0) return false
        val level = status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = status.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        if (level < 0) return false
        return (level * 100) / scale < 15
    }

    private fun stopCaptureAndRecordings() {
        stopping = true
        serviceActive = false
        retryPending = false
        retryBackoff.reset()
        val stoppingController = controller
        controller = null
        updateCaptureState(CaptureState.STOPPING)
        ioExecutor.execute {
            val result = runCatching {
                stoppingController?.stop()
                val app = application as LogScopedApp
                app.recordingController.stopAll()
                app.incidentDetector.flush()
            }
            mainHandler.post {
                stopping = false
                if (result.isSuccess) {
                    updateCaptureState(CaptureState.STOPPED)
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    notifications.cancel(NOTIFICATION_ID)
                    stopSelf()
                } else {
                    LogScopedLogger.logError("Capture", "Stop failed", result.exceptionOrNull())
                    serviceActive = true
                    updateCaptureState(CaptureState.ERROR)
                }
            }
        }
    }

    override fun onDestroy() {
        serviceActive = false
        stopping = false
        runCatching { unregisterReceiver(powerReceiver) }
        Shizuku.removeBinderDeadListener(binderDeadListener)
        mainHandler.removeCallbacksAndMessages(null)
        controller?.stop()
        val app = application as LogScopedApp
        app.captureState = CaptureState.STOPPED
        app.pausedForLowBattery = false
        app.capturePaused = false
        ioExecutor.execute { app.incidentDetector.flush() }
        ioExecutor.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun handleState(state: CaptureState) {
        if (stopping) return
        updateCaptureState(state)
        when (state) {
            CaptureState.RUNNING -> {
                retryBackoff.reset()
                retryPending = false
            }
            CaptureState.ERROR -> {
                if (!pausedByUser && !pausedForLowBattery) scheduleRetry()
            }
            else -> Unit
        }
    }

    private fun updateCaptureState(state: CaptureState) {
        (application as LogScopedApp).captureState = state
        updateNotification(state)
    }

    private fun scheduleRetry() {
        if (!serviceActive || retryPending || pausedByUser || pausedForLowBattery) return
        val delay = retryBackoff.nextDelayMillis() ?: return
        retryPending = true
        mainHandler.postDelayed({
            retryPending = false
            if (serviceActive && !pausedByUser && !pausedForLowBattery) {
                controller?.stop()
                startActiveController(activeBackend)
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
        val toggleAction = if (pausedByUser || pausedForLowBattery) ACTION_RESUME else ACTION_PAUSE
        val toggleLabel = if (pausedByUser || pausedForLowBattery) "Resume" else "Pause"
        val toggleIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, LogCaptureService::class.java).setAction(toggleAction),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val bookmarkIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, LogCaptureService::class.java).setAction(ACTION_BOOKMARK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val app = application as LogScopedApp
        val activeRecordings = app.recordingController.activeRecordings()
        val content = captureNotificationContent(state, activeRecordings)
        val text = when {
            pausedForLowBattery -> "Paused on low battery"
            pausedByUser -> "Log capture paused"
            else -> content.text
        }
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_logscoped_notification)
            .setContentTitle("Log Scoped")
            .setContentText(text)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .apply {
                if (!stopping) {
                    // Android allows three actions on a notification; Mark gets
                    // priority while recordings are active.
                    if (activeRecordings.isNotEmpty() && !pausedByUser && !pausedForLowBattery) {
                        addAction(0, "Mark", bookmarkIntent)
                    }
                    addAction(0, toggleLabel, toggleIntent)
                    content.stopLabel?.let { label -> addAction(0, label, stopIntent) }
                }
            }
            .build()
    }

    companion object {
        const val ACTION_START = "andromedvn.logscoped.action.START_CAPTURE"
        const val ACTION_STOP = "andromedvn.logscoped.action.STOP_CAPTURE"
        const val ACTION_PAUSE = "andromedvn.logscoped.action.PAUSE_CAPTURE"
        const val ACTION_RESUME = "andromedvn.logscoped.action.RESUME_CAPTURE"
        const val ACTION_BOOKMARK = "andromedvn.logscoped.action.BOOKMARK"
        const val EXTRA_BACKEND = "backend"
        private const val CHANNEL_ID = "log_capture"
        private const val NOTIFICATION_ID = 41

        fun bookmarkMarker(epochMillis: Long): String {
            val time = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
            return "# --- BOOKMARK " + time.format(java.util.Date(epochMillis)) + " ---"
        }
    }
}
