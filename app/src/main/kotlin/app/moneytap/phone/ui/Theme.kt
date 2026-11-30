package app.moneytap.phone.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.moneytap.brand.Nd

/**
 * Money Tap palette, Nothing style: black, white and greys. `accent` is white (primary actions),
 * and red is reserved for anything that needs attention: review, over budget, failures, delete.
 */
@Immutable
data class MtColors(
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val outline: Color,
    val text: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    /** Primary action colour (white pill). Kept under its old name so screens didn't need rewiring. */
    val mint: Color,
    val onMint: Color,
    /** Warnings use the same red as errors: one attention colour. */
    val amber: Color,
    val red: Color,
)

val DarkMt = MtColors(
    background = Nd.Black,
    surface = Nd.Surface,
    surfaceHigh = Nd.SurfaceHigh,
    outline = Nd.Outline,
    text = Nd.White,
    textSecondary = Nd.Secondary,
    textTertiary = Nd.Tertiary,
    mint = Nd.White,
    onMint = Nd.Black,
    amber = Nd.Red,
    red = Nd.Red,
)

val LocalMt = staticCompositionLocalOf { DarkMt }

object Mt {
    val colors: MtColors @Composable get() = LocalMt.current
}

private const val TNUM = "tnum, lnum"

/** Dot-matrix hero numbers. Pass text through [app.moneytap.brand.dotAmount] so ₹ renders. */
val AmountHero = Nd.dot(54.sp)
val AmountLarge = Nd.dot(34.sp)
/** List amounts stay monospaced for alignment and small-size legibility. */
val AmountRow = TextStyle(fontFamily = Nd.Mono, fontSize = 15.sp, fontFeatureSettings = TNUM)
val Eyebrow = Nd.label(11.sp)

private val Body = Nd.Grotesk
private val NdTypography = Typography().let { t ->
    fun TextStyle.g() = copy(fontFamily = Body)
    Typography(
        displayLarge = t.displayLarge.g(), displayMedium = t.displayMedium.g(), displaySmall = t.displaySmall.g(),
        headlineLarge = t.headlineLarge.g(), headlineMedium = t.headlineMedium.g(), headlineSmall = t.headlineSmall.g(),
        titleLarge = t.titleLarge.g(), titleMedium = t.titleMedium.g().copy(fontWeight = FontWeight.Medium), titleSmall = t.titleSmall.g(),
        bodyLarge = t.bodyLarge.g(), bodyMedium = t.bodyMedium.g(), bodySmall = t.bodySmall.g(),
        labelLarge = t.labelLarge.copy(fontFamily = Nd.Mono, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
        labelMedium = t.labelMedium.copy(fontFamily = Nd.Mono, letterSpacing = 1.sp),
        labelSmall = t.labelSmall.copy(fontFamily = Nd.Mono, letterSpacing = 1.sp),
    )
}

/** Always dark: the Nothing look is black-first, and it saves power on OLED. */
@Composable
fun MoneyTapTheme(content: @Composable () -> Unit) {
    val mt = DarkMt
    val scheme = darkColorScheme(
        primary = mt.mint, onPrimary = mt.onMint, background = mt.background, onBackground = mt.text,
        surface = mt.surface, onSurface = mt.text, surfaceVariant = mt.surfaceHigh, onSurfaceVariant = mt.textSecondary,
        surfaceContainer = mt.surface, surfaceContainerHigh = mt.surfaceHigh, surfaceContainerHighest = mt.surfaceHigh,
        surfaceContainerLow = mt.surface, surfaceContainerLowest = mt.background, outline = mt.outline, outlineVariant = mt.outline,
        error = mt.red, onError = Nd.White, secondaryContainer = mt.surfaceHigh, onSecondaryContainer = mt.text,
        secondary = mt.textSecondary, onSecondary = mt.background, tertiary = mt.red, surfaceTint = Color.Transparent,
    )
    CompositionLocalProvider(LocalMt provides mt) {
        MaterialTheme(colorScheme = scheme, typography = NdTypography, content = content)
    }
}
