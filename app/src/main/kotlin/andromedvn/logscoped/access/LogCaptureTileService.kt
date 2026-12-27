package andromedvn.logscoped.access

import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import andromedvn.logscoped.LogScopedApp

/**
 * Quick Settings tile showing live capture state and toggling it.
 * States: Active, Paused, Off, Access needed. Tapping pauses/resumes,
 * starts capture, or opens the app when access is missing.
 */
class LogCaptureTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        render()
    }

    override fun onClick() {
        super.onClick()
        val app = application as LogScopedApp
        if (!accessAvailable(app)) {
            val launch = Intent(this, andromedvn.logscoped.MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            // API 34+ variant takes a PendingIntent; older releases take the Intent.
            if (android.os.Build.VERSION.SDK_INT >= 34) {
                val pending = android.app.PendingIntent.getActivity(
                    this,
                    0,
                    launch,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
                )
                startActivityAndCollapse(pending)
            } else {
                @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
                startActivityAndCollapse(launch)
            }
            return
        }
        when {
            app.capturePaused || app.pausedForLowBattery ->
                startService(Intent(this, LogCaptureService::class.java).setAction(LogCaptureService.ACTION_RESUME))
            app.captureState == CaptureState.RUNNING || app.captureState == CaptureState.STARTING ->
                startService(Intent(this, LogCaptureService::class.java).setAction(LogCaptureService.ACTION_PAUSE))
            else ->
                startForegroundService(
                    Intent(this, LogCaptureService::class.java)
                        .setAction(LogCaptureService.ACTION_START)
                        .putExtra(LogCaptureService.EXTRA_BACKEND, app.settings.accessBackend()),
                )
        }
        render()
    }

    private fun accessAvailable(app: LogScopedApp): Boolean = when (AccessBackend.fromPreference(app.settings.accessBackend())) {
        AccessBackend.ADB -> hasReadLogs()
        AccessBackend.SHIZUKU -> true
    }

    private fun render() {
        val tile = qsTile ?: return
        val app = application as? LogScopedApp ?: return
        val subtitle = when {
            !accessAvailable(app) -> "Access needed"
            app.pausedForLowBattery -> "Low battery"
            app.capturePaused -> "Paused"
            app.captureState == CaptureState.RUNNING || app.captureState == CaptureState.STARTING -> "Active"
            else -> "Off"
        }
        tile.state = when {
            app.captureState == CaptureState.RUNNING || app.captureState == CaptureState.STARTING -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        // Tile.setSubtitle exists only from API 29; older releases show state alone.
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            tile.subtitle = subtitle
        }
        tile.updateTile()
    }
}
