package andromedvn.logscoped.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AccessErrorScreen(
    shizukuAvailable: Boolean,
    permissionGranted: Boolean,
    systemBufferInfo: String,
    onRequestPermission: () -> Unit,
    onUseAdb: () -> Unit,
    onBack: () -> Unit,
) {
    val tone = if (permissionGranted) LogScopedColors.Success else LogScopedColors.Danger
    Column(
        Modifier
            .fillMaxSize()
            .background(LogScopedColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(DvnDimens.Gutter),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BackIconButton(onBack, "Back")
        Text("ACCESS", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp), color = LogScopedColors.Accent)
        Text("Capture access", style = MaterialTheme.typography.headlineMedium)
        AccessHero(
            icon = if (permissionGranted) Icons.Outlined.Shield else Icons.Outlined.Lock,
            pill = if (permissionGranted) "Shizuku active" else "Access needed",
            title = when {
                permissionGranted -> "Capture is active"
                shizukuAvailable -> "Log Scoped needs log access"
                else -> "Shizuku isn't running"
            },
            body = when {
                permissionGranted -> "Reading per-app logs through Shizuku. Switching apps keeps recent lines in memory."
                shizukuAvailable -> "Shizuku is running, not authorized yet. Grant access in Shizuku to read per-app logs."
                else -> "Start Shizuku, then reconnect, or use the ADB grant below."
            },
            tone = tone,
            pulse = permissionGranted,
        )
        LedgerCard(listOf(
            "Shizuku service" to if (shizukuAvailable) "Running" else "Not running",
            "Shizuku permission" to if (permissionGranted) "Granted" else "Needed",
            "System log buffer" to systemBufferInfo,
            "Saved data" to "On this phone",
            "Network uploads" to "None",
        ))
        if (!permissionGranted) {
            WarmButton(
                text = if (shizukuAvailable) "Grant in Shizuku" else "Open Shizuku",
                onClick = onRequestPermission,
                critical = true,
                leadingIcon = Icons.Outlined.Shield,
            )
            WarmOutlinedButton(
                text = "Use ADB grant instead",
                onClick = onUseAdb,
                leadingIcon = Icons.Outlined.Terminal,
            )
        } else {
            WarmButton("Return to Apps", onBack, leadingIcon = Icons.Outlined.Shield)
        }
    }
}

@Composable
fun AdbHelpScreen(
    hasPermission: Boolean,
    systemBufferInfo: String,
    onCheck: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val command = "adb shell pm grant andromedvn.logscoped android.permission.READ_LOGS"
    Column(
        Modifier
            .fillMaxSize()
            .background(LogScopedColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(DvnDimens.Gutter),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BackIconButton(onBack, "Back to Shizuku setup")
        Text("FALLBACK", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp), color = LogScopedColors.Accent)
        Text("ADB Grant", style = MaterialTheme.typography.headlineMedium)
        AccessHero(
            icon = Icons.Outlined.Terminal,
            pill = if (hasPermission) "READ_LOGS granted" else "Session limited",
            title = "ADB fallback",
            body = "Not equivalent to Shizuku. Android 13+ may pause capture when approval expires.",
            tone = if (hasPermission) LogScopedColors.Success else LogScopedColors.Warning,
            pulse = hasPermission,
        )
        SectionLabel("Command")
        EvidenceCard(command)
        LedgerCard(listOf(
            "Method" to "ADB",
            "READ_LOGS" to if (hasPermission) "Granted" else "Not granted",
            "System log buffer" to systemBufferInfo,
            "Network uploads" to "None",
        ))
        WarmButton(
            text = "Verify & start",
            onClick = onCheck,
            critical = true,
            leadingIcon = Icons.Outlined.Shield,
        )
        WarmOutlinedButton(
            text = "Copy ADB command",
            onClick = {
                val cm = context.getSystemService(ClipboardManager::class.java)
                cm?.setPrimaryClip(ClipData.newPlainText("ADB command", command))
                Toast.makeText(context, "Copied command", Toast.LENGTH_SHORT).show()
            },
            leadingIcon = Icons.Outlined.ContentCopy,
        )
    }
}

@Composable
private fun AccessHero(
    icon: ImageVector,
    pill: String,
    title: String,
    body: String,
    tone: Color,
    pulse: Boolean,
) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(tone.copy(alpha = 0.12f))
                .border(2.dp, tone, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(30.dp), tint = tone)
        }
        StatusPill(pill, tone, pulseDot = pulse)
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = LogScopedColors.Muted, textAlign = TextAlign.Center)
    }
}
