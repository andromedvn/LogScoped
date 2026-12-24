package andromedvn.logscoped.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import andromedvn.logscoped.LogScopedApp
import andromedvn.logscoped.apps.PackageManagerAppSource
import andromedvn.logscoped.logs.LogEntry
import andromedvn.logscoped.logs.LogLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun DebugIncidentButton() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    WarmOutlinedButton("Create debug UI incident", {
        scope.launch(Dispatchers.IO) {
            val app = context.applicationContext as LogScopedApp
            val apps = PackageManagerAppSource(context.packageManager).listInstalled()
            val identity = apps.firstOrNull { it.packageName.startsWith("andromedvn.heuristic.activity.tracker") }
                ?: apps.firstOrNull { it.packageName != context.packageName }
                ?: return@launch
            val base = System.currentTimeMillis() / 1_000
            repeat(2) { occurrence ->
                val pid = 4_242 + occurrence
                val time = base + occurrence
                val messages = listOf(
                    "FATAL EXCEPTION: main",
                    "Process: ${identity.packageName}, PID: $pid",
                    "java.lang.IllegalStateException: debug-only LogScoped UI incident",
                    "at andromedvn.logscoped.debug.DebugIncident.seed(DebugIncident.kt:1)",
                )
                messages.forEach { message ->
                    app.incidentDetector.accept(LogEntry(
                        time, 0, identity.uid, identity.uid.toString(), pid, pid,
                        LogLevel.ERROR, "AndroidRuntime", message, message,
                    ))
                }
                app.incidentDetector.flush()
            }
        }
    })
    Text(
        "DEBUG ONLY · synthetic detector input; no app was crashed",
        color = LogScopedColors.Warning,
    )
}
