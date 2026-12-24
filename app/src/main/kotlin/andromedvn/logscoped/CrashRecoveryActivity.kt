package andromedvn.logscoped

import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import andromedvn.logscoped.ui.AppSettingsStore
import andromedvn.logscoped.ui.DvnOutlinedDialog
import andromedvn.logscoped.ui.WarmButton
import andromedvn.logscoped.ui.WarmOutlinedButton
import andromedvn.logscoped.ui.generateMonochromaticHexPalette
import andromedvn.logscoped.utils.LogScopedLogger
import java.io.File
import kotlin.system.exitProcess

/** Isolated dark-red crash recovery screen (:crash_interceptor process). */
class CrashRecoveryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val redPalette = generateMonochromaticHexPalette(0xFFD32F2FL)
        val bg = Color(redPalette.background)
        val primary = Color(redPalette.primary)
        val onSurface = Color(redPalette.onSurface)
        val onSurfaceVariant = Color(redPalette.onSurfaceVariant)

        window.setBackgroundDrawable(ColorDrawable(redPalette.background.toInt()))
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val fileName = intent.getStringExtra(EXTRA_LOG_FILE).orEmpty()

        setContent {
            var confirmClear by remember { mutableStateOf(false) }
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = primary,
                    background = bg,
                    surface = bg,
                    onBackground = onSurface,
                    onSurface = onSurface,
                    onSurfaceVariant = onSurfaceVariant,
                    error = primary,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(bg)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .clip(RoundedCornerShape(32.dp))
                            .background(primary.copy(alpha = 0.15f))
                            .border(2.dp, primary, RoundedCornerShape(32.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Warning, contentDescription = "Critical Error", tint = primary, modifier = Modifier.size(48.dp))
                    }
                    Spacer(Modifier.height(28.dp))
                    Text("Log Scoped Fault", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = onSurface, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Log Scoped ran into an unexpected error and stopped to protect your saved data.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(40.dp))
                    if (fileName.isNotEmpty()) {
                        WarmButton(
                            text = "Share crash log",
                            onClick = { shareLog(fileName) },
                            critical = true,
                            leadingIcon = Icons.Outlined.Share,
                            tone = primary,
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    WarmOutlinedButton(
                        text = "Restart Log Scoped",
                        onClick = ::restartApp,
                        leadingIcon = Icons.Outlined.RestartAlt,
                        tone = onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = { confirmClear = true }) {
                        Text("Clear all app data", color = primary, fontWeight = FontWeight.SemiBold)
                    }
                }

                if (confirmClear) {
                    DvnOutlinedDialog(
                        onDismissRequest = { confirmClear = false },
                        title = "Clear all app data?",
                        tone = primary,
                    ) {
                        Text(
                            "Deletes saved logs, recordings, incident history, crash logs, and settings from this phone. This cannot be undone.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = onSurfaceVariant,
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { confirmClear = false }) { Text("Cancel", color = onSurfaceVariant) }
                            TextButton(onClick = {
                                confirmClear = false
                                wipeAppData()
                            }) {
                                Text("Clear all", color = primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun shareLog(fileName: String) {
        runCatching {
            val crashDir = File(filesDir, LogScopedLogger.CRASH_LOGS_DIR)
            val target = File(crashDir, fileName)
            val canonicalDir = crashDir.canonicalPath
            val canonicalTarget = target.canonicalPath
            if (!canonicalTarget.startsWith(canonicalDir + File.separator) || !target.exists()) {
                Toast.makeText(this, "Crash log file missing.", Toast.LENGTH_SHORT).show()
                return
            }
            val uri = FileProvider.getUriForFile(this, "${packageName}.provider", target)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(shareIntent, "Share crash log"))
        }.onFailure {
            Toast.makeText(this, "Could not share crash log.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun wipeAppData() {
        runCatching {
            val db = getDatabasePath("incidents.db")
            db.delete()
            File(db.path + "-wal").delete()
            File(db.path + "-shm").delete()
            File(filesDir, "occurrences").deleteRecursively()
            File(filesDir, "recordings").deleteRecursively()
            File(filesDir, LogScopedLogger.CRASH_LOGS_DIR).deleteRecursively()
            File(filesDir, LogScopedLogger.DIAGNOSTICS_DIR).deleteRecursively()
            File(filesDir, "installed-packages-v1.tsv").delete()
            File(applicationInfo.dataDir, "shared_prefs/${AppSettingsStore.PREFERENCES_NAME}.xml").delete()
            Toast.makeText(this, "App data cleared.", Toast.LENGTH_SHORT).show()
            restartApp()
        }.onFailure {
            Toast.makeText(this, "Failed to clear app data.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun restartApp() {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) {
            startActivity(Intent.makeRestartActivityTask(launch.component))
        }
        exitProcess(0)
    }

    companion object {
        const val EXTRA_LOG_FILE = "LOG_FILE"
    }
}
