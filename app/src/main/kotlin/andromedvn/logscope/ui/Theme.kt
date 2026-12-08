package andromedvn.logscope.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object LogScopeColors {
    val Background = Color(0xFF171310)
    val Surface = Color(0xFF211B17)
    val SurfaceRaised = Color(0xFF2A221C)
    val SurfaceStrong = Color(0xFF352B22)
    val Text = Color(0xFFF7EDE3)
    val Muted = Color(0xFFBAAA9B)
    val Faint = Color(0xFF9B8E82)
    val Accent = Color(0xFFE8AA68)
    val AccentStrong = Color(0xFFF1B778)
    val OnAccent = Color(0xFF2B1B0C)
    val Border = Color(0xFF493C31)
    val Danger = Color(0xFFEF8D82)
    val DangerSurface = Color(0xFF38211F)
    val Success = Color(0xFF91C6A4)
    val Info = Color(0xFF91B8D0)
    val Warning = Color(0xFFE2BD6E)
}

private val LogScopeTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 27.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.5.sp,
    ),
)

@Composable
fun LogScopeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = LogScopeColors.Accent,
            onPrimary = LogScopeColors.OnAccent,
            background = LogScopeColors.Background,
            onBackground = LogScopeColors.Text,
            surface = LogScopeColors.Surface,
            onSurface = LogScopeColors.Text,
            surfaceVariant = LogScopeColors.SurfaceRaised,
            onSurfaceVariant = LogScopeColors.Muted,
            outline = LogScopeColors.Border,
            error = LogScopeColors.Danger,
            onError = LogScopeColors.OnAccent,
        ),
        typography = LogScopeTypography,
        content = {
            CompositionLocalProvider(LocalContentColor provides LogScopeColors.Text) {
                content()
            }
        },
    )
}
