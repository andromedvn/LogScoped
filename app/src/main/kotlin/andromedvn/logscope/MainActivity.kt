package andromedvn.logscope

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import andromedvn.logscope.access.AccessBackend
import andromedvn.logscope.access.AndroidShizukuAccess
import andromedvn.logscope.access.LogCaptureService
import andromedvn.logscope.access.hasReadLogs
import andromedvn.logscope.apps.AppIdentity
import andromedvn.logscope.apps.PackageManagerAppSource
import andromedvn.logscope.incidents.IncidentGroup
import andromedvn.logscope.recordings.ExportWorker
import andromedvn.logscope.recordings.RecordingInfo
import andromedvn.logscope.ui.RecordingsScreen
import andromedvn.logscope.ui.AiReportScreen
import andromedvn.logscope.ui.AppSettingsStore
import andromedvn.logscope.ui.SettingsScreen
import andromedvn.logscope.ui.TimeMode
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import android.widget.Toast
import andromedvn.logscope.ui.IncidentDetailScreen
import andromedvn.logscope.ui.IncidentsScreen
import andromedvn.logscope.ui.FinalMixAccessErrorScreen
import andromedvn.logscope.ui.FinalMixAdbHelpScreen
import andromedvn.logscope.ui.SimulatedAccessScreen
import andromedvn.logscope.ui.DevSettingsScreen
import andromedvn.logscope.ui.InstalledAppsScreen
import andromedvn.logscope.ui.LiveFeedScreen
import andromedvn.logscope.ui.LogScopeTheme
import andromedvn.logscope.ui.LogScopedSplashScreen
import rikka.shizuku.Shizuku

private enum class RootScreen { APPS, FEED, RECORDINGS, INCIDENTS, INCIDENT_DETAIL, AI_REPORT, SETTINGS, ACCESS, ADB_HELP, DEV_SETTINGS, SIMULATED_ACCESS }

class MainActivity : ComponentActivity() {
    private val screen = mutableStateOf(RootScreen.APPS)
    private val backend = mutableStateOf(AccessBackend.SHIZUKU)
    private val installedApps = mutableStateOf(emptyList<AppIdentity>())
    private val selectedApp = mutableStateOf<AppIdentity?>(null)
    private val selectedIncident = mutableStateOf<IncidentGroup?>(null)
    private val appSettings by lazy { AppSettingsStore(this) }
    private val includeDeviceInfo by lazy { mutableStateOf(appSettings.includeDeviceInfo()) }
    private val feedTimeModes = mutableMapOf<String, TimeMode>()
    private var pendingRecording: RecordingInfo? = null
    private var pendingIncident: IncidentGroup? = null
    private var pendingZip = true
    private val exportZipLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri?.let(::enqueueExport)
    }
    private val exportPlainLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        uri?.let(::enqueueExport)
    }
    private val shizuku = AndroidShizukuAccess()
    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == SHIZUKU_PERMISSION) {
            if (grantResult == PackageManager.PERMISSION_GRANTED && startCapture(AccessBackend.SHIZUKU)) {
                screen.value = RootScreen.APPS
            } else {
                screen.value = RootScreen.ACCESS
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        window.statusBarColor = android.graphics.Color.rgb(23, 19, 16)
        installedApps.value = PackageManagerAppSource(packageManager).listInstalled()
        Shizuku.addRequestPermissionResultListener(permissionListener)
        if (!startCapture(AccessBackend.SHIZUKU)) screen.value = RootScreen.ACCESS
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when (screen.value) {
                    RootScreen.FEED -> screen.value = RootScreen.APPS
                    RootScreen.INCIDENT_DETAIL -> screen.value = RootScreen.INCIDENTS
                    RootScreen.AI_REPORT -> screen.value = RootScreen.INCIDENT_DETAIL
                    RootScreen.INCIDENTS, RootScreen.RECORDINGS, RootScreen.SETTINGS -> screen.value = RootScreen.APPS
                    RootScreen.ADB_HELP -> screen.value = RootScreen.ACCESS
                    RootScreen.DEV_SETTINGS -> screen.value = RootScreen.SETTINGS
                    RootScreen.SIMULATED_ACCESS -> screen.value = RootScreen.DEV_SETTINGS
                    else -> finish()
                }
            }
        })
        handleIncidentLink(intent)
        setContent {
            LogScopeTheme {
                var splashComplete by rememberSaveable { mutableStateOf(false) }
                val reducedMotion = remember { isSystemAnimationDisabled() }
                if (!splashComplete) {
                    LogScopedSplashScreen(
                        reducedMotion = reducedMotion,
                        onComplete = { splashComplete = true },
                    )
                } else when (screen.value) {
                    RootScreen.APPS -> InstalledAppsScreen(
                        apps = installedApps.value,
                        backend = backend.value,
                        onApp = ::openApp,
                        onIncidents = { screen.value = RootScreen.INCIDENTS },
                        onRecordings = { screen.value = RootScreen.RECORDINGS },
                        onSettings = { screen.value = RootScreen.SETTINGS },
                        onAccess = { screen.value = if (backend.value == AccessBackend.ADB) RootScreen.ADB_HELP else RootScreen.ACCESS },
                    )
                    RootScreen.FEED -> selectedApp.value?.let { app ->
                        LiveFeedScreen(
                            app = app,
                            repository = (application as LogScopeApp).liveLogs,
                            recordingController = (application as LogScopeApp).recordingController,
                            timeMode = feedTimeModes[app.packageName] ?: TimeMode.LIVE,
                            onTimeModeChange = { feedTimeModes[app.packageName] = it },
                            onStartRecording = { filter -> startRecording(app.packageName, filter) },
                            onStopRecording = ::stopRecording,
                            backend = backend.value,
                            onBack = { screen.value = RootScreen.APPS },
                        )
                    }
                    RootScreen.RECORDINGS -> RecordingsScreen(
                        controller = (application as LogScopeApp).recordingController,
                        includeDeviceInfo = includeDeviceInfo.value,
                        onIncludeDeviceInfoChange = ::updateIncludeDeviceInfo,
                        onExport = ::beginExportRecording,
                        onStopRecording = ::stopRecording,
                        onDelete = { recording -> deleteRecording(recording.id) },
                        onBack = { screen.value = RootScreen.APPS },
                        onIncidents = { screen.value = RootScreen.INCIDENTS },
                    )
                    RootScreen.INCIDENTS -> IncidentsScreen(
                        storage = (application as LogScopeApp).incidentStorage,
                        onApps = { screen.value = RootScreen.APPS },
                        onRecordings = { screen.value = RootScreen.RECORDINGS },
                        onIncident = ::openIncident,
                        onDeleteAll = ::deleteAllHistory,
                    )
                    RootScreen.INCIDENT_DETAIL -> selectedIncident.value?.let { group ->
                        IncidentDetailScreen(
                            group = group,
                            onBack = { screen.value = RootScreen.INCIDENTS },
                            onExport = { beginExportIncident(group) },
                            onAiReport = { screen.value = RootScreen.AI_REPORT },
                            includeDeviceInfo = includeDeviceInfo.value,
                            onIncludeDeviceInfoChange = ::updateIncludeDeviceInfo,
                            onDelete = ::deleteSelectedIncident,
                        )
                    }
                    RootScreen.AI_REPORT -> selectedIncident.value?.let { group ->
                        AiReportScreen(
                            group = group,
                            settingsStore = (application as LogScopeApp).aiSettingsStore,
                            credentialVault = (application as LogScopeApp).aiCredentialVault,
                            reportStore = (application as LogScopeApp).aiReportStore,
                            onBack = { screen.value = RootScreen.INCIDENT_DETAIL },
                        )
                    }
                    RootScreen.SETTINGS -> SettingsScreen(
                        backend = backend.value,
                        includeDeviceInfo = includeDeviceInfo.value,
                        onIncludeDeviceInfoChange = ::updateIncludeDeviceInfo,
                        onAccess = { screen.value = if (backend.value == AccessBackend.ADB) RootScreen.ADB_HELP else RootScreen.ACCESS },
                        onBack = { screen.value = RootScreen.APPS },
                        onOpenDevSettings = { screen.value = RootScreen.DEV_SETTINGS },
                        settingsStore = (application as LogScopeApp).aiSettingsStore,
                        credentialVault = (application as LogScopeApp).aiCredentialVault,
                    )
                    RootScreen.DEV_SETTINGS -> DevSettingsScreen(
                        onSimulateAccess = { screen.value = RootScreen.SIMULATED_ACCESS },
                        onBack = { screen.value = RootScreen.SETTINGS },
                    )
                    RootScreen.SIMULATED_ACCESS -> SimulatedAccessScreen(
                        onBack = { screen.value = RootScreen.DEV_SETTINGS },
                    )
                    RootScreen.ACCESS -> FinalMixAccessErrorScreen(
                        shizukuAvailable = shizuku.isAvailable(),
                        permissionGranted = shizuku.hasPermission(),
                        onRequestPermission = ::requestShizuku,
                        onUseAdb = {
                            backend.value = AccessBackend.ADB
                            if (startCapture(AccessBackend.ADB)) screen.value = RootScreen.APPS
                            else screen.value = RootScreen.ADB_HELP
                        },
                        onBack = {
                            if (shizuku.hasPermission()) screen.value = RootScreen.APPS else finish()
                        },
                    )
                    RootScreen.ADB_HELP -> FinalMixAdbHelpScreen(
                        hasPermission = hasReadLogs(),
                        onCheck = {
                            if (startCapture(AccessBackend.ADB)) screen.value = RootScreen.APPS
                        },
                        onBack = {
                            backend.value = AccessBackend.SHIZUKU
                            screen.value = RootScreen.ACCESS
                        },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (screen.value == RootScreen.ACCESS && shizuku.isAvailable() && shizuku.hasPermission()) {
            if (startCapture(AccessBackend.SHIZUKU)) screen.value = RootScreen.APPS
        } else if (screen.value == RootScreen.ADB_HELP && hasReadLogs()) {
            if (startCapture(AccessBackend.ADB)) screen.value = RootScreen.APPS
        }
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        super.onDestroy()
    }


    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncidentLink(intent)
    }

    private fun handleIncidentLink(intent: Intent?) {
        val signature = intent?.getStringExtra(EXTRA_INCIDENT_SIGNATURE) ?: return
        Thread {
            val group = (application as LogScopeApp).incidentStorage.getGroup(signature)
            runOnUiThread { group?.let(::openIncident) }
        }.start()
    }

    private fun openIncident(group: IncidentGroup) {
        selectedIncident.value = group
        screen.value = RootScreen.INCIDENT_DETAIL
    }

    private fun deleteAllHistory() {
        Thread {
            (application as LogScopeApp).incidentStorage.deleteAll()
            (application as LogScopeApp).aiReportStore.deleteAll()
        }.start()
    }

    private fun deleteSelectedIncident() {
        val group = selectedIncident.value ?: return
        Thread {
            (application as LogScopeApp).incidentStorage.deleteGroup(group.signature)
            (application as LogScopeApp).aiReportStore.delete(group.signature)
            runOnUiThread {
                selectedIncident.value = null
                screen.value = RootScreen.INCIDENTS
            }
        }.start()
    }


    private fun startRecording(packageName: String, filter: andromedvn.logscope.logs.LogFilter) {
        Thread { (application as LogScopeApp).recordingController.start(packageName, filter) }.start()
    }

    private fun stopRecording() {
        Thread { (application as LogScopeApp).recordingController.stop() }.start()
    }

    private fun deleteRecording(id: String) {
        Thread { (application as LogScopeApp).recordingController.deleteRecording(id) }.start()
    }

    private fun updateIncludeDeviceInfo(value: Boolean) {
        appSettings.setIncludeDeviceInfo(value)
        includeDeviceInfo.value = value
    }

    private fun beginExportRecording(recording: RecordingInfo, zip: Boolean) {
        pendingRecording = recording
        pendingIncident = null
        pendingZip = zip
        if (zip) exportZipLauncher.launch("LogScope-${recording.packageName}-${recording.id}.zip")
        else exportPlainLauncher.launch("LogScope-${recording.packageName}-${recording.id}.log")
    }

    private fun beginExportIncident(group: IncidentGroup) {
        pendingRecording = null
        pendingIncident = group
        pendingZip = true
        exportZipLauncher.launch("LogScope-incident-${group.type}-${System.currentTimeMillis()}.zip")
    }

    private fun enqueueExport(uri: Uri) {
        ExportWorker.enqueue(
            context = this,
            uri = uri,
            recordingId = pendingRecording?.id,
            incidentSignature = pendingIncident?.signature,
            includeDeviceInfo = includeDeviceInfo.value,
            format = if (pendingZip) "zip" else "plain",
        )
        Toast.makeText(this, "Export queued", Toast.LENGTH_SHORT).show()
    }

    private fun openApp(app: AppIdentity) {
        if (!startCapture(backend.value)) return
        (application as LogScopeApp).liveLogs.observe(app.packageName)
        selectedApp.value = app
        screen.value = RootScreen.FEED
    }

    private fun requestShizuku() {
        when {
            !shizuku.isAvailable() -> {
                val launch = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                if (launch != null) startActivity(launch)
            }
            !shizuku.hasPermission() -> Shizuku.requestPermission(SHIZUKU_PERMISSION)
            else -> if (startCapture(AccessBackend.SHIZUKU)) screen.value = RootScreen.APPS
        }
    }

    private fun startCapture(selectedBackend: AccessBackend): Boolean {
        when (selectedBackend) {
            AccessBackend.SHIZUKU -> if (!shizuku.isAvailable() || !shizuku.hasPermission()) {
                screen.value = RootScreen.ACCESS
                return false
            }
            AccessBackend.ADB -> if (!hasReadLogs()) {
                screen.value = RootScreen.ADB_HELP
                return false
            }
        }
        backend.value = selectedBackend
        val intent = Intent(this, LogCaptureService::class.java)
            .setAction(LogCaptureService.ACTION_START)
            .putExtra(LogCaptureService.EXTRA_BACKEND, selectedBackend.preference)
        startForegroundService(intent)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), NOTIFICATION_PERMISSION)
        }
        return true
    }

    private fun isSystemAnimationDisabled(): Boolean = listOf(
        Settings.Global.ANIMATOR_DURATION_SCALE,
        Settings.Global.TRANSITION_ANIMATION_SCALE,
        Settings.Global.WINDOW_ANIMATION_SCALE,
    ).any { scale ->
        Settings.Global.getFloat(contentResolver, scale, 1f) == 0f
    }

    companion object {
        private const val SHIZUKU_PERMISSION = 41
        private const val NOTIFICATION_PERMISSION = 42
        const val EXTRA_INCIDENT_SIGNATURE = "andromedvn.logscope.extra.INCIDENT_SIGNATURE"
        const val ACTION_OPEN_INCIDENT = "andromedvn.logscope.action.OPEN_INCIDENT"
    }
}
