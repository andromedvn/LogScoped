package andromedvn.logscope

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import andromedvn.logscope.access.AccessBackend
import andromedvn.logscope.access.AndroidShizukuAccess
import andromedvn.logscope.access.LogCaptureService
import andromedvn.logscope.access.hasReadLogs
import andromedvn.logscope.apps.AppIdentity
import andromedvn.logscope.apps.PackageManagerAppSource
import andromedvn.logscope.incidents.IncidentGroup
import andromedvn.logscope.ui.IncidentDetailScreen
import andromedvn.logscope.ui.IncidentsScreen
import andromedvn.logscope.ui.AccessErrorScreen
import andromedvn.logscope.ui.AdbHelpScreen
import andromedvn.logscope.ui.InstalledAppsScreen
import andromedvn.logscope.ui.LiveFeedScreen
import andromedvn.logscope.ui.LogScopeTheme
import rikka.shizuku.Shizuku

private enum class RootScreen { APPS, FEED, INCIDENTS, INCIDENT_DETAIL, ACCESS, ADB_HELP }

class MainActivity : ComponentActivity() {
    private val screen = mutableStateOf(RootScreen.APPS)
    private val backend = mutableStateOf(AccessBackend.SHIZUKU)
    private val installedApps = mutableStateOf(emptyList<AppIdentity>())
    private val selectedApp = mutableStateOf<AppIdentity?>(null)
    private val selectedIncident = mutableStateOf<IncidentGroup?>(null)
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
                    RootScreen.INCIDENTS -> screen.value = RootScreen.APPS
                    RootScreen.ADB_HELP -> screen.value = RootScreen.ACCESS
                    else -> finish()
                }
            }
        })
        handleIncidentLink(intent)
        setContent {
            LogScopeTheme {
                when (screen.value) {
                    RootScreen.APPS -> InstalledAppsScreen(
                        apps = installedApps.value,
                        backend = backend.value,
                        onApp = ::openApp,
                        onIncidents = { screen.value = RootScreen.INCIDENTS },
                        onAccess = { screen.value = if (backend.value == AccessBackend.ADB) RootScreen.ADB_HELP else RootScreen.ACCESS },
                    )
                    RootScreen.FEED -> selectedApp.value?.let { app ->
                        LiveFeedScreen(
                            app = app,
                            repository = (application as LogScopeApp).liveLogs,
                            backend = backend.value,
                            onBack = { screen.value = RootScreen.APPS },
                        )
                    }
                    RootScreen.INCIDENTS -> IncidentsScreen(
                        storage = (application as LogScopeApp).incidentStorage,
                        onApps = { screen.value = RootScreen.APPS },
                        onIncident = ::openIncident,
                    )
                    RootScreen.INCIDENT_DETAIL -> selectedIncident.value?.let { group ->
                        IncidentDetailScreen(
                            group = group,
                            onBack = { screen.value = RootScreen.INCIDENTS },
                            onDelete = ::deleteSelectedIncident,
                        )
                    }
                    RootScreen.ACCESS -> AccessErrorScreen(
                        shizukuAvailable = shizuku.isAvailable(),
                        permissionGranted = shizuku.hasPermission(),
                        onRequest = ::requestShizuku,
                        onRetry = {
                            if (startCapture(AccessBackend.SHIZUKU)) screen.value = RootScreen.APPS
                        },
                        onAdb = {
                            backend.value = AccessBackend.ADB
                            if (startCapture(AccessBackend.ADB)) screen.value = RootScreen.APPS
                            else screen.value = RootScreen.ADB_HELP
                        },
                    )
                    RootScreen.ADB_HELP -> AdbHelpScreen(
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

    private fun deleteSelectedIncident() {
        val group = selectedIncident.value ?: return
        Thread {
            (application as LogScopeApp).incidentStorage.deleteGroup(group.signature)
            runOnUiThread {
                selectedIncident.value = null
                screen.value = RootScreen.INCIDENTS
            }
        }.start()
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

    companion object {
        private const val SHIZUKU_PERMISSION = 41
        private const val NOTIFICATION_PERMISSION = 42
        const val EXTRA_INCIDENT_SIGNATURE = "andromedvn.logscope.extra.INCIDENT_SIGNATURE"
    }
}
