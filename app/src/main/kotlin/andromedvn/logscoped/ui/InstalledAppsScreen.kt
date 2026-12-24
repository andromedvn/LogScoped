package andromedvn.logscoped.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import andromedvn.logscoped.access.AccessBackend
import andromedvn.logscoped.apps.AppIdentity
import andromedvn.logscoped.apps.AppTypeFilter
import andromedvn.logscoped.apps.filterInstalledApps
import andromedvn.logscoped.dev.DevSettingsPolicy
import andromedvn.logscoped.logs.LiveLogRepository
import andromedvn.logscoped.recordings.RecordingController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun InstalledAppsScreen(
    apps: List<AppIdentity>,
    backend: AccessBackend,
    liveLogs: LiveLogRepository,
    recordingController: RecordingController,
    query: String,
    onQueryChange: (String) -> Unit,
    selectedType: AppTypeFilter,
    onSelectedTypeChange: (AppTypeFilter) -> Unit,
    listState: LazyListState,
    onApp: (AppIdentity) -> Unit,
    onOpenLive: () -> Unit,
    onAccess: () -> Unit,
    onIncidents: () -> Unit,
    onSaved: () -> Unit,
    onSettings: () -> Unit,
    onOpenDevSettings: () -> Unit,
) {
    var activePackages by remember { mutableStateOf<Set<String>>(recordingController.activeRecordings().mapTo(LinkedHashSet()) { it.packageName }) }
    var bufferedCounts by remember { mutableStateOf(liveLogs.bufferedLineCounts()) }
    var headerTaps by remember { mutableIntStateOf(0) }
    var lastHeaderTap by remember { mutableLongStateOf(0L) }

    LaunchedEffect(recordingController, liveLogs) {
        while (true) {
            activePackages = recordingController.activeRecordings().map { it.packageName }.toSet()
            bufferedCounts = liveLogs.bufferedLineCounts()
            delay(500)
        }
    }

    val scope = rememberCoroutineScope()
    fun resetToTop() {
        scope.launch { listState.scrollToItem(0) }
    }

    val visibleApps = filterInstalledApps(apps, query, selectedType, activePackages)
        .sortedWith(compareByDescending<AppIdentity> { it.packageName in activePackages }.thenBy(AppIdentity::label))

    Column(Modifier.fillMaxSize().background(LogScopedColors.Background).statusBarsPadding()) {
        // Order: Header -> Search -> Filters -> Cards -> Dock.
        Column(
            modifier = Modifier.padding(horizontal = DvnDimens.Gutter).padding(top = 12.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            RootHeader(
                kicker = "INSTALLED APPS",
                title = "Log Scoped",
                titleModifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    val now = System.currentTimeMillis()
                    val (next, unlocked) = DevSettingsPolicy.registerTap(headerTaps, lastHeaderTap, now)
                    headerTaps = next
                    lastHeaderTap = now
                    if (unlocked) onOpenDevSettings()
                },
                trailing = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatusPill(
                            text = if (backend == AccessBackend.SHIZUKU) "Shizuku" else "ADB",
                            color = if (backend == AccessBackend.SHIZUKU) LogScopedColors.Success else LogScopedColors.Warning,
                            pulseDot = true,
                            modifier = Modifier.tutorialTarget("accessPill").clickable(onClick = onAccess),
                        )
                        IconButton(onClick = onSettings, modifier = Modifier.tutorialTarget("settingsGear")) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = LogScopedColors.Text)
                        }
                    }
                },
            )

            if (apps.isNotEmpty()) {
                WarmSearchField(query, { onQueryChange(it); resetToTop() }, "Search name or package")
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).tutorialTarget("filterPills"),
                horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompactFilterChip("All", selectedType == AppTypeFilter.ALL, { onSelectedTypeChange(AppTypeFilter.ALL); resetToTop() })
                CompactFilterChip("User", selectedType == AppTypeFilter.USER, { onSelectedTypeChange(AppTypeFilter.USER); resetToTop() })
                CompactFilterChip("System", selectedType == AppTypeFilter.SYSTEM, { onSelectedTypeChange(AppTypeFilter.SYSTEM); resetToTop() })
                CompactFilterChip(
                    text = "Live",
                    active = false,
                    onClick = onOpenLive,
                    tone = LogScopedColors.Accent,
                )
            }
        }

        when {
            visibleApps.isEmpty() && apps.isEmpty() -> EmptyState(
                icon = Icons.Outlined.Inbox,
                title = "No apps found.",
                body = "Refresh the installed app list and try again.",
                modifier = Modifier.weight(1f),
            )
            visibleApps.isEmpty() -> EmptyState(
                icon = Icons.Outlined.Search,
                title = "No matching apps.",
                body = "Try another name or package, or clear the filters.",
                modifier = Modifier.weight(1f),
                actionLabel = "Clear filters",
                onAction = {
                    onQueryChange("")
                    onSelectedTypeChange(AppTypeFilter.ALL)
                    resetToTop()
                },
            )
            else -> LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalFadingEdges(listState.canScrollBackward, listState.canScrollForward),
                contentPadding = PaddingValues(horizontal = DvnDimens.Gutter, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(DvnDimens.CardGap),
            ) {
                itemsIndexed(visibleApps, key = { _, app -> app.packageName }) { index, app ->
                    val cardMod = if (index == 0) Modifier.tutorialTarget("firstApp") else Modifier
                    InstalledAppCard(
                        app = app,
                        recording = app.packageName in activePackages,
                        bufferedLines = bufferedCounts[app.packageName] ?: 0,
                        modifier = cardMod,
                        onClick = { onApp(app) },
                    )
                }
            }
        }

        DvnFloatingDock(
            selected = "apps",
            onApps = {},
            onIncidents = onIncidents,
            onSaved = onSaved,
            modifier = Modifier.tutorialTarget("bottomDock"),
        )
    }
}

@Composable
private fun InstalledAppCard(
    app: AppIdentity,
    recording: Boolean,
    bufferedLines: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(DvnDimens.RadiusCard)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .clip(shape)
            .background(if (recording) LogScopedColors.CardActiveFill else Color.Transparent)
            .border(if (recording) 2.dp else 1.dp, if (recording) LogScopedColors.Accent else LogScopedColors.Border, shape)
            .clickable(
                onClick = onClick,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = LogScopedColors.Accent),
            )
            .padding(DvnDimens.CardPad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PackageIcon(app.packageName, app.label)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    app.label,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (app.isSystemApp) CompactBadge("System", LogScopedColors.Warning)
                if (recording) CompactBadge("Rec", LogScopedColors.Danger)
            }
            Text(
                app.packageName,
                style = MaterialTheme.typography.labelSmall,
                color = LogScopedColors.Faint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("UID ${app.uid}", style = MaterialTheme.typography.labelSmall, color = LogScopedColors.Faint)
                if (bufferedLines > 0) {
                    Text(
                        "· ${formatLineCount(bufferedLines.toLong())} lines",
                        style = MaterialTheme.typography.labelSmall,
                        color = LogScopedColors.Accent,
                    )
                }
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = LogScopedColors.Faint)
    }
}
