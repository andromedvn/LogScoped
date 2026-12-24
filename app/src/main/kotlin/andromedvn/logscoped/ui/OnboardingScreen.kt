package andromedvn.logscoped.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Dehaze
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import andromedvn.logscoped.access.AccessBackend
import andromedvn.logscoped.access.hasReadLogs
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    reviewMode: Boolean,
    shizukuAvailable: () -> Boolean,
    shizukuGranted: () -> Boolean,
    onRequestShizuku: () -> Unit,
    onBackendSelected: (AccessBackend) -> Unit,
    onComplete: (launchTour: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val pageCount = 3
    val pagerState = rememberPagerState(pageCount = { pageCount })

    var isShizukuReady by remember { mutableStateOf(shizukuAvailable() && shizukuGranted()) }
    var isAdbGranted by remember { mutableStateOf(context.hasReadLogs()) }
    var showAdbInline by remember { mutableStateOf(false) }
    var alertsGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 33 ||
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
        )
    }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        alertsGranted = granted
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isShizukuReady = shizukuAvailable() && shizukuGranted()
                isAdbGranted = context.hasReadLogs()
                if (Build.VERSION.SDK_INT >= 33) {
                    alertsGranted = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = showAdbInline || pagerState.currentPage > 0) {
        if (showAdbInline) showAdbInline = false
        else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1, animationSpec = tween(DvnMotion.MS_MODAL, easing = DvnMotion.SilkyEasing)) }
    }

    fun goNext() {
        scope.launch {
            pagerState.animateScrollToPage(pagerState.currentPage + 1, animationSpec = tween(DvnMotion.MS_MODAL, easing = DvnMotion.SilkyEasing))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LogScopedColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (showAdbInline) {
            val command = "adb shell pm grant andromedvn.logscoped android.permission.READ_LOGS"
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                BackIconButton({ showAdbInline = false }, "Back to Shizuku setup")
                Text("ADB GRANT FALLBACK", style = MaterialTheme.typography.labelSmall, color = LogScopedColors.Accent)
                Text("Grant READ_LOGS", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Run this command once from a computer. Android 13+ may pause capture when approval expires.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = LogScopedColors.Muted,
                )
                EvidenceCard(command)
                WarmOutlinedButton(
                    text = "Copy ADB command",
                    onClick = {
                        val cm = context.getSystemService(ClipboardManager::class.java)
                        cm?.setPrimaryClip(ClipData.newPlainText("ADB command", command))
                        Toast.makeText(context, "Copied command", Toast.LENGTH_SHORT).show()
                    },
                    leadingIcon = Icons.Outlined.ContentCopy,
                )
                WarmButton(
                    text = if (isAdbGranted) "Continue" else "Verify grant",
                    onClick = {
                        isAdbGranted = context.hasReadLogs()
                        if (isAdbGranted) {
                            onBackendSelected(AccessBackend.ADB)
                            showAdbInline = false
                            goNext()
                        } else {
                            Toast.makeText(context, "READ_LOGS not granted yet", Toast.LENGTH_SHORT).show()
                        }
                    },
                    critical = true,
                    leadingIcon = Icons.Outlined.Shield,
                )
            }
        } else {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = false,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) { page ->
                // Option C: taller rhythm vertically centered inside tall screens, still scrollable on small screens.
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .heightIn(min = maxHeight)
                            .padding(horizontal = 30.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        when (page) {
                            0 -> {
                                HeroFrame { LogScopedMark(LogScopedColors.Accent, Modifier.size(48.dp)) }
                                Spacer(Modifier.height(34.dp))
                                Text("Welcome to Log Scoped", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    "Per-app Android logs on this phone. No account. No internet.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = LogScopedColors.Muted,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(48.dp))
                                PrivacyPoint(Icons.Outlined.Dehaze, "View logs for one app, or open Live for the combined phone stream.")
                                Spacer(Modifier.height(28.dp))
                                PrivacyPoint(Icons.Outlined.BugReport, "Crashes and ANRs are grouped and saved locally for later review.")
                                Spacer(Modifier.height(28.dp))
                                PrivacyPoint(Icons.Outlined.Download, "Save logs already in memory, or record longer tests to a file on device.")
                                Spacer(Modifier.height(28.dp))
                                PrivacyPoint(Icons.Outlined.Shield, "No internet permission. Nothing leaves this phone unless you export it.")
                            }
                            1 -> {
                                HeroFrame {
                                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = LogScopedColors.Accent, modifier = Modifier.size(36.dp))
                                }
                                Spacer(Modifier.height(34.dp))
                                Text("Log Access Required", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    "Android blocks apps from reading other apps' logs unless you grant access.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = LogScopedColors.Muted,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(48.dp))
                                PrivacyPoint(Icons.Outlined.Shield, "Shizuku is the main path. It keeps per-app log reading reliable across sessions.")
                                Spacer(Modifier.height(28.dp))
                                PrivacyPoint(Icons.Outlined.Terminal, "An ADB READ_LOGS grant is available as a fallback, though Android 13+ may pause it.")
                                Spacer(Modifier.height(28.dp))
                                PrivacyPoint(Icons.Outlined.Lock, "All log reading runs locally on your phone. Nothing is ever uploaded.")
                                if (!isShizukuReady) {
                                    Spacer(Modifier.height(34.dp))
                                    Text(
                                        "Use ADB grant instead",
                                        style = MaterialTheme.typography.labelMedium,
                                        textDecoration = TextDecoration.Underline,
                                        color = LogScopedColors.Muted,
                                        modifier = Modifier
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = { showAdbInline = true },
                                            )
                                            .padding(8.dp),
                                    )
                                }
                            }
                            else -> {
                                HeroFrame {
                                    Icon(Icons.Outlined.Notifications, contentDescription = null, tint = LogScopedColors.Accent, modifier = Modifier.size(36.dp))
                                }
                                Spacer(Modifier.height(34.dp))
                                Text("Alerts & Background", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    "Choose how Log Scoped runs in the background and handles crash alerts.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = LogScopedColors.Muted,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(48.dp))
                                PrivacyPoint(Icons.Outlined.BugReport, "Crashes and ANRs are saved locally even when notifications stay turned off.")
                                Spacer(Modifier.height(28.dp))
                                PrivacyPoint(Icons.Outlined.Notifications, "Notification previews stay private and never show raw log text on the lockscreen.")
                                Spacer(Modifier.height(28.dp))
                                PrivacyPoint(Icons.Outlined.BatterySaver, "Background capture stays in memory only and can pause automatically on low battery.")
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(pageCount) { index ->
                        val selected = pagerState.currentPage == index
                        val width by animateDpAsState(if (selected) 24.dp else 8.dp, tween(DvnMotion.MS_MODAL, easing = DvnMotion.SilkyEasing), label = "dotW")
                        val color by animateColorAsState(if (selected) LogScopedColors.Accent else LogScopedColors.Accent.copy(alpha = 0.30f), tween(DvnMotion.MS_MODAL), label = "dotC")
                        Box(Modifier.height(8.dp).width(width).clip(CircleShape).background(color))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!reviewMode) {
                        val skipLabel = if (pagerState.currentPage == 0) "Skip" else "Skip for now"
                        Text(
                            skipLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = LogScopedColors.Muted,
                            modifier = Modifier
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {
                                        when (pagerState.currentPage) {
                                            0 -> onComplete(false)
                                            1 -> goNext()
                                            else -> onComplete(true)
                                        }
                                    },
                                )
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                        )
                    }
                    when (pagerState.currentPage) {
                        0 -> OnboardingButton("Continue") { goNext() }
                        1 -> {
                            if (isShizukuReady || isAdbGranted) {
                                OnboardingButton("Continue") {
                                    onBackendSelected(if (isShizukuReady) AccessBackend.SHIZUKU else AccessBackend.ADB)
                                    goNext()
                                }
                            } else {
                                OnboardingButton(if (shizukuAvailable()) "Grant in Shizuku" else "Open Shizuku") {
                                    onRequestShizuku()
                                }
                            }
                        }
                        else -> {
                            if (alertsGranted || Build.VERSION.SDK_INT < 33) {
                                OnboardingButton(if (reviewMode) "Done" else "Continue") { onComplete(!reviewMode) }
                            } else {
                                OnboardingButton("Allow alerts") {
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroFrame(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(DvnDimens.RadiusOuter))
            .background(LogScopedColors.Accent.copy(alpha = 0.15f))
            .border(2.dp, LogScopedColors.Accent, RoundedCornerShape(DvnDimens.RadiusOuter)),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun PrivacyPoint(icon: ImageVector, text: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = LogScopedColors.Accent, modifier = Modifier.padding(top = 2.dp).size(24.dp))
        Spacer(Modifier.width(16.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = LogScopedColors.Muted)
    }
}

@Composable
private fun OnboardingButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(DvnDimens.RadiusCard))
            .background(LogScopedColors.Accent.copy(alpha = 0.15f))
            .border(2.dp, LogScopedColors.Accent, RoundedCornerShape(DvnDimens.RadiusCard))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = LogScopedColors.Accent, maxLines = 1)
    }
}

@Composable
private fun LogScopedMark(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 124f
        val cx = size.width / 2f
        val cy = size.height / 2f
        fun pt(x: Float, y: Float, shift: Boolean = false) = Offset(
            cx + (x + (if (shift) 2f else 0f) - 62f) * u,
            cy + (y + (if (shift) -2f else 0f) - 62f) * u,
        )
        val arcR = 45f * u
        val arcStyle = Stroke(width = 6.6f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        listOf(-72.5f, 17.5f, 107.5f, 197.5f).forEach { start ->
            drawArc(
                color = color,
                startAngle = start,
                sweepAngle = 55f,
                useCenter = false,
                topLeft = Offset(cx - arcR, cy - arcR),
                size = Size(arcR * 2f, arcR * 2f),
                style = arcStyle,
            )
        }
        val tickW = 4.4f * u
        listOf(
            pt(62f, 5f) to pt(62f, 13f),
            pt(62f, 111f) to pt(62f, 119f),
            pt(5f, 62f) to pt(13f, 62f),
            pt(111f, 62f) to pt(119f, 62f),
        ).forEach { (s, e) -> drawLine(color, s, e, strokeWidth = tickW, cap = StrokeCap.Round) }

        val logStyle = Stroke(width = 5.5f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            val l0 = pt(36f, 47f, true); val l1 = pt(36f, 82f, true); val l2 = pt(58f, 82f, true)
            moveTo(l0.x, l0.y); lineTo(l1.x, l1.y); lineTo(l2.x, l2.y)
            val o1 = pt(55f, 60f, true); val r = 10f * u
            addArc(Rect(o1.x - r, o1.y - r, o1.x + r, o1.y + r), 180f, -360f)
            val o2 = pt(78f, 60f, true)
            addArc(Rect(o2.x - r, o2.y - r, o2.x + r, o2.y + r), 180f, -360f)
            val g0 = pt(88f, 51f, true); val g1 = pt(88f, 69f, true)
            val c1 = pt(88f, 78f, true); val c2 = pt(84f, 82f, true)
            val g2 = pt(76f, 82f, true); val g3 = pt(72f, 82f, true)
            moveTo(g0.x, g0.y); lineTo(g1.x, g1.y); cubicTo(c1.x, c1.y, c2.x, c2.y, g2.x, g2.y); lineTo(g3.x, g3.y)
        }
        drawPath(path, color, style = logStyle)
    }
}
