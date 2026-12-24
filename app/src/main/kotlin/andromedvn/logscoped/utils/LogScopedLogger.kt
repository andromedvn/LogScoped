package andromedvn.logscoped.utils

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import andromedvn.logscoped.BuildConfig
import andromedvn.logscoped.CrashRecoveryActivity
import java.io.File
import java.io.PrintWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

object LogScopedLogger {
    private const val MAX_BREADCRUMBS = 50
    const val DIAGNOSTICS_DIR = "diagnostics"
    const val DIAGNOSTIC_EVENTS_FILE = "diagnostic_events.txt"
    const val CRASH_LOGS_DIR = "crash_logs"
    private const val MAX_LOG_FILE_BYTES = 1024L * 1024L

    private val breadcrumbs = ArrayDeque<String>(MAX_BREADCRUMBS)
    private var defaultHandler: Thread.UncaughtExceptionHandler? = null
    private var isCrashHandling = false
    private var appContext: Context? = null
    var verboseEnabled: () -> Boolean = { false }

    fun log(message: String) {
        if (BuildConfig.DEBUG) Log.d("LOGSCOPED", message)
        if (isCrashHandling) return
        synchronized(breadcrumbs) {
            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
            if (breadcrumbs.size >= MAX_BREADCRUMBS) breadcrumbs.removeFirst()
            breadcrumbs.addLast("[$timestamp] $message")
        }
        if (verboseEnabled()) appendDiagnostic("INFO", message, null)
    }

    fun logError(tag: String, message: String, error: Throwable? = null) {
        if (BuildConfig.DEBUG) Log.e("LOGSCOPED_ERR", "$tag: $message", error)
        synchronized(breadcrumbs) {
            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
            if (breadcrumbs.size >= MAX_BREADCRUMBS) breadcrumbs.removeFirst()
            breadcrumbs.addLast("[$timestamp] ERROR [$tag]: $message")
        }
        appendDiagnostic(tag, message, error)
    }

    private fun appendDiagnostic(tag: String, message: String, error: Throwable?) {
        val ctx = appContext ?: return
        runCatching {
            val dir = File(ctx.filesDir, DIAGNOSTICS_DIR)
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, DIAGNOSTIC_EVENTS_FILE)
            if (file.exists() && file.length() > MAX_LOG_FILE_BYTES) file.delete()
            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
            file.appendText("[$timestamp] [$tag] $message\n")
            error?.let { file.appendText("${it.stackTraceToString()}\n") }
        }
    }

    fun install(context: Context) {
        if (defaultHandler != null) return
        appContext = context.applicationContext
        defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            if (isCrashHandling) return@setDefaultUncaughtExceptionHandler
            isCrashHandling = true
            try {
                val fileName = saveCrashLog(appContext ?: context, thread, throwable)
                val intent = Intent(appContext ?: context, CrashRecoveryActivity::class.java).apply {
                    putExtra(CrashRecoveryActivity.EXTRA_LOG_FILE, fileName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                (appContext ?: context).startActivity(intent)
            } catch (_: Exception) {
                defaultHandler?.uncaughtException(thread, throwable)
            } finally {
                exitProcess(1)
            }
        }
        log("Crash handler ready")
    }

    private fun saveCrashLog(context: Context, thread: Thread, throwable: Throwable): String {
        val dir = File(context.filesDir, CRASH_LOGS_DIR)
        if (!dir.exists()) dir.mkdirs()
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "crash_$timestamp.txt"
        val file = File(dir, fileName)
        PrintWriter(file).use { writer ->
            writer.println("--- LOG SCOPED FATAL EXCEPTION LOG ---")
            writer.println("App: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            writer.println("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            writer.println("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            writer.println("Thread: ${thread.name}")
            writer.println("Time: $timestamp")
            writer.println("\n--- BREADCRUMBS (Last $MAX_BREADCRUMBS) ---")
            synchronized(breadcrumbs) { breadcrumbs.forEach(writer::println) }
            writer.println("\n--- STACKTRACE ---")
            throwable.printStackTrace(writer)
        }
        return fileName
    }

    fun getCrashLogs(context: Context): List<File> {
        val dir = File(context.filesDir, CRASH_LOGS_DIR)
        return dir.listFiles()?.sortedByDescending(File::lastModified).orEmpty()
    }

    fun getDiagnosticLogs(context: Context): List<File> {
        val file = File(File(context.filesDir, DIAGNOSTICS_DIR), DIAGNOSTIC_EVENTS_FILE)
        return if (file.exists()) listOf(file) else emptyList()
    }

    fun clearLogs(context: Context) {
        File(context.filesDir, CRASH_LOGS_DIR).listFiles()?.forEach { it.delete() }
        File(context.filesDir, DIAGNOSTICS_DIR).listFiles()?.forEach { it.delete() }
        log("Diagnostic logs cleared")
    }
}
