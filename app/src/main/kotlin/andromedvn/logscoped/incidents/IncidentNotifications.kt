package andromedvn.logscoped.incidents

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import andromedvn.logscoped.MainActivity
import andromedvn.logscoped.R
import java.security.MessageDigest

data class IncidentNotificationContent(val id: Int, val title: String, val text: String)

object IncidentNotificationPolicy {
    fun forGroup(group: IncidentGroup): IncidentNotificationContent {
        val packages = group.packages.sorted()
        val suffix = if (packages.size > 1) " +${packages.size - 1}" else ""
        val occurrences = if (group.occurrenceCount == 1) "1 occurrence" else "${group.occurrenceCount} occurrences"
        return IncidentNotificationContent(
            id = stableId(group.signature),
            title = "Incident in ${packages.firstOrNull().orEmpty()}$suffix",
            text = "${group.title} · $occurrences",
        )
    }

    private fun stableId(signature: String): Int {
        val bytes = MessageDigest.getInstance("SHA-256").digest(signature.toByteArray(Charsets.UTF_8))
        val value = ((bytes[0].toInt() and 0x7f) shl 24) or
            ((bytes[1].toInt() and 0xff) shl 16) or
            ((bytes[2].toInt() and 0xff) shl 8) or
            (bytes[3].toInt() and 0xff)
        return if (value == 0) 1 else value
    }
}

class IncidentNotificationDispatcher(
    context: Context,
    private val isEnabled: () -> Boolean = { true },
) {
    private val application = context.applicationContext
    private val manager = application.getSystemService(NotificationManager::class.java)

    init {
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Incident history", NotificationManager.IMPORTANCE_DEFAULT).apply {
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            },
        )
    }

    fun notify(group: IncidentGroup) {
        if (!isEnabled()) return
        if (Build.VERSION.SDK_INT >= 33 &&
            application.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val content = IncidentNotificationPolicy.forGroup(group)
        val intent = Intent(application, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_INCIDENT
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_INCIDENT_SIGNATURE, group.signature)
        }
        val pending = PendingIntent.getActivity(
            application,
            content.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(application, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_logscoped_notification)
            .setContentTitle(content.title)
            .setContentText(content.text)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setCategory(Notification.CATEGORY_ERROR)
            .build()
        manager.notify(content.id, notification)
    }

    private companion object {
        const val CHANNEL_ID = "incidents"
    }
}
