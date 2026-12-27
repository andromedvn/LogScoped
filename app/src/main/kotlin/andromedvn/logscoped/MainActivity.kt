package andromedvn.logscoped

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import andromedvn.logscoped.access.AccessBackend
import andromedvn.logscoped.access.AndroidShizukuAccess
import andromedvn.logscoped.access.CaptureState
import andromedvn.logscoped.access.LogCaptureService
import andromedvn.logscoped.access.hasReadLogs
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import andromedvn.logscoped.apps.AppIdentity
import andromedvn.logscoped.apps.AppTypeFilter
import andromedvn.logscoped.apps.PackageManagerAppSource
import andromedvn.logscoped.incidents.IncidentGroup
import andromedvn.logscoped.incidents.IncidentType
import andromedvn.logscoped.logs.AttributedLogEntry
import andromedvn.logscoped.logs.LiveLogRepository
import andromedvn.logscoped.logs.LogFilter
import andromedvn.logscoped.recordings.ExportWorker
import andromedvn.logscoped.recordings.RecordingImporter
import andromedvn.logscoped.recordings.RecordingInfo
import andromedvn.logscoped.ui.AccessErrorScreen
import andromedvn.logscoped.ui.AdbHelpScreen
import andromedvn.logscoped.ui.AppSettingsStore
import andromedvn.logscoped.ui.SavedSortOrder
import andromedvn.logscoped.ui.AppTourRegistry
import andromedvn.logscoped.ui.AppTourState
import andromedvn.logscoped.ui.DevSettingsScreen
import andromedvn.logscoped.ui.IncidentDetailScreen
import andromedvn.logscoped.ui.IncidentsScreen
import andromedvn.logscoped.ui.InstalledAppsScreen
import andromedvn.logscoped.ui.LiveFeedScreen
import andromedvn.logscoped.ui.LogScopedColors
import andromedvn.logscoped.ui.LogScopedTheme
import andromedvn.logscoped.ui.LogScopedSplashScreen
import andromedvn.logscoped.ui.LogScopedTourSteps
import andromedvn.logscoped.ui.OnboardingScreen
import andromedvn.logscoped.ui.RecordingsScreen
import andromedvn.logscoped.ui.SavedLogViewerScreen
import andromedvn.logscoped.ui.SettingsScreen
import andromedvn.logscoped.ui.TourStepOverlay
import andromedvn.logscoped.ui.generateMonochromaticHexPalette
import andromedvn.logscoped.ui.parseHexColor
import andromedvn.logscoped.utils.LogScopedLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class RootScreen {
    ONBOARDING,
    APPS,
    FEED,
    SAVED,
    SAVED_LOG_VIEWER,
    INCIDENTS,
    INCIDENT_DETAIL,
    SETTINGS,
    ACCESS,
    ADB_HELP,
    DEV_SETTINGS,
}

class MainActivity : ComponentActivity() {
    private val appSettings by lazy { AppSettingsStore(this) }
    private val screenName = mutableStateOf(RootScreen.APPS.name)
    private val onboardingReviewMode = mutableStateOf(false)
    private val backend = mutableStateOf(AccessBackend.SHIZUKU)
    private val installedApps = mutableStateOf(emptyList<AppIdentity>())
    private val selectedPackageName = mutableStateOf<String?>(null)
    private val selectedIncidentSig = mutableStateOf<String?>(null)
    private val selectedIncident = mutableStateOf<IncidentGroup?>(null)

    private val seedHex by lazy { mutableStateOf(appSettings.seedHex()) }
    private val themeMode by lazy { mutableStateOf(appSettings.themeMode()) }
    private val backgroundMode by lazy { mutableStateOf(appSettings.backgroundMode()) }
    private val pauseOnLowBattery by lazy { mutableStateOf(appSettings.pauseOnLowBattery()) }
    private val bufferSize by lazy { mutableIntStateOf(appSettings.bufferSize()) }
    private val maxRecordingMiB by lazy { mutableIntStateOf(appSettings.maxRecordingMiB()) }
    private val crashNotifications by lazy { mutableStateOf(appSettings.crashNotifications()) }
    private val autoStopOnCrash by lazy { mutableStateOf(appSettings.autoStopOnCrash()) }
    private val logcatBuffers by lazy { mutableStateOf(appSettings.logcatBuffers()) }
    private val savedSortOrder by lazy {
        mutableStateOf(SavedSortOrder.entries.firstOrNull { it.preference == appSettings.savedSortOrder() } ?: SavedSortOrder.NEWEST)
    }
    private val includeDeviceInfo by lazy { mutableStateOf(appSettings.includeDeviceInfo()) }
    private val redactSecrets by lazy { mutableStateOf(appSettings.redactSecrets()) }
    private val showPidTid by lazy { mutableStateOf(appSettings.showPidTid()) }
    private val feedSoftWrap by lazy { mutableStateOf(appSettings.softWrap()) }
    private val feedCompact by lazy { mutableStateOf(appSettings.compactView()) }
    private val verboseDiagnostics by lazy { mutableStateOf(appSettings.verboseDiagnostics()) }

    private var pendingRecording: RecordingInfo? = null
    private var pendingIncident: IncidentGroup? = null
    private var pendingZip = true

    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                Thread {
                    val result = runCatching {
                        val app = application as LogScopedApp
                        val bytes = contentResolver.openInputStream(uri)?.use { input -> input.readBytes() }
                            ?: throw IllegalArgumentException("Cannot read the selected file")
                        val name = contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                            val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
                        }
                        val importer = RecordingImporter(
                            app.recordingController,
                            app.filesDir.toPath().resolve("recordings"),
                            { System.currentTimeMillis() / 1000L },
                        )
                        val isZip = (name?.endsWith(".zip", true) == true) ||
                            (contentResolver.getType(uri) == "application/zip")
                        if (isZip) {
                            importer.importStream(java.io.ByteArrayInputStream(bytes), name ?: "Imported", isZip = true)
                        } else {
                            importer.importStream(java.io.ByteArrayInputStream(bytes), name ?: "Imported", isZip = false)
                        }
                    }
                    runOnUiThread {
                        val message = result.fold(
                            onSuccess = { "Imported ${it.displayName}" },
                            onFailure = { error -> error.message ?: "Import failed" },
                        )
                        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                    }
                }.start()
            }
        }

    private val exportZipLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri?.let(::enqueueExport)
    }
    private val exportPlainLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        uri?.let(::enqueueExport)
    }
    private val exportDiagLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        uri?.let { writeFilesToUri(it, LogScopedLogger.getDiagnosticLogs(this), "No diagnostic events found.") }
    }
    private val exportCrashLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        uri?.let { writeFilesToUri(it, LogScopedLogger.getCrashLogs(this), "No crash logs found.") }
    }

    private val shizuku = AndroidShizukuAccess()
    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == SHIZUKU_PERMISSION) {
            if (currentScreen() == RootScreen.ONBOARDING) {
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    backend.value = AccessBackend.SHIZUKU
                    appSettings.setAccessBackend(AccessBackend.SHIZUKU.preference)
                    startCapture(AccessBackend.SHIZUKU)
                }
            } else {
                screenName.value = if (grantResult == PackageManager.PERMISSION_GRANTED && startCapture(AccessBackend.SHIZUKU)) {
                    RootScreen.APPS.name
                } else {
                    RootScreen.ACCESS.name
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Paint saved hex synchronously before setContent to avoid any gray flash.
        val savedHex = appSettings.seedHex()
        val savedMode = appSettings.themeMode()
        LogScopedColors.applySeed(savedHex, savedMode)
        val initialBg = generateMonochromaticHexPalette(parseHexColor(savedHex) ?: 0xFFFF8000L).background.toInt()
        window.setBackgroundDrawable(ColorDrawable(initialBg))

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState != null) {
            screenName.value = savedInstanceState.getString(STATE_SCREEN) ?: RootScreen.APPS.name
            selectedPackageName.value = savedInstanceState.getString(STATE_PKG)
            selectedIncidentSig.value = savedInstanceState.getString(STATE_INCIDENT_SIG)
            backend.value = AccessBackend.fromPreference(savedInstanceState.getString(STATE_BACKEND))
            onboardingReviewMode.value = savedInstanceState.getBoolean(STATE_REVIEW, false)
        } else {
            backend.value = AccessBackend.fromPreference(appSettings.accessBackend())
            if (!appSettings.hasSeenOnboarding()) {
                screenName.value = RootScreen.ONBOARDING.name
            } else if (!startCapture(backend.value)) {
                screenName.value = if (backend.value == AccessBackend.ADB) RootScreen.ADB_HELP.name else RootScreen.ACCESS.name
            }
        }

        refreshInstalledApps()
        Shizuku.addRequestPermissionResultListener(permissionListener)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (AppTourState.active) {
                    if (AppTourState.stepIndex > 0) {
                        AppTourState.stepIndex--
                        syncTourScreen()
                    } else {
                        endTour()
                    }
                    return
                }
                when (currentScreen()) {
                    RootScreen.ONBOARDING -> if (onboardingReviewMode.value) {
                        onboardingReviewMode.value = false
                        screenName.value = RootScreen.SETTINGS.name
                    } else finish()
                    RootScreen.FEED -> screenName.value = RootScreen.APPS.name
                    RootScreen.INCIDENT_DETAIL -> screenName.value = RootScreen.INCIDENTS.name
                    RootScreen.INCIDENTS, RootScreen.SAVED, RootScreen.SETTINGS, RootScreen.DEV_SETTINGS -> screenName.value = RootScreen.APPS.name
                    RootScreen.ADB_HELP -> screenName.value = RootScreen.ACCESS.name
                    else -> finish()
                }
            }
        })
        handleIncidentLink(intent)

        setContent {
            LogScopedTheme {
                var splashComplete by rememberSaveable { mutableStateOf(false) }
                var incidentCount by remember { mutableIntStateOf(0) }
                var savedFileCount by remember { mutableIntStateOf(0) }
                var storageUsedBytes by remember { mutableLongStateOf(0L) }
                var savedFilesBytes by remember { mutableLongStateOf(0L) }
                var incidentBytesUsed by remember { mutableLongStateOf(0L) }
                val reducedMotion = remember { isSystemAnimationDisabled() }
                val app = application as LogScopedApp

                LaunchedEffect(Unit) {
                    while (true) {
                        val counts = withContext(Dispatchers.IO) {
                            val incidentCount = app.incidentStorage.groupCount()
                            // File-tree walks only run while a storage-aware screen is
                            // visible; the cheap incident count serves the badge alone.
                            val storageVisible = currentScreen() == RootScreen.SETTINGS ||
                                currentScreen() == RootScreen.DEV_SETTINGS
                            if (!storageVisible) {
                                listOf(incidentCount)
                            } else {
                                val saved = app.savedFilesBytes()
                                val incidents = app.incidentsBytes()
                                listOf(
                                    incidentCount,
                                    app.recordingController.listRecordings().size,
                                    saved + incidents,
                                    saved,
                                    incidents,
                                )
                            }
                        }
                        incidentCount = counts[0] as Int
                        if (counts.size == 5) {
                            savedFileCount = counts[1] as Int
                            storageUsedBytes = counts[2] as Long
                            savedFilesBytes = counts[3] as Long
                            incidentBytesUsed = counts[4] as Long
                        }
                        delay(1_500)
                    }
                }
                LaunchedEffect(selectedIncidentSig.value) {
                    val sig = selectedIncidentSig.value
                    if (sig != null && selectedIncident.value?.signature != sig) {
                        selectedIncident.value = withContext(Dispatchers.IO) { app.incidentStorage.getGroup(sig) }
                    }
                }

                val appsListState = rememberLazyListState()
                var appsQuery by rememberSaveable { mutableStateOf("") }
                var appsFilterName by rememberSaveable { mutableStateOf(AppTypeFilter.USER.name) }
                val incidentsListState = rememberLazyListState()
                var incidentsFilterName by rememberSaveable { mutableStateOf<String?>(null) }
                val savedListState = rememberLazyListState()

                if (!splashComplete) {
                    LogScopedSplashScreen(
                        reducedMotion = reducedMotion,
                        onComplete = { splashComplete = true },
                    )
                } else {
                    Box(Modifier.fillMaxSize()) {
                        when (currentScreen()) {
                            RootScreen.ONBOARDING -> OnboardingScreen(
                                reviewMode = onboardingReviewMode.value,
                                shizukuAvailable = { shizuku.isAvailable() },
                                shizukuGranted = { shizuku.hasPermission() },
                                onRequestShizuku = ::requestShizuku,
                                onBackendSelected = { selected ->
                                    backend.value = selected
                                    appSettings.setAccessBackend(selected.preference)
                                    startCapture(selected)
                                },
                                onComplete = { launchTour ->
                                    appSettings.setHasSeenOnboarding(true)
                                    val wasReview = onboardingReviewMode.value
                                    onboardingReviewMode.value = false
                                    if (wasReview) {
                                        screenName.value = RootScreen.SETTINGS.name
                                    } else {
                                        screenName.value = RootScreen.APPS.name
                                        startCapture(backend.value)
                                        if (launchTour && !appSettings.hasSeenTour()) {
                                            AppTourState.start()
                                        }
                                    }
                                },
                            )
                            RootScreen.APPS -> InstalledAppsScreen(
                                apps = installedApps.value,
                                backend = backend.value,
                                liveLogs = app.liveLogs,
                                recordingController = app.recordingController,
                                query = appsQuery,
                                onQueryChange = { appsQuery = it },
                                selectedType = AppTypeFilter.valueOf(appsFilterName),
                                onSelectedTypeChange = { appsFilterName = it.name },
                                listState = appsListState,
                                onApp = ::openApp,
                                onOpenLive = ::openLiveLogs,
                                onAccess = {
                                    screenName.value = if (backend.value == AccessBackend.ADB) RootScreen.ADB_HELP.name else RootScreen.ACCESS.name
                                },
                                onIncidents = { screenName.value = RootScreen.INCIDENTS.name },
                                onSaved = { screenName.value = RootScreen.SAVED.name },
                                onSettings = { screenName.value = RootScreen.SETTINGS.name },
                                onOpenDevSettings = { screenName.value = RootScreen.DEV_SETTINGS.name },
                            )
                            RootScreen.FEED -> {
                                val pkg = selectedPackageName.value
                                val selectedApp = if (pkg == LiveLogRepository.GLOBAL_KEY) null
                                else installedApps.value.firstOrNull { it.packageName == pkg }
                                LiveFeedScreen(
                                    app = selectedApp,
                                    repository = app.liveLogs,
                                    recordingController = app.recordingController,
                                    backend = backend.value,
                                    bufferSizeLimit = bufferSize.intValue,
                                    maxRecordingMiB = maxRecordingMiB.intValue,
                                    showPidTid = showPidTid.value,
                                    pausedForLowBattery = app.pausedForLowBattery,
                                    onSaveLogs = ::saveLogsSnapshot,
                                    onStartRecording = ::startRecording,
                                    onStopRecording = ::stopRecording,
                                    onBack = { screenName.value = RootScreen.APPS.name },
                                    softWrap = feedSoftWrap.value,
                                    onSoftWrapChange = {
                                        appSettings.setSoftWrap(it)
                                        feedSoftWrap.value = it
                                    },
                                    compact = feedCompact.value,
                                    onCompactChange = {
                                        appSettings.setCompactView(it)
                                        feedCompact.value = it
                                    },
                                    )
                            }
                            RootScreen.SAVED -> RecordingsScreen(
                                controller = app.recordingController,
                                apps = installedApps.value,
                                listState = savedListState,
                                maxRecordingMiB = maxRecordingMiB.intValue,
                                includeDeviceInfo = includeDeviceInfo.value,
                                onIncludeDeviceInfoChange = ::updateIncludeDeviceInfo,
                                onExport = ::beginExportRecording,
                                onStopRecording = ::stopRecording,
                                onDelete = { recording -> deleteRecording(recording.id) },
                                onApps = { screenName.value = RootScreen.APPS.name },
                                onIncidents = { screenName.value = RootScreen.INCIDENTS.name },
                                redactSecrets = redactSecrets.value,
                                onRedactSecretsChange = {
                                    appSettings.setRedactSecrets(it)
                                    redactSecrets.value = it
                                },
                                savedSortOrder = savedSortOrder.value,
                                onViewRecording = { recording ->
                                    viewerRecording = recording
                                    screenName.value = RootScreen.SAVED_LOG_VIEWER.name
                                },
                                onRenameRecording = ::renameRecording,
                                onImport = { importLauncher.launch(arrayOf("text/plain", "application/octet-stream", "application/zip")) },
                            )
                            RootScreen.SAVED_LOG_VIEWER -> {
                                val target = viewerRecording
                                if (target == null) {
                                    screenName.value = RootScreen.SAVED.name
                                } else {
                                    SavedLogViewerScreen(
                                        recording = target,
                                        apps = installedApps.value,
                                        softWrap = feedSoftWrap.value,
                                        onSoftWrapChange = {
                                            appSettings.setSoftWrap(it)
                                            feedSoftWrap.value = it
                                        },
                                        compact = feedCompact.value,
                                        onCompactChange = {
                                            appSettings.setCompactView(it)
                                            feedCompact.value = it
                                        },
                                        onRename = { name ->
                                            renameRecording(target, name)
                                        },
                                        onSaveSnippet = { bytes, suggestedName ->
                                            Thread {
                                                val result = runCatching { app.recordingController.importRecording(bytes, suggestedName) }
                                                runOnUiThread {
                                                    val message = result.fold(
                                                        onSuccess = { "Snippet saved" },
                                                        onFailure = { error -> error.message ?: "Snippet save failed" },
                                                    )
                                                    Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
                                                }
                                            }.start()
                                        },
                                        onExport = ::beginExportRecording,
                                        onBack = { screenName.value = RootScreen.SAVED.name },
                                    )
                                }
                            }
                            RootScreen.INCIDENTS -> IncidentsScreen(
                                storage = app.incidentStorage,
                                apps = installedApps.value,
                                typeFilter = incidentsFilterName?.let { IncidentType.valueOf(it) },
                                onTypeFilterChange = { incidentsFilterName = it?.name },
                                listState = incidentsListState,
                                onApps = { screenName.value = RootScreen.APPS.name },
                                onSaved = { screenName.value = RootScreen.SAVED.name },
                                onIncident = ::openIncident,
                                onDeleteAll = ::deleteAllHistory,
                            )
                            RootScreen.INCIDENT_DETAIL -> {
                                val group = selectedIncident.value
                                if (group != null) {
                                    IncidentDetailScreen(
                                        group = group,
                                        onBack = { screenName.value = RootScreen.INCIDENTS.name },
                                        onExport = { zip -> beginExportIncident(group, zip) },
                                        includeDeviceInfo = includeDeviceInfo.value,
                                        onIncludeDeviceInfoChange = ::updateIncludeDeviceInfo,
                                        redactSecrets = redactSecrets.value,
                                        onRedactSecretsChange = {
                                            appSettings.setRedactSecrets(it)
                                            redactSecrets.value = it
                                        },
                                        installedAppLabel = installedApps.value.firstOrNull { it.packageName in group.packages }?.label,
                                        installedAppVersion = null,
                                        onDelete = ::deleteSelectedIncident,
                                    )
                                } else {
                                    screenName.value = RootScreen.INCIDENTS.name
                                }
                            }
                            RootScreen.SETTINGS -> SettingsScreen(
                                backend = backend.value,
                                systemBufferInfo = app.systemBufferInfo,
                                seedHex = seedHex.value,
                                themeMode = themeMode.value,
                                backgroundMode = backgroundMode.value,
                                pauseOnLowBattery = pauseOnLowBattery.value,
                                bufferSize = bufferSize.intValue,
                                maxRecordingMiB = maxRecordingMiB.intValue,
                                crashNotifications = crashNotifications.value,
                                autoStopOnCrash = autoStopOnCrash.value,
                                onAutoStopOnCrashChange = {
                                    appSettings.setAutoStopOnCrash(it)
                                    autoStopOnCrash.value = it
                                },
                                logcatBuffers = logcatBuffers.value,
                                onLogcatBuffersChange = ::updateLogcatBuffers,
                                savedSortOrder = savedSortOrder.value,
                                onSavedSortOrderChange = ::updateSavedSortOrder,
                                includeDeviceInfo = includeDeviceInfo.value,
                                storageUsedBytes = storageUsedBytes,
                                savedBytes = savedFilesBytes,
                                savedCount = savedFileCount,
                                incidentBytes = incidentBytesUsed,
                                incidentCount = incidentCount,
                                storageProgress = if (storageUsedBytes > 0L) {
                                    savedFilesBytes.toFloat() / storageUsedBytes.toFloat()
                                } else 0f,
                                onSeedHexChange = ::updateSeedHex,
                                onThemeModeChange = ::updateThemeMode,
                                onBackgroundModeChange = ::updateBackgroundMode,
                                onPauseOnLowBatteryChange = ::updatePauseOnLowBattery,
                                onBufferSizeChange = ::updateBufferSize,
                                onMaxRecordingMiBChange = ::updateMaxRecordingMiB,
                                onCrashNotificationsChange = ::updateCrashNotifications,
                                onIncludeDeviceInfoChange = ::updateIncludeDeviceInfo,
                                onDeleteAllSaved = ::deleteAllSaved,
                                onDeleteAllIncidents = ::deleteAllHistory,
                                onReplayOnboarding = {
                                    onboardingReviewMode.value = true
                                    screenName.value = RootScreen.ONBOARDING.name
                                },
                                onReplayTour = {
                                    screenName.value = RootScreen.APPS.name
                                    AppTourState.start()
                                },
                                onAccess = {
                                    screenName.value = if (backend.value == AccessBackend.ADB) RootScreen.ADB_HELP.name else RootScreen.ACCESS.name
                                },
                                onBack = { screenName.value = RootScreen.APPS.name },
                            )
                            RootScreen.DEV_SETTINGS -> DevSettingsScreen(
                                backend = backend.value,
                                systemBufferInfo = app.systemBufferInfo,
                                observedApps = app.liveLogs.observedAppCount(),
                                captureState = app.captureState,
                                savedFileCount = savedFileCount,
                                incidentCount = incidentCount,
                                showPidTid = showPidTid.value,
                                verboseDiagnostics = verboseDiagnostics.value,
                                onShowPidTidChange = {
                                    appSettings.setShowPidTid(it)
                                    showPidTid.value = it
                                },
                                onVerboseDiagnosticsChange = {
                                    appSettings.setVerboseDiagnostics(it)
                                    verboseDiagnostics.value = it
                                },
                                onExportDiagnostics = { exportDiagLauncher.launch("LogScoped-diagnostics-${stamp()}.txt") },
                                onExportCrashLogs = { exportCrashLauncher.launch("LogScoped-crash-logs-${stamp()}.txt") },
                                onClearDiagnostics = {
                                    LogScopedLogger.clearLogs(this@MainActivity)
                                    Toast.makeText(this@MainActivity, "Diagnostic logs cleared", Toast.LENGTH_SHORT).show()
                                },
                                onBack = { screenName.value = RootScreen.APPS.name },
                            )
                            RootScreen.ACCESS -> AccessErrorScreen(
                                shizukuAvailable = shizuku.isAvailable(),
                                permissionGranted = shizuku.hasPermission(),
                                systemBufferInfo = app.systemBufferInfo,
                                onRequestPermission = ::requestShizuku,
                                onUseAdb = {
                                    backend.value = AccessBackend.ADB
                                    appSettings.setAccessBackend(AccessBackend.ADB.preference)
                                    screenName.value = if (startCapture(AccessBackend.ADB)) RootScreen.APPS.name else RootScreen.ADB_HELP.name
                                },
                                onBack = {
                                    if (shizuku.hasPermission()) screenName.value = RootScreen.APPS.name else finish()
                                },
                            )
                            RootScreen.ADB_HELP -> AdbHelpScreen(
                                hasPermission = hasReadLogs(),
                                systemBufferInfo = app.systemBufferInfo,
                                onCheck = {
                                    if (startCapture(AccessBackend.ADB)) screenName.value = RootScreen.APPS.name
                                },
                                onBack = {
                                    backend.value = AccessBackend.SHIZUKU
                                    appSettings.setAccessBackend(AccessBackend.SHIZUKU.preference)
                                    screenName.value = RootScreen.ACCESS.name
                                },
                            )
                        }

                        val tourStep = AppTourState.current
                        if (tourStep != null) {
                            TourStepOverlay(
                                registry = AppTourRegistry,
                                currentStep = tourStep,
                                globalIndex = AppTourState.stepIndex,
                                globalCount = LogScopedTourSteps.steps.size,
                                reducedMotion = reducedMotion,
                                onNext = ::advanceTour,
                                onBack = {
                                    if (AppTourState.stepIndex > 0) {
                                        AppTourState.stepIndex--
                                        syncTourScreen()
                                    }
                                },
                                onSkip = ::endTour,
                                onTargetAction = { key ->
                                    when (key) {
                                        "firstApp" -> {
                                            val first = installedApps.value.firstOrNull { !it.isSystemApp }
                                                ?: installedApps.value.firstOrNull()
                                            if (first != null) {
                                                selectedPackageName.value = first.packageName
                                                (application as LogScopedApp).liveLogs.observe(first.packageName)
                                            } else {
                                                selectedPackageName.value = LiveLogRepository.GLOBAL_KEY
                                            }
                                            screenName.value = RootScreen.FEED.name
                                            advanceTour()
                                        }
                                        "backBtn" -> {
                                            screenName.value = RootScreen.APPS.name
                                            advanceTour()
                                        }
                                        "settingsGear" -> {
                                            endTour()
                                            screenName.value = RootScreen.SETTINGS.name
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(STATE_SCREEN, screenName.value)
        outState.putString(STATE_PKG, selectedPackageName.value)
        outState.putString(STATE_INCIDENT_SIG, selectedIncidentSig.value)
        outState.putString(STATE_BACKEND, backend.value.preference)
        outState.putBoolean(STATE_REVIEW, onboardingReviewMode.value)
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        refreshInstalledApps()
        if (currentScreen() == RootScreen.ACCESS && shizuku.isAvailable() && shizuku.hasPermission()) {
            if (startCapture(AccessBackend.SHIZUKU)) screenName.value = RootScreen.APPS.name
        } else if (currentScreen() == RootScreen.ADB_HELP && hasReadLogs()) {
            if (startCapture(AccessBackend.ADB)) screenName.value = RootScreen.APPS.name
        } else if (appSettings.hasSeenOnboarding() && hasBackendPermission(backend.value)) {
            ensureServiceRunning()
        }
    }

    override fun onStop() {
        super.onStop()
        val app = application as LogScopedApp
        if (backgroundMode.value == AppSettingsStore.BG_WHILE_OPEN &&
            app.recordingController.activeRecordings().isEmpty()
        ) {
            runCatching {
                startService(Intent(this, LogCaptureService::class.java).setAction(LogCaptureService.ACTION_STOP))
            }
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

    private fun advanceTour() {
        if (AppTourState.stepIndex >= LogScopedTourSteps.steps.lastIndex) {
            endTour()
            return
        }
        AppTourState.stepIndex++
        syncTourScreen()
    }

    private fun syncTourScreen() {
        val target = AppTourState.current?.screen ?: return
        screenName.value = if (target == LogScopedTourSteps.SCREEN_FEED) RootScreen.FEED.name else RootScreen.APPS.name
    }

    private fun endTour() {
        AppTourState.end()
        appSettings.setHasSeenTour(true)
    }

    private fun currentScreen(): RootScreen =
        RootScreen.entries.firstOrNull { it.name == screenName.value } ?: RootScreen.APPS

    private fun refreshInstalledApps() {
        Thread {
            val fresh = runCatching { PackageManagerAppSource(packageManager).listInstalled() }.getOrNull() ?: return@Thread
            (application as LogScopedApp).registry.replaceAll(fresh)
            runOnUiThread { installedApps.value = fresh }
        }.start()
    }

    private fun handleIncidentLink(intent: Intent?) {
        // Only the explicit incident action may carry the signature extra, so a
        // crafted launch intent cannot jump the UI to an arbitrary incident.
        if (intent?.action != ACTION_OPEN_INCIDENT) return
        val signature = intent.getStringExtra(EXTRA_INCIDENT_SIGNATURE) ?: return
        Thread {
            val group = (application as LogScopedApp).incidentStorage.getGroup(signature)
            runOnUiThread { group?.let(::openIncident) }
        }.start()
    }

    private fun openIncident(group: IncidentGroup) {
        selectedIncident.value = group
        selectedIncidentSig.value = group.signature
        screenName.value = RootScreen.INCIDENT_DETAIL.name
    }

    private fun deleteAllHistory() {
        Thread { (application as LogScopedApp).incidentStorage.deleteAll() }.start()
    }

    private fun deleteAllSaved() {
        runRecordingOperation { (application as LogScopedApp).recordingController.deleteAll() }
    }

    private fun deleteSelectedIncident() {
        val group = selectedIncident.value ?: return
        Thread {
            (application as LogScopedApp).incidentStorage.deleteGroup(group.signature)
            runOnUiThread {
                selectedIncident.value = null
                selectedIncidentSig.value = null
                screenName.value = RootScreen.INCIDENTS.name
            }
        }.start()
    }

    private fun saveLogsSnapshot(targetKey: String, entries: List<AttributedLogEntry>, filter: LogFilter) {
        Thread {
            val result = runCatching {
                (application as LogScopedApp).recordingController.saveSnapshot(
                    packageName = targetKey,
                    entries = entries.map(AttributedLogEntry::entry),
                    filter = filter,
                )
            }
            runOnUiThread {
                result.onSuccess { info ->
                    Toast.makeText(this, "Saved ${info.lineCount} lines to Saved", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(this, err.message ?: "Failed to save logs", Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }

    private fun startRecording(targetKey: String, filter: LogFilter, seeded: List<AttributedLogEntry>) {
        runRecordingOperation {
            (application as LogScopedApp).recordingController.start(
                packageName = targetKey,
                filter = filter,
                initialEntries = seeded.map(AttributedLogEntry::entry),
            )
        }
    }

    private fun stopRecording(targetKey: String) {
        runRecordingOperation { (application as LogScopedApp).recordingController.stop(targetKey) }
    }

    private fun deleteRecording(id: String) {
        runRecordingOperation { (application as LogScopedApp).recordingController.deleteRecording(id) }
    }

    private fun runRecordingOperation(operation: () -> Unit) {
        Thread {
            val failure = runCatching(operation).exceptionOrNull() ?: return@Thread
            runOnUiThread {
                Toast.makeText(this, failure.message ?: "File operation failed", Toast.LENGTH_SHORT).show()
            }
        }.start()
    }

    private fun updateIncludeDeviceInfo(value: Boolean) {
        appSettings.setIncludeDeviceInfo(value)
        includeDeviceInfo.value = value
    }

    private fun updateSeedHex(value: String) {
        appSettings.setSeedHex(value)
        val normalized = appSettings.seedHex()
        seedHex.value = normalized
        LogScopedColors.applySeed(normalized, themeMode.value)
    }

    private fun updateThemeMode(value: String) {
        appSettings.setThemeMode(value)
        themeMode.value = appSettings.themeMode()
        LogScopedColors.applySeed(seedHex.value, themeMode.value)
    }

    private fun updateBackgroundMode(value: String) {
        appSettings.setBackgroundMode(value)
        backgroundMode.value = appSettings.backgroundMode()
        if (value == AppSettingsStore.BG_ALWAYS_ON && hasBackendPermission(backend.value)) {
            startCapture(backend.value)
        }
    }

    private fun updatePauseOnLowBattery(value: Boolean) {
        appSettings.setPauseOnLowBattery(value)
        pauseOnLowBattery.value = value
    }

    private fun updateBufferSize(value: Int) {
        appSettings.setBufferSize(value)
        bufferSize.intValue = appSettings.bufferSize()
        (application as LogScopedApp).liveLogs.setMaxLinesPerApp(bufferSize.intValue)
    }

    private fun updateMaxRecordingMiB(value: Int) {
        appSettings.setMaxRecordingMiB(value)
        maxRecordingMiB.intValue = appSettings.maxRecordingMiB()
        (application as LogScopedApp).recordingController.setMaxBytes(maxRecordingMiB.intValue.toLong() * 1024L * 1024L)
    }

    private fun updateCrashNotifications(value: Boolean) {
        appSettings.setCrashNotifications(value)
        crashNotifications.value = value
    }

    private fun beginExportRecording(recording: RecordingInfo, zip: Boolean) {
        pendingRecording = recording
        pendingIncident = null
        pendingZip = zip
        val safeName = recording.packageName.replace("*", "all")
        if (zip) exportZipLauncher.launch("LogScoped-$safeName-${recording.id}.zip")
        else exportPlainLauncher.launch("LogScoped-$safeName-${recording.id}.log")
    }

    private var viewerRecording: RecordingInfo? = null

    private fun renameRecording(recording: RecordingInfo, newName: String) {
        Thread {
            val result = runCatching {
                (application as LogScopedApp).recordingController.renameRecording(recording.id, newName)
            }
            runOnUiThread {
                val message = result.fold(
                    onSuccess = { "Renamed" },
                    onFailure = { error -> error.message ?: "Rename failed" },
                )
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
            }
        }.start()
    }

    private fun updateSavedSortOrder(order: SavedSortOrder) {
        appSettings.setSavedSortOrder(order.preference)
        savedSortOrder.value = order
    }

    private fun updateLogcatBuffers(next: Set<String>) {
        appSettings.setLogcatBuffers(next)
        logcatBuffers.value = appSettings.logcatBuffers()
        val app = application as LogScopedApp
        if (app.captureState == CaptureState.RUNNING || app.captureState == CaptureState.STARTING) {
            // Restart capture cleanly so the new buffer whitelist applies.
            startService(Intent(this, LogCaptureService::class.java).setAction(LogCaptureService.ACTION_STOP))
            startForegroundService(
                Intent(this, LogCaptureService::class.java)
                    .setAction(LogCaptureService.ACTION_START)
                    .putExtra(LogCaptureService.EXTRA_BACKEND, appSettings.accessBackend()),
            )
        }
    }

    private fun beginExportIncident(group: IncidentGroup, zip: Boolean) {
        pendingRecording = null
        pendingIncident = group
        pendingZip = zip
        exportZipLauncher.launch("LogScoped-incident-${group.type}-${System.currentTimeMillis()}.zip")
    }

    private fun enqueueExport(uri: Uri) {
        ExportWorker.enqueue(
            context = this,
            uri = uri,
            recordingId = pendingRecording?.id,
            incidentSignature = pendingIncident?.signature,
            includeDeviceInfo = includeDeviceInfo.value,
            redactSecrets = redactSecrets.value,
            format = if (pendingZip) "zip" else "plain",
        )
        Toast.makeText(this, "Export queued", Toast.LENGTH_SHORT).show()
    }

    private fun writeFilesToUri(uri: Uri, files: List<File>, emptyMessage: String) {
        Thread {
            val result = runCatching {
                contentResolver.openOutputStream(uri)?.bufferedWriter().use { writer ->
                    requireNotNull(writer) { "Destination unavailable" }
                    if (files.isEmpty()) {
                        writer.write(emptyMessage + "\n")
                    } else {
                        files.forEach { file ->
                            writer.write("=== ${file.name} ===\n")
                            writer.write(file.readText())
                            writer.write("\n\n")
                        }
                    }
                    writer.flush()
                }
            }
            runOnUiThread {
                Toast.makeText(this, if (result.isSuccess) "Export complete" else "Export failed", Toast.LENGTH_SHORT).show()
            }
        }.start()
    }

    private fun openApp(app: AppIdentity) {
        if (!startCapture(backend.value)) return
        (application as LogScopedApp).liveLogs.observe(app.packageName)
        selectedPackageName.value = app.packageName
        screenName.value = RootScreen.FEED.name
    }

    private fun openLiveLogs() {
        if (!startCapture(backend.value)) return
        selectedPackageName.value = LiveLogRepository.GLOBAL_KEY
        screenName.value = RootScreen.FEED.name
    }

    private fun requestShizuku() {
        when {
            !shizuku.isAvailable() -> {
                val launch = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                if (launch != null) startActivity(launch)
            }
            !shizuku.hasPermission() -> Shizuku.requestPermission(SHIZUKU_PERMISSION)
            else -> if (startCapture(AccessBackend.SHIZUKU) && currentScreen() != RootScreen.ONBOARDING) {
                screenName.value = RootScreen.APPS.name
            }
        }
    }

    private fun hasBackendPermission(selectedBackend: AccessBackend): Boolean = when (selectedBackend) {
        AccessBackend.SHIZUKU -> shizuku.isAvailable() && shizuku.hasPermission()
        AccessBackend.ADB -> hasReadLogs()
    }

    private fun ensureServiceRunning() {
        val intent = Intent(this, LogCaptureService::class.java)
            .setAction(LogCaptureService.ACTION_START)
            .putExtra(LogCaptureService.EXTRA_BACKEND, backend.value.preference)
        runCatching { startForegroundService(intent) }
    }

    private fun startCapture(selectedBackend: AccessBackend): Boolean {
        if (!hasBackendPermission(selectedBackend)) {
            if (currentScreen() != RootScreen.ONBOARDING) {
                screenName.value = if (selectedBackend == AccessBackend.ADB) RootScreen.ADB_HELP.name else RootScreen.ACCESS.name
            }
            return false
        }
        backend.value = selectedBackend
        ensureServiceRunning()
        if (Build.VERSION.SDK_INT >= 33 &&
            currentScreen() != RootScreen.ONBOARDING &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), NOTIFICATION_PERMISSION)
        }
        return true
    }

    private fun stamp(): String = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())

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
        private const val STATE_SCREEN = "state_screen"
        private const val STATE_PKG = "state_pkg"
        private const val STATE_INCIDENT_SIG = "state_incident_sig"
        private const val STATE_BACKEND = "state_backend"
        private const val STATE_REVIEW = "state_review"
        const val EXTRA_INCIDENT_SIGNATURE = "andromedvn.logscoped.extra.INCIDENT_SIGNATURE"
        const val ACTION_OPEN_INCIDENT = "andromedvn.logscoped.action.OPEN_INCIDENT"
    }
}
