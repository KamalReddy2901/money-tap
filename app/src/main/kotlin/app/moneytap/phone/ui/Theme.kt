package app.moneytap.phone.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Money Tap palette: OLED near-black, one restrained mint accent, amber/red only when they mean something. */
@Immutable
data class MtColors(
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val outline: Color,
    val text: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val mint: Color,
    val onMint: Color,
    val amber: Color,
    val red: Color,
)

val DarkMt = MtColors(
    background = Color(0xFF000000),
    surface = Color(0xFF0F1211),
    surfaceHigh = Color(0xFF181C1A),
    outline = Color(0xFF262B29),
    text = Color(0xFFF4F6F5),
    textSecondary = Color(0xFFA3ADA8), // 8.9:1 on black
    textTertiary = Color(0xFF79847F),  // 5.3:1 on black
    mint = Color(0xFF5FE0AE),
    onMint = Color(0xFF00281A),
    amber = Color(0xFFF5B94D),
    red = Color(0xFFFF7A70),
)

val LightMt = MtColors(
    background = Color(0xFFF6F7F6),
    surface = Color(0xFFFFFFFF),
    surfaceHigh = Color(0xFFEEF1EF),
    outline = Color(0xFFDDE2DF),
    text = Color(0xFF0B0E0D),
    textSecondary = Color(0xFF4D5652),
    textTertiary = Color(0xFF6B746F),
    mint = Color(0xFF0B8A5F),
    onMint = Color(0xFFFFFFFF),
    amber = Color(0xFFA86500),
    red = Color(0xFFC6352B),
)

val LocalMt = staticCompositionLocalOf { DarkMt }

object Mt {
    val colors: MtColors @Composable get() = LocalMt.current
}

private val tnum = "tnum, lnum"

val AmountHero = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 48.sp, letterSpacing = (-1.5).sp, fontFeatureSettings = tnum)
val AmountLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, letterSpacing = (-0.6).sp, fontFeatureSettings = tnum)
val AmountRow = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 16.sp, fontFeatureSettings = tnum)
val Eyebrow = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 1.2.sp)

@Composable
fun MoneyTapTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val mt = if (dark) DarkMt else LightMt
    val scheme = if (dark) {
        darkColorScheme(
            primary = mt.mint, onPrimary = mt.onMint, background = mt.background, onBackground = mt.text,
            surface = mt.surface, onSurface = mt.text, surfaceVariant = mt.surfaceHigh, onSurfaceVariant = mt.textSecondary,
            surfaceContainer = mt.surface, surfaceContainerHigh = mt.surfaceHigh, surfaceContainerHighest = mt.surfaceHigh,
            surfaceContainerLow = mt.surface, outline = mt.outline, outlineVariant = mt.outline, error = mt.red,
            secondaryContainer = mt.surfaceHigh, onSecondaryContainer = mt.text,
        )
    } else {
        lightColorScheme(
            primary = mt.mint, onPrimary = mt.onMint, background = mt.background, onBackground = mt.text,
            surface = mt.surface, onSurface = mt.text, surfaceVariant = mt.surfaceHigh, onSurfaceVariant = mt.textSecondary,
            surfaceContainer = mt.surface, surfaceContainerHigh = mt.surfaceHigh, surfaceContainerHighest = mt.surfaceHigh,
            surfaceContainerLow = mt.surface, outline = mt.outline, outlineVariant = mt.outline, error = mt.red,
            secondaryContainer = mt.surfaceHigh, onSecondaryContainer = mt.text,
        )
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalMt provides mt) {
        MaterialTheme(colorScheme = scheme, typography = Typography(), content = content)
    }
}
