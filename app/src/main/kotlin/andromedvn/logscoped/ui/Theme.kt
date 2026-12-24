package andromedvn.logscoped.ui

import android.app.Activity
import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

object DvnMotion {
    const val MS_QUICK = 220
    const val MS_MODAL = 320
    const val MS_MORPH = 400
    val SilkyEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
}

object DvnDimens {
    val RadiusOuter = 24.dp
    val RadiusCard = 16.dp
    val RadiusWell = 16.dp
    val Gutter = 18.dp
    val SectionGap = 24.dp
    val CardGap = 12.dp
    val CardPad = 16.dp
    val IconWellSize = 48.dp
    val TubeHeight = 8.dp
    val MinTouch = 48.dp
}

// Swap here if bundling Inter + JetBrains Mono TTFs in res/font/.
private val HumanSans: FontFamily = FontFamily.SansSerif
private val MachineMono: FontFamily = FontFamily.Monospace

object LogScopedColors {
    var seedHex by mutableStateOf(AppSettingsStore.DEFAULT_SEED_HEX)
        private set
    var themeMode by mutableStateOf(AppSettingsStore.MODE_STATIC)
        private set
    private var dynamicPrimary by mutableStateOf<Color?>(null)
    private var dynamicBg by mutableStateOf<Color?>(null)
    private var dynamicText by mutableStateOf<Color?>(null)
    private var dynamicMuted by mutableStateOf<Color?>(null)
    private var palette by mutableStateOf(generateMonochromaticHexPalette(0xFFFF8000L))

    fun applySeed(hex: String, mode: String = themeMode) {
        val parsed = parseHexColor(hex) ?: 0xFFFF8000L
        seedHex = formatHexColor(parsed)
        themeMode = if (mode == AppSettingsStore.MODE_DYNAMIC) AppSettingsStore.MODE_DYNAMIC else AppSettingsStore.MODE_STATIC
        palette = generateMonochromaticHexPalette(parsed)
    }

    internal fun applyDynamicOverrides(
        primary: Color?,
        background: Color?,
        onSurface: Color?,
        onSurfaceVariant: Color?,
    ) {
        dynamicPrimary = primary
        dynamicBg = background
        dynamicText = onSurface
        dynamicMuted = onSurfaceVariant
    }

    val Accent: Color get() = dynamicPrimary ?: Color(palette.primary)
    val AccentStrong: Color get() = Accent
    val Background: Color get() = dynamicBg ?: Color(palette.background)
    val Surface: Color get() = dynamicBg ?: Color(palette.surface)
    val Text: Color get() = dynamicText ?: Color(palette.onSurface)
    val Muted: Color get() = (dynamicMuted ?: Color(palette.onSurfaceVariant)).copy(alpha = 0.80f)
    val Faint: Color get() = (dynamicMuted ?: Color(palette.onSurfaceVariant)).copy(alpha = 0.62f)
    val OnAccent: Color get() = Color(palette.onPrimary)
    val Border: Color get() = Accent.copy(alpha = 0.50f)
    val CardActiveFill: Color get() = Accent.copy(alpha = 0.10f)
    val GroupTrayFill: Color get() = Accent.copy(alpha = 0.02f)
    val GroupTrayBorder: Color get() = Accent.copy(alpha = 0.20f)

    // Muted semantics (always rendered with matching 8%-10% tinted fill + icon/word).
    val Success = Color(0xFF91C6A4)
    val Warning = Color(0xFFE2BD6E)
    val Danger = Color(0xFFEF8D82)
    val Info = Color(0xFF91B8D0)
}

private val LogScopedTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = HumanSans,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = MachineMono,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = HumanSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = HumanSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = HumanSans,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = HumanSans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = MachineMono,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = MachineMono,
        fontWeight = FontWeight.Bold,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.5.sp,
    ),
)

@Composable
fun LogScopedTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val useDynamic = LogScopedColors.themeMode == AppSettingsStore.MODE_DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val dynamicScheme = if (useDynamic) dynamicDarkColorScheme(context) else null
    if (dynamicScheme != null) {
        LogScopedColors.applyDynamicOverrides(
            primary = dynamicScheme.primary,
            background = dynamicScheme.background,
            onSurface = dynamicScheme.onSurface,
            onSurfaceVariant = dynamicScheme.onSurfaceVariant,
        )
    } else {
        LogScopedColors.applyDynamicOverrides(null, null, null, null)
    }
    val scheme = dynamicScheme ?: generateMonochromaticHexPalette(parseHexColor(LogScopedColors.seedHex) ?: 0xFFFF8000L).let { p ->
        darkColorScheme(
            primary = Color(p.primary),
            onPrimary = Color(p.onPrimary),
            primaryContainer = Color(p.primaryContainer),
            onPrimaryContainer = Color(p.onPrimaryContainer),
            secondary = Color(p.primary),
            onSecondary = Color(p.onPrimary),
            background = Color(p.background),
            onBackground = Color(p.onBackground),
            surface = Color(p.surface),
            onSurface = Color(p.onSurface),
            surfaceVariant = Color(p.surfaceVariant),
            onSurfaceVariant = Color(p.onSurfaceVariant),
            outline = Color(p.outline),
            error = LogScopedColors.Danger,
            onError = Color(p.onPrimary),
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.setDecorFitsSystemWindows(window, false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
            window.decorView.setBackgroundColor(scheme.background.toArgb())
        }
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = LogScopedTypography,
    ) {
        CompositionLocalProvider(LocalContentColor provides LogScopedColors.Text) {
            content()
        }
    }
}
