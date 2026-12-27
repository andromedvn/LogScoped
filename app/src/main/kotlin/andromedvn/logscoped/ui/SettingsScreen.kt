package andromedvn.logscoped.ui

import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import andromedvn.logscoped.BuildConfig
import andromedvn.logscoped.logs.LogcatBuffer
import andromedvn.logscoped.access.AccessBackend
import andromedvn.logscoped.utils.SPONSOR_URL
import andromedvn.logscoped.utils.openExternalWebLink

@Composable
fun SettingsScreen(
    backend: AccessBackend,
    systemBufferInfo: String,
    seedHex: String,
    themeMode: String,
    backgroundMode: String,
    pauseOnLowBattery: Boolean,
    bufferSize: Int,
    maxRecordingMiB: Int,
    crashNotifications: Boolean,
    autoStopOnCrash: Boolean,
    onAutoStopOnCrashChange: (Boolean) -> Unit,
    logcatBuffers: Set<String>,
    onLogcatBuffersChange: (Set<String>) -> Unit,
    savedSortOrder: SavedSortOrder,
    onSavedSortOrderChange: (SavedSortOrder) -> Unit,
    includeDeviceInfo: Boolean,
    storageUsedBytes: Long,
    savedBytes: Long,
    savedCount: Int,
    incidentBytes: Long,
    incidentCount: Int,
    storageProgress: Float,
    onSeedHexChange: (String) -> Unit,
    onThemeModeChange: (String) -> Unit,
    onBackgroundModeChange: (String) -> Unit,
    onPauseOnLowBatteryChange: (Boolean) -> Unit,
    onBufferSizeChange: (Int) -> Unit,
    onMaxRecordingMiBChange: (Int) -> Unit,
    onCrashNotificationsChange: (Boolean) -> Unit,
    onIncludeDeviceInfoChange: (Boolean) -> Unit,
    onDeleteAllSaved: () -> Unit,
    onDeleteAllIncidents: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onReplayTour: () -> Unit,
    onAccess: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var hexInput by remember(seedHex) { mutableStateOf(seedHex) }
    var confirmDeleteSaved by remember { mutableStateOf(false) }
    var confirmDeleteIncidents by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    val hexError = hexInput.isNotBlank() && parseHexColor(hexInput) == null
    val accessLabel = if (backend == AccessBackend.SHIZUKU) "Shizuku" else "ADB"
    val accessTone = if (backend == AccessBackend.SHIZUKU) LogScopedColors.Success else LogScopedColors.Warning

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LogScopedColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(DvnDimens.Gutter),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BackIconButton(onBack, "Back to Apps")
        Text("APP CONFIGURATION", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp), color = LogScopedColors.Accent)
        Text("Settings", style = MaterialTheme.typography.headlineMedium)

        SettingsGroup("Appearance") {
            SettingsTray {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .clip(RoundedCornerShape(DvnDimens.RadiusCard))
                        .background(LogScopedColors.Accent.copy(alpha = 0.05f))
                        .border(1.dp, LogScopedColors.Border, RoundedCornerShape(DvnDimens.RadiusCard))
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(accessLabel, accessTone)
                    Box(Modifier.width(96.dp)) { DvnHollowTube(0.64f) }
                    Text(seedHex, style = MaterialTheme.typography.labelSmall, color = LogScopedColors.Accent)
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    ThemeOptionCard(
                        title = "Dynamic Material",
                        subtitle = "Extracts colors from system wallpaper.",
                        selected = themeMode == AppSettingsStore.MODE_DYNAMIC,
                        onClick = { onThemeModeChange(AppSettingsStore.MODE_DYNAMIC) },
                    )
                }
                ThemeOptionCard(
                    title = "Custom Material",
                    subtitle = "Pick any accent hex code.",
                    selected = themeMode != AppSettingsStore.MODE_DYNAMIC,
                    onClick = { onThemeModeChange(AppSettingsStore.MODE_STATIC) },
                )

                if (themeMode != AppSettingsStore.MODE_DYNAMIC) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(DvnDimens.RadiusCard))
                            .border(1.dp, LogScopedColors.Border, RoundedCornerShape(DvnDimens.RadiusCard))
                            .padding(DvnDimens.CardPad),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("CUSTOM HEX CODE", style = MaterialTheme.typography.labelSmall, color = LogScopedColors.Accent)
                        OutlinedTextField(
                            value = hexInput,
                            onValueChange = { raw ->
                                val normalized = if (raw.startsWith("#")) raw else "#${raw.replace("#", "")}"
                                if (normalized.length <= 7) {
                                    hexInput = normalized.uppercase()
                                    if (parseHexColor(hexInput) != null) onSeedHexChange(hexInput)
                                }
                            },
                            isError = hexError,
                            singleLine = true,
                            supportingText = {
                                if (hexError) Text("Use 6 hex digits (for example #FF8000).", color = LogScopedColors.Danger)
                            },
                            shape = RoundedCornerShape(DvnDimens.RadiusCard),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = LogScopedColors.Accent,
                                unfocusedBorderColor = LogScopedColors.Border,
                                errorBorderColor = LogScopedColors.Danger,
                                focusedTextColor = LogScopedColors.Text,
                                unfocusedTextColor = LogScopedColors.Text,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        SettingsGroup("Capture") {
            SelectorCard(
                title = "Background capture",
                subtitle = if (backgroundMode == AppSettingsStore.BG_ALWAYS_ON) {
                    "Keeps a rolling memory buffer and saves crashes and ANRs while closed."
                } else {
                    "Zero background service. Reads Android's log buffer only while open."
                },
                options = listOf(
                    "Always on" to AppSettingsStore.BG_ALWAYS_ON,
                    "While open" to AppSettingsStore.BG_WHILE_OPEN,
                ),
                selected = backgroundMode,
                onSelect = onBackgroundModeChange,
            )
            if (backgroundMode == AppSettingsStore.BG_ALWAYS_ON) {
                SettingsToggleItem(
                    title = "Pause on low battery",
                    subtitle = "Stops background capture below 15% or in Battery Saver.",
                    checked = pauseOnLowBattery,
                    onCheckedChange = onPauseOnLowBatteryChange,
                )
            }
            SelectorCard(
                title = "Buffer size",
                subtitle = "${formatLineCount(bufferSize.toLong())} lines per app in memory.",
                options = AppSettingsStore.BUFFER_SIZE_OPTIONS.map { formatLineCount(it.toLong()) to it },
                selected = bufferSize,
                onSelect = onBufferSizeChange,
            )
            SelectorCard(
                title = "Max recording size",
                subtitle = "Stops and saves as partial at $maxRecordingMiB MiB.",
                options = AppSettingsStore.RECORDING_CAP_OPTIONS_MIB.map { "${it}M" to it },
                selected = maxRecordingMiB,
                onSelect = onMaxRecordingMiBChange,
            )
            SettingsToggleItem(
                title = "Stop recording on crash",
                subtitle = "When a recorded app crashes, recording stops after a 2 second grace so stack frames flush.",
                checked = autoStopOnCrash,
                onCheckedChange = onAutoStopOnCrashChange,
            )
            LogcatBuffersCard(
                selected = logcatBuffers,
                onSelectionChange = onLogcatBuffersChange,
            )
        }

        SettingsGroup("Notifications & exports") {
            SettingsToggleItem(
                title = "Crash & ANR notifications",
                subtitle = "Private lockscreen alerts when a crash is saved.",
                checked = crashNotifications,
                onCheckedChange = onCrashNotificationsChange,
            )
            SettingsToggleItem(
                title = "Include device info in ZIP",
                subtitle = "Adds Android version, device model, and Log Scoped version.",
                checked = includeDeviceInfo,
                onCheckedChange = onIncludeDeviceInfoChange,
            )
        }

        SettingsGroup("Access & storage") {
            SettingsActionItem(
                title = "Log access",
                subtitle = "$accessLabel · system log buffer $systemBufferInfo",
                onClick = onAccess,
            )
            SelectorCard(
                title = "Saved files order",
                subtitle = "How the Saved screen groups and sorts files.",
                options = SavedSortOrder.entries.map { it.label to it },
                selected = savedSortOrder,
                onSelect = onSavedSortOrderChange,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(DvnDimens.RadiusCard))
                    .border(1.dp, LogScopedColors.Border, RoundedCornerShape(DvnDimens.RadiusCard))
                    .padding(DvnDimens.CardPad),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Storage used",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = LogScopedColors.Text,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        formatByteSize(storageUsedBytes),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                        ),
                        color = LogScopedColors.Text,
                        maxLines = 1,
                    )
                }
                DvnHollowTube(progress = storageProgress.coerceIn(0f, 1f))
                Text(
                    "Saved ${formatByteSize(savedBytes)} (${formatLineCount(savedCount.toLong())}) · Incidents ${formatByteSize(incidentBytes)} (${formatLineCount(incidentCount.toLong())})",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, letterSpacing = 0.sp),
                    color = LogScopedColors.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { confirmDeleteSaved = true }) {
                        Text("Delete saved files", style = MaterialTheme.typography.labelSmall, color = LogScopedColors.Danger)
                    }
                    TextButton(onClick = { confirmDeleteIncidents = true }) {
                        Text("Delete incidents", style = MaterialTheme.typography.labelSmall, color = LogScopedColors.Danger)
                    }
                }
            }
        }

        SettingsGroup("Support") {
            SettingsActionItem(
                title = "Support Development",
                subtitle = "Log Scoped is free and has no ads or subscriptions. Support helps cover time spent maintaining and building new apps.",
                onClick = {
                    if (!context.openExternalWebLink(SPONSOR_URL)) {
                        Toast.makeText(context, "No browser available", Toast.LENGTH_SHORT).show()
                    }
                },
            )
        }

        SettingsGroup("About & help") {
            Text(
                "Per-app Android logcat viewer using Shizuku or ADB. Offline, no internet permission.",
                style = MaterialTheme.typography.bodyMedium,
                color = LogScopedColors.Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            )
            SettingsActionItem("How Log Scoped Works", "Shows the onboarding screens again.", onReplayOnboarding)
            SettingsActionItem("Tutorial", "Replay the 9-step tour guide.", onReplayTour)
            SettingsActionItem("Privacy Policy", "Logs stay on this phone until you export them.") { showPrivacy = true }
            SettingsActionItem("Open Source Licenses", "AndroidX, Compose, Room, WorkManager, Shizuku.") { showLicenses = true }
            Text(
                "Log Scoped ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                color = LogScopedColors.Faint,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
            )
        }
    }

    if (confirmDeleteSaved) {
        DvnOutlinedDialog(onDismissRequest = { confirmDeleteSaved = false }, title = "Delete saved files?") {
            Text("Removes every saved log file and recording from this phone.", style = MaterialTheme.typography.bodyMedium, color = LogScopedColors.Muted)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { confirmDeleteSaved = false }) { Text("Cancel", color = LogScopedColors.Muted) }
                TextButton(onClick = { confirmDeleteSaved = false; onDeleteAllSaved() }) {
                    Text("Delete", fontWeight = FontWeight.Bold, color = LogScopedColors.Danger)
                }
            }
        }
    }

    if (confirmDeleteIncidents) {
        DvnOutlinedDialog(onDismissRequest = { confirmDeleteIncidents = false }, title = "Delete all incidents?") {
            Text("Removes every incident group and excerpt from this phone.", style = MaterialTheme.typography.bodyMedium, color = LogScopedColors.Muted)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { confirmDeleteIncidents = false }) { Text("Cancel", color = LogScopedColors.Muted) }
                TextButton(onClick = { confirmDeleteIncidents = false; onDeleteAllIncidents() }) {
                    Text("Delete", fontWeight = FontWeight.Bold, color = LogScopedColors.Danger)
                }
            }
        }
    }

    if (showPrivacy) {
        DvnOutlinedDialog(onDismissRequest = { showPrivacy = false }, title = "Privacy Policy") {
            Text(
                "Log Scoped has no internet permission, no accounts, and no analytics. Logs, crashes, recordings, and settings stay inside private app storage until you export them.",
                style = MaterialTheme.typography.bodyMedium,
                color = LogScopedColors.Muted,
            )
            TextButton(onClick = { showPrivacy = false }, modifier = Modifier.fillMaxWidth()) {
                Text("Close", style = MaterialTheme.typography.labelMedium, color = LogScopedColors.Accent)
            }
        }
    }

    if (showLicenses) {
        DvnOutlinedDialog(onDismissRequest = { showLicenses = false }, title = "Open Source Licenses") {
            Text(
                "Log Scoped is licensed under AGPL-3.0.\n\nBundled libraries:\n· AndroidX Compose, Activity, Room, WorkManager (Apache-2.0)\n· Kotlin stdlib & coroutines (Apache-2.0)\n· Shizuku API & provider 13.1.5 (MIT)",
                style = MaterialTheme.typography.bodyMedium,
                color = LogScopedColors.Muted,
            )
            TextButton(onClick = { showLicenses = false }, modifier = Modifier.fillMaxWidth()) {
                Text("Close", style = MaterialTheme.typography.labelMedium, color = LogScopedColors.Accent)
            }
        }
    }
}

/**
 * B5 pattern: nested multi-select settings live in one collapsible summary card.
 * The header shows the effective selection as a mono accent summary with a bare
 * rotating chevron; the tick rows use HatSquareToggle. Single on/off settings
 * stay DvnPillSwitch / SettingsToggleItem.
 */
@Composable
private fun LogcatBuffersCard(
    selected: Set<String>,
    onSelectionChange: (Set<String>) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(DvnMotion.MS_MODAL, easing = DvnMotion.SilkyEasing),
        label = "buffers-chevron",
    )
    val summary = if (selected.isEmpty()) {
        "Main · System · Crash"
    } else {
        LogcatBuffer.entries.filter { it.cliName in selected }.joinToString(" · ") { it.label }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(DvnDimens.RadiusCard))
            .border(1.dp, LogScopedColors.Border, RoundedCornerShape(DvnDimens.RadiusCard))
            .padding(DvnDimens.CardPad),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Logcat buffers",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = LogScopedColors.Text,
                )
                Text(
                    summary,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, letterSpacing = 0.sp),
                    color = LogScopedColors.Accent,
                )
            }
            Icon(
                Icons.Outlined.KeyboardArrowDown,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = LogScopedColors.Faint,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer { rotationZ = chevronRotation },
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(DvnMotion.MS_MODAL, easing = DvnMotion.SilkyEasing)) +
                fadeIn(tween(DvnMotion.MS_MODAL, easing = DvnMotion.SilkyEasing)),
            exit = shrinkVertically(tween(DvnMotion.MS_MODAL, easing = DvnMotion.SilkyEasing)) +
                fadeOut(tween(DvnMotion.MS_MODAL, easing = DvnMotion.SilkyEasing)),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(LogScopedColors.Accent.copy(alpha = 0.20f)),
                )
                Text(
                    "Turning everything off keeps Main, System, and Crash. Capture restarts when changed.",
                    style = MaterialTheme.typography.labelSmall,
                    color = LogScopedColors.Faint,
                )
                LogcatBuffer.entries.forEach { buffer ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                val next = if (buffer.cliName in selected) selected - buffer.cliName else selected + buffer.cliName
                                onSelectionChange(next)
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                buffer.label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = LogScopedColors.Text,
                            )
                            Text(
                                bufferDescription(buffer),
                                style = MaterialTheme.typography.labelSmall,
                                color = LogScopedColors.Muted,
                            )
                        }
                        HatSquareToggle(checked = buffer.cliName in selected)
                    }
                }
            }
        }
    }
}

private fun bufferDescription(buffer: LogcatBuffer): String = when (buffer) {
    LogcatBuffer.MAIN -> "App debug and info output"
    LogcatBuffer.SYSTEM -> "OS services and framework"
    LogcatBuffer.CRASH -> "Fatal exceptions and signals"
    LogcatBuffer.EVENTS -> "Structured binary event log"
    LogcatBuffer.RADIO -> "Telephony and modem traffic"
}

@Composable
private fun <T> SelectorCard(
    title: String,
    subtitle: String,
    options: List<Pair<String, T>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(DvnDimens.RadiusCard))
            .border(1.dp, LogScopedColors.Border, RoundedCornerShape(DvnDimens.RadiusCard))
            .padding(DvnDimens.CardPad),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = LogScopedColors.Muted)
        HatPillSelector(options = options, selected = selected, onSelect = onSelect)
    }
}

@Composable
private fun ThemeOptionCard(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(DvnDimens.RadiusCard)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) LogScopedColors.CardActiveFill else Color.Transparent)
            .border(if (selected) 2.dp else 1.dp, if (selected) LogScopedColors.Accent else LogScopedColors.Border, shape)
            .clickable(onClick = onClick)
            .padding(DvnDimens.CardPad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (selected) LogScopedColors.Accent else LogScopedColors.Text)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = LogScopedColors.Muted)
        }
        if (selected) {
            Box(
                Modifier.size(22.dp).clip(CircleShape).border(1.5.dp, LogScopedColors.Accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(14.dp), tint = LogScopedColors.Accent)
            }
        }
    }
}
